package server

import (
	"context"
	"crypto/rand"
	"crypto/subtle"
	_ "embed"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"io"
	"net"
	"net/http"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"time"

	"github.com/gorilla/websocket"
	qrcode "github.com/skip2/go-qrcode"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/audio"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/battery"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/config"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/deck"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/desktop"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/media"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/monitor"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/webhook"
)

//go:embed icon.ico
var appIconICO []byte

type Envelope struct {
	Type string `json:"type"`
	TS   int64  `json:"ts"`
	Data any    `json:"data"`
}

type ConnectedPhone struct {
	ID          string `json:"id"`
	RemoteAddr  string `json:"remoteAddr"`
	UserAgent   string `json:"userAgent"`
	ConnectedAt int64  `json:"connectedAt"`
}

type Server struct {
	cfgMu    sync.RWMutex
	cfg      *config.Config
	cfgPath  string
	version  string
	hostname string
	sampler  *monitor.Sampler
	media    media.Controller
	audioCap *audio.Capturer
	deck     *deck.Executor
	webhooks *webhook.Store
	onQuit   func()

	upgrader    websocket.Upgrader
	mu          sync.RWMutex
	clients     map[*wsClient]ConnectedPhone
	autoPairWin bool
}

type wsClient struct {
	conn *websocket.Conn
	send chan []byte
}

func New(cfg *config.Config, cfgPath string, version string, sampler *monitor.Sampler, mc media.Controller, de *deck.Executor, ws *webhook.Store, onQuit func()) *Server {
	host := readPCDisplayName()
	sampler.SetPingHost(cfg.Ping.Host)
	return &Server{
		cfg:      cfg,
		cfgPath:  cfgPath,
		version:  version,
		hostname: host,
		sampler:  sampler,
		media:    mc,
		audioCap: audio.NewCapturer(),
		deck:     de,
		webhooks: ws,
		onQuit:   onQuit,
		upgrader: websocket.Upgrader{
			ReadBufferSize:  1024,
			WriteBufferSize: 8192,
			CheckOrigin:     func(r *http.Request) bool { return true },
		},
		clients:     make(map[*wsClient]ConnectedPhone),
		autoPairWin: true,
	}
}

func (s *Server) isAutoPairAllowed() bool {
	s.mu.RLock()
	defer s.mu.RUnlock()
	return s.autoPairWin
}

func (s *Server) handleLocalSetAutoPair(w http.ResponseWriter, r *http.Request) {
	var body struct {
		Enabled bool `json:"enabled"`
	}
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 1024)).Decode(&body); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json"})
		return
	}
	s.mu.Lock()
	s.autoPairWin = body.Enabled
	s.mu.Unlock()
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "autoPair": body.Enabled})
}

