package server

import (
	"context"
	"encoding/json"
	"net/http"
	"strings"
	"sync"
	"time"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/config"
)

type AppAudioSession struct {
	PID    int    `json:"pid"`
	Name   string `json:"name"`
	Volume int    `json:"volume"`
	Muted  bool   `json:"muted"`
}

type MarketSnapshot struct {
	BtcUsd     float64 `json:"btcUsd"`
	BtcChange  float64 `json:"btcChange"`
	EthUsd     float64 `json:"ethUsd"`
	EthChange  float64 `json:"ethChange"`
	UsdVnd     float64 `json:"usdVnd"`
	GoldUsdOz  float64 `json:"goldUsdOz"`
	GoldVndL   float64 `json:"goldVndLuong"` // Million VND per lượng (approx)
	UpdatedAt  string  `json:"updatedAt"`
}

var (
	v24Mu            sync.Mutex
	cachedApps       []AppAudioSession
	cachedAppsAt     time.Time
	cachedClipText   string
	cachedMarket     MarketSnapshot
	cachedMarketAt   time.Time
)

func (s *Server) handleGetClipboard(w http.ResponseWriter, _ *http.Request) {
	txt := readWindowsClipboard()
	v24Mu.Lock()
	cachedClipText = txt
	v24Mu.Unlock()
	writeJSON(w, http.StatusOK, map[string]string{"text": txt})
}

func (s *Server) handleSetClipboard(w http.ResponseWriter, r *http.Request) {
	var body struct {
		Text string `json:"text"`
	}
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 32768)).Decode(&body); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json"})
		return
	}
	if err := writeWindowsClipboard(body.Text); err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": err.Error()})
		return
	}
	v24Mu.Lock()
	cachedClipText = body.Text
	v24Mu.Unlock()
	s.Broadcast("clipboard", map[string]string{"text": body.Text})
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

func (s *Server) handleGetAppVolumes(w http.ResponseWriter, r *http.Request) {
	apps := getAppAudioCached(r.Context(), true)
	writeJSON(w, http.StatusOK, map[string]any{"apps": apps})
}

func (s *Server) handleSetAppVolume(w http.ResponseWriter, r *http.Request) {
	var body struct {
		PID    int   `json:"pid"`
		Volume int   `json:"volume"`
		Muted  *bool `json:"muted,omitempty"`
	}
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json"})
		return
	}
	go func() {
		_ = setWindowsAppAudioVolume(body.PID, body.Volume, body.Muted)
		apps := getAppAudioCached(context.Background(), true)
		s.Broadcast("app_volumes", map[string]any{"apps": apps})
	}()
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

func (s *Server) handleTriggerMacro(w http.ResponseWriter, r *http.Request) {
	var body struct {
		Combo string `json:"combo"`
	}
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil || strings.TrimSpace(body.Combo) == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "missing combo"})
		return
	}
	if err := s.deck.TriggerMacro(body.Combo); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": err.Error()})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

func (s *Server) handleGetMarket(w http.ResponseWriter, r *http.Request) {
	snap := fetchMarketCached(r.Context())
	writeJSON(w, http.StatusOK, snap)
}

func (s *Server) handleLocalExportPreset(w http.ResponseWriter, _ *http.Request) {
	s.cfgMu.RLock()
	cfgCopy := *s.cfg
	s.cfgMu.RUnlock()
	// Strip API token so shared presets never leak private token
	cfgCopy.APIToken = ""
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.Header().Set("Content-Disposition", "attachment; filename=\"monitorbox-preset.json\"")
	_ = json.NewEncoder(w).Encode(cfgCopy)
}

