package server

import (
	"context"
	"crypto/rand"
	"crypto/subtle"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"net"
	"net/http"
	"os"
	"strings"
	"sync"
	"time"

	"github.com/gorilla/websocket"
	qrcode "github.com/skip2/go-qrcode"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/config"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/deck"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/desktop"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/media"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/monitor"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/webhook"
)

type Envelope struct {
	Type string `json:"type"`
	TS   int64  `json:"ts"`
	Data any    `json:"data"`
}

type Server struct {
	cfgMu    sync.RWMutex
	cfg      *config.Config
	cfgPath  string
	version  string
	hostname string
	sampler  *monitor.Sampler
	media    media.Controller
	deck     *deck.Executor
	webhooks *webhook.Store
	onQuit   func()

	upgrader websocket.Upgrader
	mu       sync.RWMutex
	clients  map[*wsClient]struct{}
}

type wsClient struct {
	conn *websocket.Conn
	send chan []byte
}

func New(cfg *config.Config, cfgPath string, version string, sampler *monitor.Sampler, mc media.Controller, de *deck.Executor, ws *webhook.Store, onQuit func()) *Server {
	host, _ := os.Hostname()
	if host == "" {
		host = "Windows-PC"
	}
	return &Server{
		cfg:      cfg,
		cfgPath:  cfgPath,
		version:  version,
		hostname: host,
		sampler:  sampler,
		media:    mc,
		deck:     de,
		webhooks: ws,
		onQuit:   onQuit,
		upgrader: websocket.Upgrader{
			ReadBufferSize:  1024,
			WriteBufferSize: 4096,
			CheckOrigin:     func(r *http.Request) bool { return true },
		},
		clients: make(map[*wsClient]struct{}),
	}
}

func (s *Server) Handler() http.Handler {
	mux := http.NewServeMux()
	// Public health check
	mux.HandleFunc("GET /api/health", s.handleHealth)

	// Local-only Desktop App UI & management APIs (127.0.0.1 only)
	mux.HandleFunc("GET /", s.handleDesktopApp)
	mux.HandleFunc("GET /pair", s.handleDesktopApp)
	mux.HandleFunc("GET /api/local/status", s.requireLocal(s.handleLocalStatus))
	mux.HandleFunc("GET /api/local/qr", s.requireLocal(s.handleLocalQR))
	mux.HandleFunc("POST /api/local/token/rotate", s.requireLocal(s.handleLocalRotateToken))
	mux.HandleFunc("GET /api/local/deck", s.requireLocal(s.handleLocalGetDeck))
	mux.HandleFunc("POST /api/local/deck", s.requireLocal(s.handleLocalSaveDeck))
	mux.HandleFunc("POST /api/local/deck/test/{id}", s.requireLocal(s.handleDeckTrigger))
	mux.HandleFunc("POST /api/local/test-notify", s.requireLocal(s.handleNotify))
	mux.HandleFunc("POST /api/local/test-push", s.requireLocal(s.handleLocalTestPush))
	mux.HandleFunc("GET /api/local/settings", s.requireLocal(s.handleLocalGetSettings))
	mux.HandleFunc("POST /api/local/settings", s.requireLocal(s.handleLocalSaveSettings))
	mux.HandleFunc("POST /api/local/autostart", s.requireLocal(s.handleLocalAutoStart))
	mux.HandleFunc("POST /api/local/quit", s.requireLocal(s.handleLocalQuit))

	// Authenticated Tailscale / Android APIs
	mux.HandleFunc("GET /api/config/public", s.requireAuth(s.handlePublicConfig))
	mux.HandleFunc("GET /api/ws", s.requireAuth(s.handleWS))
	mux.HandleFunc("POST /api/media/command", s.requireAuth(s.handleMediaCommand))
	mux.HandleFunc("POST /api/deck/trigger/{id}", s.requireAuth(s.handleDeckTrigger))
	mux.HandleFunc("POST /api/notify", s.requireAuth(s.handleNotify))
	mux.HandleFunc("POST /api/push/{key}", s.requireAuth(s.handlePush))
	return mux
}