func (s *Server) Handler() http.Handler {
	mux := http.NewServeMux()
	// Public health, Wi-Fi discovery & 1-tap pairing
	mux.HandleFunc("GET /api/health", s.handleHealth)
	mux.HandleFunc("GET /api/discover", s.handleDiscover)
	mux.HandleFunc("POST /api/pair/claim", s.handlePairClaim)
	mux.HandleFunc("GET /favicon.ico", s.handleFavicon)

	// Local-only Desktop App UI & management APIs (127.0.0.1 only)
	mux.HandleFunc("GET /", s.handleDesktopApp)
	mux.HandleFunc("GET /pair", s.handleDesktopApp)
	mux.HandleFunc("GET /api/local/status", s.requireLocal(s.handleLocalStatus))
	mux.HandleFunc("GET /api/local/full-config", s.requireLocal(s.handleLocalGetFullConfig))
	mux.HandleFunc("POST /api/local/full-config", s.requireLocal(s.handleLocalSaveFullConfig))
	mux.HandleFunc("GET /api/local/qr", s.requireLocal(s.handleLocalQR))
	mux.HandleFunc("POST /api/local/token/rotate", s.requireLocal(s.handleLocalRotateToken))
	mux.HandleFunc("GET /api/local/deck", s.requireLocal(s.handleLocalGetDeck))
	mux.HandleFunc("POST /api/local/deck", s.requireLocal(s.handleLocalSaveDeck))
	mux.HandleFunc("POST /api/local/deck/test/{id}", s.requireLocal(s.handleDeckTrigger))
	mux.HandleFunc("POST /api/local/test-notify", s.requireLocal(s.handleNotify))
	mux.HandleFunc("POST /api/local/test-push", s.requireLocal(s.handleLocalTestPush))
	mux.HandleFunc("DELETE /api/local/pushes", s.requireLocal(s.handleLocalClearPushes))
	mux.HandleFunc("POST /api/local/goto/{page}", s.requireLocal(s.handleGotoPage))
	mux.HandleFunc("POST /api/local/refresh-panel", s.requireLocal(s.handleLocalRefreshPanel))
	mux.HandleFunc("GET /api/local/settings", s.requireLocal(s.handleLocalGetSettings))
	mux.HandleFunc("POST /api/local/settings", s.requireLocal(s.handleLocalSaveSettings))
	mux.HandleFunc("POST /api/local/autostart", s.requireLocal(s.handleLocalAutoStart))
	mux.HandleFunc("POST /api/local/autopair", s.requireLocal(s.handleLocalSetAutoPair))
	mux.HandleFunc("POST /api/local/firewall", s.requireLocal(s.handleLocalFirewall))
	mux.HandleFunc("GET /api/local/batteries/debug", s.requireLocal(s.handleLocalBatteriesDebug))
	mux.HandleFunc("POST /api/local/upload-image", s.requireLocal(s.handleLocalUploadImage))
	mux.HandleFunc("GET /api/local/ota/check", s.requireLocal(s.handleLocalOTACheck))
	mux.HandleFunc("POST /api/local/ota/apply", s.requireLocal(s.handleLocalOTAApply))
	mux.HandleFunc("GET /api/local/presets/export", s.requireLocal(s.handleLocalExportPreset))
	mux.HandleFunc("POST /api/local/presets/import", s.requireLocal(s.handleLocalImportPreset))
	mux.HandleFunc("GET /api/local/extdisplay/monitors", s.requireLocal(s.handleLocalExtDisplayMonitors))
	mux.HandleFunc("POST /api/local/extdisplay/open-settings", s.requireLocal(s.handleLocalOpenDisplaySettings))
	mux.HandleFunc("POST /api/local/quit", s.requireLocal(s.handleLocalQuit))

	// Authenticated Tailscale / Android / Webhook APIs
	mux.HandleFunc("GET /api/config/public", s.requireAuth(s.handlePublicConfig))
	mux.HandleFunc("GET /api/media-asset/{name}", s.handleMediaAsset)
	mux.HandleFunc("GET /api/ws", s.requireAuth(s.handleWS))
	mux.HandleFunc("GET /api/extdisplay/stream", s.requireAuth(s.handleExtDisplayStream))
	mux.HandleFunc("POST /api/extdisplay/input", s.requireAuth(s.handleExtDisplayInput))
	mux.HandleFunc("POST /api/media/command", s.requireAuth(s.handleMediaCommand))
	mux.HandleFunc("POST /api/deck/trigger/{id}", s.requireAuth(s.handleDeckTrigger))
	mux.HandleFunc("POST /api/macro", s.requireAuth(s.handleTriggerMacro))
	mux.HandleFunc("GET /api/clipboard", s.requireAuth(s.handleGetClipboard))
	mux.HandleFunc("POST /api/clipboard", s.requireAuth(s.handleSetClipboard))
	mux.HandleFunc("GET /api/audio/apps", s.requireAuth(s.handleGetAppVolumes))
	mux.HandleFunc("POST /api/audio/app-volume", s.requireAuth(s.handleSetAppVolume))
	mux.HandleFunc("GET /api/market", s.requireAuth(s.handleGetMarket))
	mux.HandleFunc("POST /api/power/{action}", s.requireAuth(s.handlePowerAction))
	mux.HandleFunc("POST /api/notes/toggle/{id}", s.requireAuth(s.handleNoteToggle))
	mux.HandleFunc("POST /api/notify", s.requireAuth(s.handleNotify))
	mux.HandleFunc("POST /api/push/{key}", s.requireAuth(s.handlePush))
	mux.HandleFunc("POST /api/goto/{page}", s.requireAuth(s.handleGotoPage))
	return mux
}