func (s *Server) handleLocalImportPreset(w http.ResponseWriter, r *http.Request) {
	var incoming config.Config
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 512*1024)).Decode(&incoming); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "File preset JSON không hợp lệ"})
		return
	}
	if len(incoming.Pages) == 0 {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "Preset không có trang nào"})
		return
	}
	s.cfgMu.Lock()
	incoming.APIToken = s.cfg.APIToken
	incoming.Listen = s.cfg.Listen
	incoming.Customized = true
	if incoming.PollIntervalMs < 500 {
		incoming.PollIntervalMs = s.cfg.PollIntervalMs
	}
	*s.cfg = incoming
	cfgCopy := *s.cfg
	cfgPath := s.cfgPath
	s.cfgMu.Unlock()

	if cfgPath != "" {
		_ = config.Save(cfgPath, &cfgCopy)
	}
	s.deck.UpdateConfig(&cfgCopy)
	s.Broadcast("snapshot", s.snapshotData())
	writeJSON(w, http.StatusOK, cfgCopy)
}

func getAppAudioCached(ctx context.Context, force bool) []AppAudioSession {
	v24Mu.Lock()
	if !force && time.Since(cachedAppsAt) < 5*time.Second {
		cp := append([]AppAudioSession(nil), cachedApps...)
		v24Mu.Unlock()
		return cp
	}
	v24Mu.Unlock()

	list := listWindowsAppAudioSessions(ctx)
	v24Mu.Lock()
	cachedApps = list
	cachedAppsAt = time.Now()
	v24Mu.Unlock()
	return list
}

func fetchMarketCached(ctx context.Context) MarketSnapshot {
	v24Mu.Lock()
	if time.Since(cachedMarketAt) < 5*time.Minute && cachedMarket.BtcUsd > 0 {
		m := cachedMarket
		v24Mu.Unlock()
		return m
	}
	v24Mu.Unlock()

	client := &http.Client{Timeout: 6 * time.Second}
	snap := MarketSnapshot{
		UsdVnd:    25450,
		UpdatedAt: time.Now().Format("15:04"),
	}

	// 1. CoinGecko BTC, ETH & Tether Gold (PAXG ~ 1 troy oz gold)
	req, _ := http.NewRequestWithContext(ctx, http.MethodGet,
		"https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum,pax-gold&vs_currencies=usd&include_24hr_change=true", nil)
	req.Header.Set("User-Agent", "MonitorBox-Lite")
	if resp, err := client.Do(req); err == nil {
		defer resp.Body.Close()
		var cg map[string]map[string]float64
		if json.NewDecoder(resp.Body).Decode(&cg) == nil {
			if b, ok := cg["bitcoin"]; ok {
				snap.BtcUsd = b["usd"]
				snap.BtcChange = b["usd_24h_change"]
			}
			if e, ok := cg["ethereum"]; ok {
				snap.EthUsd = e["usd"]
				snap.EthChange = e["usd_24h_change"]
			}
			if g, ok := cg["pax-gold"]; ok {
				snap.GoldUsdOz = g["usd"]
			}
		}
	}

	// 2. Open Exchange Rate USD -> VND
	reqFx, _ := http.NewRequestWithContext(ctx, http.MethodGet, "https://open.er-api.com/v6/latest/USD", nil)
	if respFx, err := client.Do(reqFx); err == nil {
		defer respFx.Body.Close()
		var fx struct {
			Rates map[string]float64 `json:"rates"`
		}
		if json.NewDecoder(respFx.Body).Decode(&fx) == nil {
			if vnd := fx.Rates["VND"]; vnd > 10000 {
				snap.UsdVnd = vnd
			}
		}
	}

	// 1 lượng vàng = 1.20565 troy oz; convert to Million VND
	if snap.GoldUsdOz > 0 && snap.UsdVnd > 0 {
		snap.GoldVndL = (snap.GoldUsdOz * 1.20565 * snap.UsdVnd) / 1_000_000.0
	}

	v24Mu.Lock()
	if snap.BtcUsd > 0 || snap.UsdVnd > 0 {
		cachedMarket = snap
		cachedMarketAt = time.Now()
	}
	v24Mu.Unlock()
	return snap
}