func (s *Server) StartLoops(ctx context.Context) {
	interval := time.Duration(s.cfg.PollIntervalMs) * time.Millisecond
	if interval < 500*time.Millisecond {
		interval = 1500 * time.Millisecond
	}

	go func() {
		ticker := time.NewTicker(interval)
		defer ticker.Stop()
		for {
			select {
			case <-ctx.Done():
				return
			case <-ticker.C:
				if s.ClientCount() == 0 {
					continue
				}
				m := s.sampler.Sample(ctx)
				s.Broadcast("metrics", m)

				med := s.media.Snapshot(ctx)
				s.Broadcast("pc_media", med)
			}
		}
	}()
}

func (s *Server) ClientCount() int {
	s.mu.RLock()
	defer s.mu.RUnlock()
	return len(s.clients)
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

func (s *Server) handleHealth(w http.ResponseWriter, _ *http.Request) {
	writeJSON(w, http.StatusOK, map[string]any{
		"ok":       true,
		"app":      "MonitorBox Lite",
		"hostname": s.hostname,
		"version":  s.version,
		"clients":  s.ClientCount(),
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
	s.cfgMu.RUnlock()

	port := extractPort(listen)
	tsIP := DetectTailscaleIP()
	tsURL := fmt.Sprintf("http://%s:%s", tsIP, port)
	if tsIP == "" {
		tsURL = fmt.Sprintf("http://<your-tailscale-ip>:%s", port)
	}

	writeJSON(w, http.StatusOK, map[string]any{
		"hostname":          s.hostname,
		"version":           s.version,
		"clients":           s.ClientCount(),
		"port":              port,
		"tailscaleDetected": tsIP != "",
		"tailscaleUrl":      tsURL,
		"token":             token,
		"metrics":           s.sampler.Sample(r.Context()),
	})
}

func (s *Server) handleLocalQR(w http.ResponseWriter, r *http.Request) {
	s.cfgMu.RLock()
	listen := s.cfg.Listen
	token := s.cfg.APIToken
	s.cfgMu.RUnlock()

	url := strings.TrimSpace(r.URL.Query().Get("url"))
	if url == "" {
		port := extractPort(listen)
		tsIP := DetectTailscaleIP()
		if tsIP != "" {
			url = fmt.Sprintf("http://%s:%s", tsIP, port)
		} else {
			url = fmt.Sprintf("http://127.0.0.1:%s", port)
		}
	}
	payload, _ := json.Marshal(map[string]string{
		"url":   url,
		"token": token,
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

func (s *Server) handleLocalTestPush(w http.ResponseWriter, r *http.Request) {
	var p webhook.PushValue
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16384)).Decode(&p); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json"})
		return
	}
	if strings.TrimSpace(p.Key) == "" {
		p.Key = "status"
	}
	saved := s.webhooks.SetPush(p)
	s.Broadcast("push", saved)
	writeJSON(w, http.StatusOK, saved)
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
	pubDeck := s.cfg.PublicDeck()
	s.cfgMu.RUnlock()
	pushes, notifs := s.webhooks.Snapshot()
	return map[string]any{
		"hostname":      s.hostname,
		"deckActions":   pubDeck,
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
			a.Color = "#38bdf8"
		}
		switch strings.TrimSpace(a.Type) {
		case "app", "url", "media_key", "lock":
			a.Type = strings.TrimSpace(a.Type)
		default:
			a.Type = "app"
		}
		a.Target = strings.TrimSpace(a.Target)
		cleaned = append(cleaned, a)
	}

	s.cfgMu.Lock()
	s.cfg.DeckActions = cleaned
	cfgCopy := *s.cfg
	cfgPath := s.cfgPath
	s.cfgMu.Unlock()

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
	conn, err := s.upgrader.Upgrade(w, r, nil)
	if err != nil {
		return
	}
	client := &wsClient{
		conn: conn,
		send: make(chan []byte, 32),
	}

	s.mu.Lock()
	s.clients[client] = struct{}{}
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
	ifaces, err := net.Interfaces()
	if err != nil {
		return ""
	}
	for _, iface := range ifaces {
		if iface.Flags&net.FlagUp == 0 {
			continue
		}
		addrs, err := iface.Addrs()
		if err != nil {
			continue
		}
		for _, a := range addrs {
			var ip net.IP
			switch v := a.(type) {
			case *net.IPNet:
				ip = v.IP
			case *net.IPAddr:
				ip = v.IP
			}
			if ip == nil {
				continue
			}
			ip4 := ip.To4()
			if ip4 != nil && tsNet.Contains(ip4) {
				return ip4.String()
			}
		}
	}
	return ""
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