func (s *Server) StartLoops(ctx context.Context) {
	go func() {
		for {
			s.cfgMu.RLock()
			ms := s.cfg.PollIntervalMs
			s.cfgMu.RUnlock()
			if ms < 500 {
				ms = 1500
			}
			select {
			case <-ctx.Done():
				return
			case <-time.After(time.Duration(ms) * time.Millisecond):
				if s.ClientCount() == 0 {
					continue
				}
				m := s.sampler.Sample(ctx)
				s.Broadcast("metrics", m)

				med := s.media.Snapshot(ctx)
				if med.Volume < 0 && s.audioCap != nil {
					as := s.audioCap.Snapshot()
					med.Volume = as.Volume
					med.Muted = as.Muted
				}
				s.Broadcast("pc_media", med)
			}
		}
	}()

	go func() {
		ticker := time.NewTicker(65 * time.Millisecond)
		defer ticker.Stop()
		wasActive := false
		for {
			select {
			case <-ctx.Done():
				if s.audioCap != nil {
					s.audioCap.Close()
				}
				return
			case <-ticker.C:
				if s.ClientCount() == 0 || s.audioCap == nil {
					continue
				}
				snap := s.audioCap.Snapshot()
				if snap.Active || wasActive {
					s.Broadcast("audio_spectrum", snap)
					wasActive = snap.Active
				}
			}
		}
	}()

	// v2.4.0 lightweight background loop: Clipboard sync (2.5s), App Volumes (6s), Market Ticker (5m)
	go func() {
		clipTick := time.NewTicker(2500 * time.Millisecond)
		appTick := time.NewTicker(6 * time.Second)
		mktTick := time.NewTicker(60 * time.Second)
		defer clipTick.Stop()
		defer appTick.Stop()
		defer mktTick.Stop()
		lastClip := ""
		sentMarketOnce := false
		for {
			select {
			case <-ctx.Done():
				return
			case <-clipTick.C:
				if s.ClientCount() == 0 {
					continue
				}
				txt := readWindowsClipboard()
				if txt != lastClip {
					lastClip = txt
					s.Broadcast("clipboard", map[string]string{"text": txt})
				}
			case <-appTick.C:
				if s.ClientCount() == 0 {
					continue
				}
				apps := getAppAudioCached(ctx, false)
				s.Broadcast("app_volumes", map[string]any{"apps": apps})
				if !sentMarketOnce {
					sentMarketOnce = true
					go func() {
						m := fetchMarketCached(context.Background())
						s.Broadcast("market", m)
					}()
				}
			case <-mktTick.C:
				if s.ClientCount() == 0 {
					continue
				}
				m := fetchMarketCached(ctx)
				s.Broadcast("market", m)
			}
		}
	}()
}

func (s *Server) ClientCount() int {
	s.mu.RLock()
	defer s.mu.RUnlock()
	return len(s.clients)
}

func (s *Server) ConnectedPhones() []ConnectedPhone {
	s.mu.RLock()
	defer s.mu.RUnlock()
	out := make([]ConnectedPhone, 0, len(s.clients))
	for _, info := range s.clients {
		out = append(out, info)
	}
	return out
}

func (s *Server) Broadcast(msgType string, data any) {
	raw, err := json.Marshal(Envelope{
		Type: msgType,
		TS:   time.Now().UnixMilli(),
		Data: data,
	})
	if err != nil {
		return
	}

	s.mu.RLock()
	defer s.mu.RUnlock()
	for c := range s.clients {
		select {
		case c.send <- raw:
		default:
		}
	}
}

func (s *Server) requireLocal(next http.HandlerFunc) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		if !isLoopback(r.RemoteAddr) {
			writeJSON(w, http.StatusForbidden, map[string]string{"error": "local access only (127.0.0.1)"})
			return
		}
		next(w, r)
	}
}

func (s *Server) requireAuth(next http.HandlerFunc) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		token := extractToken(r)
		s.cfgMu.RLock()
		expected := s.cfg.APIToken
		s.cfgMu.RUnlock()
		if subtle.ConstantTimeCompare([]byte(token), []byte(expected)) != 1 {
			writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
			return
		}
		next(w, r)
	}
}

func extractToken(r *http.Request) string {
	auth := strings.TrimSpace(r.Header.Get("Authorization"))
	if strings.HasPrefix(strings.ToLower(auth), "bearer ") {
		return strings.TrimSpace(auth[7:])
	}
	return strings.TrimSpace(r.URL.Query().Get("token"))
}

func (s *Server) handleFavicon(w http.ResponseWriter, _ *http.Request) {
	w.Header().Set("Content-Type", "image/x-icon")
	w.Header().Set("Cache-Control", "public, max-age=86400")
	_, _ = w.Write(appIconICO)
}

func (s *Server) handleHealth(w http.ResponseWriter, _ *http.Request) {
	s.cfgMu.RLock()
	machID := s.cfg.MachineID
	s.cfgMu.RUnlock()
	writeJSON(w, http.StatusOK, map[string]any{
		"ok":        true,
		"app":       "MonitorBox Lite",
		"machineId": machID,
		"hostname":  s.hostname,
		"version":   s.version,
		"clients":   s.ClientCount(),
	})
}

