package server

import (
	"context"
	"crypto/subtle"
	"encoding/json"
	"fmt"
	"html/template"
	"log"
	"net"
	"net/http"
	"os"
	"strings"
	"sync"
	"time"

	"github.com/gorilla/websocket"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/config"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/deck"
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
	cfg      *config.Config
	version  string
	hostname string
	sampler  *monitor.Sampler
	media    media.Controller
	deck     *deck.Executor
	webhooks *webhook.Store

	upgrader websocket.Upgrader
	mu       sync.RWMutex
	clients  map[*wsClient]struct{}
}

type wsClient struct {
	conn *websocket.Conn
	send chan []byte
}

func New(cfg *config.Config, version string, sampler *monitor.Sampler, mc media.Controller, de *deck.Executor, ws *webhook.Store) *Server {
	host, _ := os.Hostname()
	if host == "" {
		host = "Windows-PC"
	}
	return &Server{
		cfg:      cfg,
		version:  version,
		hostname: host,
		sampler:  sampler,
		media:    mc,
		deck:     de,
		webhooks: ws,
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
	mux.HandleFunc("GET /api/health", s.handleHealth)
	mux.HandleFunc("GET /pair", s.handlePairPage)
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
			// Drop slow client frame rather than blocking hub.
		}
	}
}

func (s *Server) requireAuth(next http.HandlerFunc) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		token := extractToken(r)
		if subtle.ConstantTimeCompare([]byte(token), []byte(s.cfg.APIToken)) != 1 {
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

func (s *Server) handlePublicConfig(w http.ResponseWriter, _ *http.Request) {
	pushes, notifs := s.webhooks.Snapshot()
	writeJSON(w, http.StatusOK, map[string]any{
		"hostname":      s.hostname,
		"deckActions":   s.cfg.PublicDeck(),
		"pushes":        pushes,
		"notifications": notifs,
	})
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

	// Send initial snapshot immediately upon connection.
	pushes, notifs := s.webhooks.Snapshot()
	snap, _ := json.Marshal(Envelope{
		Type: "snapshot",
		TS:   time.Now().UnixMilli(),
		Data: map[string]any{
			"hostname":      s.hostname,
			"deckActions":   s.cfg.PublicDeck(),
			"pushes":        pushes,
			"notifications": notifs,
		},
	})
	client.send <- snap

	// Writer goroutine.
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

	// Reader loop (keeps connection alive and detects disconnects).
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

func (s *Server) handlePairPage(w http.ResponseWriter, r *http.Request) {
	if !isLoopback(r.RemoteAddr) {
		http.Error(w, "Pairing page is only accessible locally on this PC (127.0.0.1).", http.StatusForbidden)
		return
	}

	port := extractPort(s.cfg.Listen)
	tsIP := DetectTailscaleIP()
	url := fmt.Sprintf("http://%s:%s", tsIP, port)
	if tsIP == "" {
		url = fmt.Sprintf("http://<your-tailscale-ip>:%s", port)
	}

	const tpl = `<!doctype html>
<html lang="vi">
<head>
<meta charset="utf-8">
<title>MonitorBox Lite — Kết nối Tailscale</title>
<style>
  body { font-family: system-ui, -apple-system, sans-serif; background:#0b0f17; color:#e5e7eb; max-width:620px; margin:40px auto; padding:0 20px; }
  .card { background:#111827; border:1px solid #1f2937; border-radius:16px; padding:24px; }
  h1 { margin-top:0; font-size:22px; color:#38bdf8; }
  label { display:block; font-size:12px; color:#9ca3af; margin-top:16px; text-transform:uppercase; letter-spacing:0.06em; }
  code { display:block; background:#030712; border:1px solid #374151; padding:12px 14px; border-radius:10px; margin-top:6px; font-size:15px; word-break:break-all; color:#f9fafb; }
  .note { margin-top:18px; font-size:13px; color:#9ca3af; line-height:1.5; }
</style>
</head>
<body>
  <div class="card">
    <h1>MonitorBox Lite — Windows Agent</h1>
    <p>Mở ứng dụng <b>MonitorBox Lite</b> trên điện thoại Android (đã bật Tailscale) và nhập thông tin bên dưới:</p>
    <label>Tailscale Agent URL</label>
    <code>{{.URL}}</code>
    <label>API Token</label>
    <code>{{.Token}}</code>
    <p class="note">Hostname: <b>{{.Hostname}}</b> · Trang này chỉ mở được từ 127.0.0.1 để giữ bí mật token.</p>
  </div>
</body>
</html>`

	t, err := template.New("pair").Parse(tpl)
	if err != nil {
		log.Printf("pair template error: %v", err)
		http.Error(w, "internal error", http.StatusInternalServerError)
		return
	}
	w.Header().Set("Content-Type", "text/html; charset=utf-8")
	_ = t.Execute(w, map[string]string{
		"URL":      url,
		"Token":    s.cfg.APIToken,
		"Hostname": s.hostname,
	})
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