func (s *Server) handleDesktopApp(w http.ResponseWriter, r *http.Request) {
	if !isLoopback(r.RemoteAddr) {
		http.Error(w, "MonitorBox Lite Desktop UI is only accessible locally on this PC (127.0.0.1).", http.StatusForbidden)
		return
	}
	w.Header().Set("Content-Type", "text/html; charset=utf-8")
	_, _ = w.Write([]byte(desktopAppHTML))
}

func (s *Server) handleLocalStatus(w http.ResponseWriter, r *http.Request) {
	s.cfgMu.RLock()
	listen := s.cfg.Listen
	token := s.cfg.APIToken
	machID := s.cfg.MachineID
	s.cfgMu.RUnlock()

	port := extractPort(listen)
	tsIP := DetectTailscaleIP()
	lanIP := DetectLanIP()
	candidates := s.collectCandidateURLs(port)
	chosenIP := tsIP
	if chosenIP == "" {
		chosenIP = lanIP
	}
	tsURL := fmt.Sprintf("http://127.0.0.1:%s", port)
	if chosenIP != "" {
		tsURL = fmt.Sprintf("http://%s:%s", chosenIP, port)
	}
	pushes, notifs := s.webhooks.Snapshot()

	writeJSON(w, http.StatusOK, map[string]any{
		"machineId":         machID,
		"hostname":          s.hostname,
		"version":           s.version,
		"clients":           s.ClientCount(),
		"phones":            s.ConnectedPhones(),
		"port":              port,
		"tailscaleDetected": tsIP != "",
		"tailscaleIp":       tsIP,
		"lanIp":             lanIP,
		"candidateUrls":     candidates,
		"firewallAllowed":   desktop.IsFirewallAllowed(port),
		"autoPair":          s.isAutoPairAllowed(),
		"tailscaleUrl":      tsURL,
		"token":             token,
		"metrics":           s.sampler.Sample(r.Context()),
		"pcMedia":           s.media.Snapshot(r.Context()),
		"pushes":            pushes,
		"notifications":     notifs,
	})
}

func (s *Server) handleLocalGetFullConfig(w http.ResponseWriter, _ *http.Request) {
	s.cfgMu.RLock()
	cp := *s.cfg
	s.cfgMu.RUnlock()
	writeJSON(w, http.StatusOK, map[string]any{
		"config":    cp,
		"autoStart": desktop.IsAutoStartEnabled(),
	})
}

func (s *Server) handleLocalSaveFullConfig(w http.ResponseWriter, r *http.Request) {
	var incoming config.Config
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 524288)).Decode(&incoming); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid config json: " + err.Error()})
		return
	}

	s.cfgMu.Lock()
	// Preserve existing token if caller didn't send one
	if strings.TrimSpace(incoming.APIToken) == "" {
		incoming.APIToken = s.cfg.APIToken
	}
	incoming.Customized = true
	incoming.Normalize()
	*s.cfg = incoming
	cfgCopy := *s.cfg
	cfgPath := s.cfgPath
	s.cfgMu.Unlock()

	s.sampler.SetPingHost(cfgCopy.Ping.Host)
	s.deck.UpdateConfig(&cfgCopy)

	if cfgPath != "" {
		if err := config.Save(cfgPath, &cfgCopy); err != nil {
			writeJSON(w, http.StatusInternalServerError, map[string]string{"error": err.Error()})
			return
		}
	}

	// Push updated 12x6 layout, shortcuts, appearance & settings to all phones live!
	s.Broadcast("snapshot", s.snapshotData())
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "config": cfgCopy})
}

func (s *Server) handleLocalQR(w http.ResponseWriter, r *http.Request) {
	s.cfgMu.RLock()
	listen := s.cfg.Listen
	token := s.cfg.APIToken
	machID := s.cfg.MachineID
	s.cfgMu.RUnlock()

	port := extractPort(listen)
	allURLs := s.collectCandidateURLs(port)
	url := strings.TrimSpace(r.URL.Query().Get("url"))
	if url == "" || strings.Contains(url, "<") {
		if len(allURLs) > 0 {
			url = allURLs[0]
		} else {
			url = fmt.Sprintf("http://127.0.0.1:%s", port)
		}
	}
	// Ensure chosen URL is first, followed by remaining candidate URLs (Wi-Fi LAN + Tailscale)
	ordered := []string{url}
	for _, u := range allURLs {
		if u != url {
			ordered = append(ordered, u)
		}
	}
	payload, _ := json.Marshal(map[string]any{
		"machineId": machID,
		"url":       url,
		"urls":      ordered,
		"token":     token,
	})
	png, err := qrcode.Encode(string(payload), qrcode.Medium, 240)
	if err != nil {
		http.Error(w, "qr generation failed", http.StatusInternalServerError)
		return
	}
	w.Header().Set("Content-Type", "image/png")
	w.Header().Set("Cache-Control", "no-store")
	_, _ = w.Write(png)
}

func (s *Server) handleLocalRotateToken(w http.ResponseWriter, _ *http.Request) {
	buf := make([]byte, 16)
	_, _ = rand.Read(buf)
	newToken := hex.EncodeToString(buf)

	s.cfgMu.Lock()
	s.cfg.APIToken = newToken
	cfgCopy := *s.cfg
	cfgPath := s.cfgPath
	s.cfgMu.Unlock()

	if cfgPath != "" {
		_ = config.Save(cfgPath, &cfgCopy)
	}
	writeJSON(w, http.StatusOK, map[string]string{"token": newToken})
}

func (s *Server) handleLocalGetSettings(w http.ResponseWriter, _ *http.Request) {
	s.cfgMu.RLock()
	listen := s.cfg.Listen
	poll := s.cfg.PollIntervalMs
	s.cfgMu.RUnlock()
	writeJSON(w, http.StatusOK, map[string]any{
		"listen":         listen,
		"pollIntervalMs": poll,
		"autoStart":      desktop.IsAutoStartEnabled(),
	})
}

func (s *Server) handleLocalSaveSettings(w http.ResponseWriter, r *http.Request) {
	var body struct {
		Listen         string `json:"listen"`
		PollIntervalMs int    `json:"pollIntervalMs"`
	}
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8192)).Decode(&body); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json"})
		return
	}
	s.cfgMu.Lock()
	if strings.TrimSpace(body.Listen) != "" {
		s.cfg.Listen = strings.TrimSpace(body.Listen)
	}
	if body.PollIntervalMs >= 500 && body.PollIntervalMs <= 10000 {
		s.cfg.PollIntervalMs = body.PollIntervalMs
	}
	cfgCopy := *s.cfg
	cfgPath := s.cfgPath
	s.cfgMu.Unlock()

	if cfgPath != "" {
		if err := config.Save(cfgPath, &cfgCopy); err != nil {
			writeJSON(w, http.StatusInternalServerError, map[string]string{"error": err.Error()})
			return
		}
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

func (s *Server) handleLocalAutoStart(w http.ResponseWriter, r *http.Request) {
	var body struct {
		Enabled bool `json:"enabled"`
	}
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 1024)).Decode(&body); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json"})
		return
	}
	if err := desktop.SetAutoStart(body.Enabled); err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": err.Error()})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "enabled": body.Enabled})
}

func (s *Server) handleLocalFirewall(w http.ResponseWriter, _ *http.Request) {
	s.cfgMu.RLock()
	port := extractPort(s.cfg.Listen)
	s.cfgMu.RUnlock()
	if err := desktop.AllowFirewallPort(port); err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": err.Error()})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "firewallAllowed": desktop.IsFirewallAllowed(port)})
}

func (s *Server) handleLocalTestPush(w http.ResponseWriter, r *http.Request) {
	var p webhook.PushValue
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16384)).Decode(&p); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json"})
		return
	}
	if strings.TrimSpace(p.Key) == "" {
		p.Key = "demo"
	}
	saved := s.webhooks.SetPush(p)
	s.Broadcast("push", saved)
	writeJSON(w, http.StatusOK, saved)
}

func (s *Server) handleLocalClearPushes(w http.ResponseWriter, _ *http.Request) {
	s.webhooks.ClearPushes()
	s.Broadcast("snapshot", s.snapshotData())
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

func (s *Server) handleGotoPage(w http.ResponseWriter, r *http.Request) {
	page := strings.TrimSpace(r.PathValue("page"))
	if page == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "page required"})
		return
	}
	s.Broadcast("goto", map[string]string{"page": page})
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "page": page})
}

func (s *Server) handleLocalRefreshPanel(w http.ResponseWriter, _ *http.Request) {
	s.Broadcast("snapshot", s.snapshotData())
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

func (s *Server) handleLocalBatteriesDebug(w http.ResponseWriter, r *http.Request) {
	writeJSON(w, http.StatusOK, map[string]any{
		"snapshot": s.sampler.Sample(r.Context()).Batteries,
		"hidDebug": battery.DebugReport(),
	})
}

func (s *Server) uploadsDir() string {
	base := "."
	if s.cfgPath != "" {
		base = filepath.Dir(s.cfgPath)
	}
	return filepath.Join(base, "uploads")
}

func (s *Server) handleLocalUploadImage(w http.ResponseWriter, r *http.Request) {
	if err := r.ParseMultipartForm(12 << 20); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid multipart form (max 12MB)"})
		return
	}
	file, hdr, err := r.FormFile("file")
	if err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "missing file"})
		return
	}
	defer file.Close()

	ext := strings.ToLower(filepath.Ext(hdr.Filename))
	switch ext {
	case ".png", ".jpg", ".jpeg", ".webp", ".gif":
	default:
		ext = ".png"
	}
	var rnd [8]byte
	_, _ = rand.Read(rnd[:])
	name := hex.EncodeToString(rnd[:]) + ext

	dir := s.uploadsDir()
	if err := os.MkdirAll(dir, 0o755); err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": err.Error()})
		return
	}
	dstPath := filepath.Join(dir, name)
	dst, err := os.Create(dstPath)
	if err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": err.Error()})
		return
	}
	defer dst.Close()
	if _, err := io.Copy(dst, io.LimitReader(file, 12<<20)); err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": err.Error()})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"ok":  true,
		"url": "/api/media-asset/" + name,
	})
}

func (s *Server) handleMediaAsset(w http.ResponseWriter, r *http.Request) {
	if !isLoopback(r.RemoteAddr) {
		token := extractToken(r)
		s.cfgMu.RLock()
		expected := s.cfg.APIToken
		s.cfgMu.RUnlock()
		if subtle.ConstantTimeCompare([]byte(token), []byte(expected)) != 1 {
			writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
			return
		}
	}
	name := filepath.Base(strings.TrimSpace(r.PathValue("name")))
	if name == "" || name == "." || strings.Contains(name, "..") {
		http.NotFound(w, r)
		return
	}
	fullPath := filepath.Join(s.uploadsDir(), name)
	w.Header().Set("Cache-Control", "public, max-age=3600")
	http.ServeFile(w, r, fullPath)
}

func (s *Server) handleLocalQuit(w http.ResponseWriter, _ *http.Request) {
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
	if s.onQuit != nil {
		go func() {
			time.Sleep(150 * time.Millisecond)
			s.onQuit()
		}()
	}
}

func (s *Server) snapshotData() map[string]any {
	s.cfgMu.RLock()
	machID := s.cfg.MachineID
	pubDeck := s.cfg.PublicDeck()
	enabledPages := s.cfg.EnabledPages()
	customized := s.cfg.Customized
	notes := append([]config.NoteItem(nil), s.cfg.Notes...)
	weather := s.cfg.Weather
	ping := s.cfg.Ping
	nowPlaying := s.cfg.NowPlaying
	appearance := s.cfg.Appearance
	device := s.cfg.Device
	extDisplay := s.cfg.ExtDisplay
	s.cfgMu.RUnlock()

	pushes, notifs := s.webhooks.Snapshot()
	return map[string]any{
		"version":       s.version,
		"machineId":     machID,
		"hostname":      s.hostname,
		"customized":    customized,
		"pages":         enabledPages,
		"deckActions":   pubDeck,
		"notes":         notes,
		"extDisplay":    extDisplay,
		"weather":       weather,
		"ping":          ping,
		"nowPlaying":    nowPlaying,
		"appearance":    appearance,
		"device":        device,
		"pushes":        pushes,
		"notifications": notifs,
	}
}

func (s *Server) handlePublicConfig(w http.ResponseWriter, _ *http.Request) {
	writeJSON(w, http.StatusOK, s.snapshotData())
}

func (s *Server) handleLocalGetDeck(w http.ResponseWriter, _ *http.Request) {
	s.cfgMu.RLock()
	actions := append([]config.DeckAction(nil), s.cfg.DeckActions...)
	s.cfgMu.RUnlock()
	writeJSON(w, http.StatusOK, map[string]any{"actions": actions})
}

func (s *Server) handleLocalSaveDeck(w http.ResponseWriter, r *http.Request) {
	var payload struct {
		Actions []config.DeckAction `json:"actions"`
	}
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 65536)).Decode(&payload); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json"})
		return
	}

	cleaned := make([]config.DeckAction, 0, len(payload.Actions))
	seen := make(map[string]bool)
	for i, a := range payload.Actions {
		a.Label = strings.TrimSpace(a.Label)
		if a.Label == "" {
			continue
		}
		a.ID = strings.TrimSpace(a.ID)
		if a.ID == "" {
			a.ID = fmt.Sprintf("btn-%d-%d", time.Now().Unix(), i+1)
		}
		if seen[a.ID] {
			a.ID = fmt.Sprintf("%s-%d", a.ID, i+1)
		}
		seen[a.ID] = true
		if strings.TrimSpace(a.Color) == "" {
			a.Color = "#2dd4bf"
		}
		switch strings.TrimSpace(a.Type) {
		case "app", "url", "media_key", "lock", "screen_off", "sleep":
			a.Type = strings.TrimSpace(a.Type)
		default:
			a.Type = "app"
		}
		a.Target = strings.TrimSpace(a.Target)
		cleaned = append(cleaned, a)
	}

	s.cfgMu.Lock()
	s.cfg.DeckActions = cleaned
	s.cfg.Customized = true
	cfgCopy := *s.cfg
	cfgPath := s.cfgPath
	s.cfgMu.Unlock()

	s.deck.UpdateConfig(&cfgCopy)

	if cfgPath != "" {
		if err := config.Save(cfgPath, &cfgCopy); err != nil {
			writeJSON(w, http.StatusInternalServerError, map[string]string{"error": err.Error()})
			return
		}
	}

	s.Broadcast("snapshot", s.snapshotData())
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "actions": cleaned})
}

func (s *Server) handleWS(w http.ResponseWriter, r *http.Request) {
	wantMach := strings.TrimSpace(r.URL.Query().Get("machineId"))
	s.cfgMu.RLock()
	curMach := s.cfg.MachineID
	s.cfgMu.RUnlock()
	if wantMach != "" && curMach != "" && wantMach != curMach {
		writeJSON(w, http.StatusConflict, map[string]string{
			"error":     "machine_mismatch",
			"machineId": curMach,
		})
		return
	}
	conn, err := s.upgrader.Upgrade(w, r, nil)
	if err != nil {
		return
	}
	client := &wsClient{
		conn: conn,
		send: make(chan []byte, 32),
	}

	info := ConnectedPhone{
		ID:          fmt.Sprintf("p-%d", time.Now().UnixMilli()),
		RemoteAddr:  r.RemoteAddr,
		UserAgent:   r.Header.Get("User-Agent"),
		ConnectedAt: time.Now().UnixMilli(),
	}

	s.mu.Lock()
	s.clients[client] = info
	s.mu.Unlock()

	defer func() {
		s.mu.Lock()
		delete(s.clients, client)
		s.mu.Unlock()
		close(client.send)
		_ = conn.Close()
	}()

	snap, _ := json.Marshal(Envelope{
		Type: "snapshot",
		TS:   time.Now().UnixMilli(),
		Data: s.snapshotData(),
	})
	client.send <- snap

	go func() {
		pingTicker := time.NewTicker(25 * time.Second)
		defer pingTicker.Stop()
		for {
			select {
			case msg, ok := <-client.send:
				_ = conn.SetWriteDeadline(time.Now().Add(5 * time.Second))
				if !ok {
					_ = conn.WriteMessage(websocket.CloseMessage, []byte{})
					return
				}
				if err := conn.WriteMessage(websocket.TextMessage, msg); err != nil {
					return
				}
			case <-pingTicker.C:
				_ = conn.SetWriteDeadline(time.Now().Add(5 * time.Second))
				if err := conn.WriteMessage(websocket.PingMessage, nil); err != nil {
					return
				}
			}
		}
	}()

	conn.SetReadLimit(4096)
	_ = conn.SetReadDeadline(time.Now().Add(70 * time.Second))
	conn.SetPongHandler(func(string) error {
		_ = conn.SetReadDeadline(time.Now().Add(70 * time.Second))
		return nil
	})
	for {
		if _, _, err := conn.ReadMessage(); err != nil {
			break
		}
	}
}

func (s *Server) handleMediaCommand(w http.ResponseWriter, r *http.Request) {
	var cmd media.Command
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8192)).Decode(&cmd); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json"})
		return
	}
	if err := s.media.Execute(r.Context(), cmd); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": err.Error()})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

func (s *Server) handleDeckTrigger(w http.ResponseWriter, r *http.Request) {
	id := r.PathValue("id")
	if err := s.deck.Trigger(r.Context(), id); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": err.Error()})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "id": id})
}

func (s *Server) handlePowerAction(w http.ResponseWriter, r *http.Request) {
	act := strings.TrimSpace(r.PathValue("action"))
	if err := s.deck.RunPowerAction(act); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": err.Error()})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "action": act})
}

func (s *Server) handleNoteToggle(w http.ResponseWriter, r *http.Request) {
	id := strings.TrimSpace(r.PathValue("id"))
	found := false
	s.cfgMu.Lock()
	for i := range s.cfg.Notes {
		if s.cfg.Notes[i].ID == id {
			s.cfg.Notes[i].Done = !s.cfg.Notes[i].Done
			found = true
			break
		}
	}
	cfgCopy := *s.cfg
	cfgPath := s.cfgPath
	s.cfgMu.Unlock()

	if !found {
		writeJSON(w, http.StatusNotFound, map[string]string{"error": "note not found"})
		return
	}
	if cfgPath != "" {
		_ = config.Save(cfgPath, &cfgCopy)
	}
	s.Broadcast("snapshot", s.snapshotData())
	writeJSON(w, http.StatusOK, map[string]any{"ok": true})
}

func (s *Server) handleNotify(w http.ResponseWriter, r *http.Request) {
	var n webhook.Notification
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16384)).Decode(&n); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json"})
		return
	}
	if strings.TrimSpace(n.Title) == "" && strings.TrimSpace(n.Message) == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "title or message required"})
		return
	}
	saved := s.webhooks.AddNotification(n)
	s.Broadcast("notify", saved)
	writeJSON(w, http.StatusOK, saved)
}

func (s *Server) handlePush(w http.ResponseWriter, r *http.Request) {
	key := strings.TrimSpace(r.PathValue("key"))
	if key == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "key required"})
		return
	}
	var p webhook.PushValue
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16384)).Decode(&p); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json"})
		return
	}
	p.Key = key
	saved := s.webhooks.SetPush(p)
	s.Broadcast("push", saved)
	writeJSON(w, http.StatusOK, saved)
}

func DetectTailscaleIP() string {
	_, tsNet, _ := net.ParseCIDR("100.64.0.0/10")

	// Layer 1: prefer interfaces explicitly named "Tailscale"
	if ifaces, err := net.Interfaces(); err == nil {
		for _, iface := range ifaces {
			if !strings.Contains(strings.ToLower(iface.Name), "tailscale") {
				continue
			}
			if addrs, err := iface.Addrs(); err == nil {
				for _, a := range addrs {
					if ip := extractIPv4(a); ip != nil && tsNet.Contains(ip) {
						return ip.String()
					}
				}
			}
		}
	}

	// Layer 2: scan all system unicast addresses directly (ignores misleading adapter flags on Windows Wintun)
	if addrs, err := net.InterfaceAddrs(); err == nil {
		for _, a := range addrs {
			if ip := extractIPv4(a); ip != nil && tsNet.Contains(ip) {
				return ip.String()
			}
		}
	}

	// Layer 3 & 4: query tailscale.exe ip -4 and ipconfig fallback on Windows
	return desktop.DetectTailscaleCLI()
}

func DetectLanIP() string {
	_, tsNet, _ := net.ParseCIDR("100.64.0.0/10")
	ifaces, err := net.Interfaces()
	if err != nil {
		return ""
	}
	for _, iface := range ifaces {
		if iface.Flags&net.FlagUp == 0 || iface.Flags&net.FlagLoopback != 0 {
			continue
		}
		addrs, err := iface.Addrs()
		if err != nil {
			continue
		}
		for _, a := range addrs {
			ip := extractIPv4(a)
			if ip != nil && !ip.IsLoopback() && !tsNet.Contains(ip) && ip.IsPrivate() {
				return ip.String()
			}
		}
	}
	return ""
}

func extractIPv4(a net.Addr) net.IP {
	var ip net.IP
	switch v := a.(type) {
	case *net.IPNet:
		ip = v.IP
	case *net.IPAddr:
		ip = v.IP
	}
	if ip == nil {
		return nil
	}
	return ip.To4()
}

func isLoopback(remoteAddr string) bool {
	host, _, err := net.SplitHostPort(remoteAddr)
	if err != nil {
		host = remoteAddr
	}
	ip := net.ParseIP(strings.Trim(host, "[]"))
	return ip != nil && ip.IsLoopback()
}

func extractPort(listen string) string {
	_, port, err := net.SplitHostPort(listen)
	if err == nil && port != "" {
		return port
	}
	return "5353"
}

func writeJSON(w http.ResponseWriter, status int, v any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(v)
}
