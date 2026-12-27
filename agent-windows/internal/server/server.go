package server

import (
	"context"
	"crypto/subtle"
	"encoding/base64"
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
	qrcode "github.com/skip2/go-qrcode"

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
	cfgMu    sync.RWMutex
	cfg      *config.Config
	cfgPath  string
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

func New(cfg *config.Config, cfgPath string, version string, sampler *monitor.Sampler, mc media.Controller, de *deck.Executor, ws *webhook.Store) *Server {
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
	mux.HandleFunc("GET /", s.handlePairPage)
	mux.HandleFunc("GET /api/local/deck", s.handleLocalGetDeck)
	mux.HandleFunc("POST /api/local/deck", s.handleLocalSaveDeck)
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

func (s *Server) handleLocalGetDeck(w http.ResponseWriter, r *http.Request) {
	if !isLoopback(r.RemoteAddr) {
		writeJSON(w, http.StatusForbidden, map[string]string{"error": "local access only (127.0.0.1)"})
		return
	}
	s.cfgMu.RLock()
	actions := append([]config.DeckAction(nil), s.cfg.DeckActions...)
	s.cfgMu.RUnlock()
	writeJSON(w, http.StatusOK, map[string]any{"actions": actions})
}

func (s *Server) handleLocalSaveDeck(w http.ResponseWriter, r *http.Request) {
	if !isLoopback(r.RemoteAddr) {
		writeJSON(w, http.StatusForbidden, map[string]string{"error": "local access only (127.0.0.1)"})
		return
	}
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

	// Push live deck update to all connected Android panels immediately.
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

	// Send initial snapshot immediately upon connection.
	snap, _ := json.Marshal(Envelope{
		Type: "snapshot",
		TS:   time.Now().UnixMilli(),
		Data: s.snapshotData(),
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
		http.Error(w, "Pairing & settings page is only accessible locally on this PC (127.0.0.1).", http.StatusForbidden)
		return
	}

	s.cfgMu.RLock()
	listen := s.cfg.Listen
	token := s.cfg.APIToken
	s.cfgMu.RUnlock()

	port := extractPort(listen)
	tsIP := DetectTailscaleIP()
	url := fmt.Sprintf("http://%s:%s", tsIP, port)
	if tsIP == "" {
		url = fmt.Sprintf("http://<your-tailscale-ip>:%s", port)
	}

	qrPayload, _ := json.Marshal(map[string]string{
		"url":   url,
		"token": token,
	})
	qrDataURI := ""
	if pngBytes, err := qrcode.Encode(string(qrPayload), qrcode.Medium, 240); err == nil {
		qrDataURI = "data:image/png;base64," + base64.StdEncoding.EncodeToString(pngBytes)
	}

	const tpl = `<!doctype html>
<html lang="vi">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>MonitorBox Lite — Cấu hình & Ghép nối</title>
<style>
  :root { color-scheme: dark; }
  * { box-sizing: border-box; }
  body { font-family: system-ui, -apple-system, sans-serif; background:#090d14; color:#e5e7eb; max-width:900px; margin:28px auto; padding:0 18px 48px; }
  h1 { margin:0 0 4px; font-size:24px; color:#38bdf8; }
  .sub { color:#9ca3af; font-size:13px; margin-bottom:20px; }
  .grid { display:grid; grid-template-columns: 1fr; gap:18px; }
  .card { background:#111827; border:1px solid #1f2937; border-radius:16px; padding:22px; }
  .card h2 { margin:0 0 14px; font-size:16px; color:#f9fafb; display:flex; align-items:center; justify-content:space-between; }
  .pair-row { display:flex; flex-wrap:wrap; gap:22px; align-items:center; }
  .qr-box { background:#fff; padding:10px; border-radius:14px; width:210px; height:210px; display:flex; align-items:center; justify-content:center; flex-shrink:0; }
  .qr-box img { width:100%; height:100%; image-rendering:pixelated; }
  .pair-info { flex:1; min-width:260px; }
  label { display:block; font-size:11px; color:#9ca3af; margin-top:12px; text-transform:uppercase; letter-spacing:0.06em; }
  code { display:block; background:#030712; border:1px solid #374151; padding:10px 12px; border-radius:10px; margin-top:5px; font-size:14px; word-break:break-all; color:#f9fafb; }
  .deck-list { display:flex; flex-direction:column; gap:10px; }
  .deck-item { display:grid; grid-template-columns: 1.2fr 0.9fr 1.6fr 64px auto; gap:8px; align-items:center; background:#0b1220; border:1px solid #1f2937; border-radius:12px; padding:10px; }
  @media (max-width: 720px) { .deck-item { grid-template-columns: 1fr 1fr; } }
  input, select { background:#030712; border:1px solid #374151; color:#f9fafb; border-radius:8px; padding:8px 10px; font-size:13px; width:100%; }
  input[type=color] { padding:2px; height:36px; cursor:pointer; }
  .btn { border:0; border-radius:10px; padding:9px 14px; font-size:13px; font-weight:600; cursor:pointer; }
  .btn-primary { background:#38bdf8; color:#030712; }
  .btn-secondary { background:#1e293b; color:#e5e7eb; }
  .btn-danger { background:#7f1d1d; color:#fecaca; padding:8px 10px; }
  .actions-bar { display:flex; gap:10px; align-items:center; margin-top:14px; flex-wrap:wrap; }
  .status { font-size:13px; color:#22c55e; }
  .hint { font-size:12px; color:#9ca3af; margin-top:8px; line-height:1.5; }
</style>
</head>
<body>
  <h1>MonitorBox Lite — Windows Agent</h1>
  <div class="sub">Hostname: <b>{{.Hostname}}</b> · Phiên bản {{.Version}} · Chỉ truy cập cục bộ (127.0.0.1)</div>

  <div class="grid">
    <div class="card">
      <h2>1. Ghép nối nhanh với điện thoại Android (Tailscale)</h2>
      <div class="pair-row">
        {{if .QRDataURI}}
        <div class="qr-box"><img src="{{.QRDataURI}}" alt="MonitorBox Lite QR"></div>
        {{end}}
        <div class="pair-info">
          <div>Mở app <b>MonitorBox Lite</b> trên Android → chạm biểu tượng cài đặt → bấm <b>Quét QR</b> để kết nối ngay.</div>
          <label>Tailscale Agent URL</label>
          <code>{{.URL}}</code>
          <label>API Token</label>
          <code>{{.Token}}</code>
        </div>
      </div>
    </div>

    <div class="card">
      <h2>
        <span>2. Chỉnh sửa Control Deck</span>
        <button class="btn btn-secondary" type="button" onclick="addRow()">+ Thêm nút</button>
      </h2>
      <div id="deckList" class="deck-list"></div>
      <div class="actions-bar">
        <button class="btn btn-primary" type="button" onclick="saveDeck()">Lưu & Đồng bộ xuống điện thoại</button>
        <span id="saveStatus" class="status"></span>
      </div>
      <div class="hint">
        Loại hành động: <b>app</b> (vd: <code>notepad.exe</code>, <code>wt.exe</code>, <code>taskmgr.exe</code>) ·
        <b>url</b> (vd: <code>https://youtube.com</code>) ·
        <b>media_key</b> (<code>play_pause</code>, <code>next</code>, <code>prev</code>, <code>mute</code>, <code>vol_up</code>, <code>vol_down</code>) ·
        <b>lock</b> (khóa màn hình Windows).
      </div>
    </div>
  </div>

<script>
let deckActions = [];

async function loadDeck() {
  const res = await fetch('/api/local/deck');
  const data = await res.json();
  deckActions = data.actions || [];
  renderDeck();
}

function renderDeck() {
  const root = document.getElementById('deckList');
  root.innerHTML = '';
  deckActions.forEach((a, idx) => {
    const row = document.createElement('div');
    row.className = 'deck-item';
    row.innerHTML =
      '<input placeholder="Tên nút" value="' + esc(a.label) + '" oninput="deckActions[' + idx + '].label=this.value">' +
      '<select onchange="deckActions[' + idx + '].type=this.value">' +
        opt('app', 'Mở App', a.type) +
        opt('url', 'Mở URL', a.type) +
        opt('media_key', 'Phím Media', a.type) +
        opt('lock', 'Khóa PC', a.type) +
      '</select>' +
      '<input placeholder="Lệnh / URL / media_key" value="' + esc(a.target) + '" oninput="deckActions[' + idx + '].target=this.value">' +
      '<input type="color" value="' + esc(a.color || '#38bdf8') + '" oninput="deckActions[' + idx + '].color=this.value">' +
      '<button class="btn btn-danger" type="button" onclick="removeRow(' + idx + ')">Xóa</button>';
    root.appendChild(row);
  });
}

function opt(val, text, cur) {
  return '<option value="' + val + '"' + (cur === val ? ' selected' : '') + '>' + text + '</option>';
}

function esc(s) {
  return String(s || '').replace(/&/g,'&amp;').replace(/"/g,'&quot;').replace(/</g,'&lt;').replace(/>/g,'&gt;');
}

function addRow() {
  deckActions.push({ id: 'btn-' + Date.now(), label: 'Nút mới', icon: 'bolt', color: '#38bdf8', type: 'app', target: '' });
  renderDeck();
}

function removeRow(idx) {
  deckActions.splice(idx, 1);
  renderDeck();
}

async function saveDeck() {
  const st = document.getElementById('saveStatus');
  st.textContent = 'Đang lưu...';
  const res = await fetch('/api/local/deck', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ actions: deckActions })
  });
  if (res.ok) {
    const data = await res.json();
    deckActions = data.actions || [];
    renderDeck();
    st.textContent = 'Đã lưu vào config.json và đồng bộ trực tiếp xuống điện thoại!';
    setTimeout(() => { st.textContent = ''; }, 4000);
  } else {
    st.textContent = 'Lỗi khi lưu cấu hình.';
  }
}

loadDeck();
</script>
</body>
</html>`

	t, err := template.New("pair").Parse(tpl)
	if err != nil {
		log.Printf("pair template error: %v", err)
		http.Error(w, "internal error", http.StatusInternalServerError)
		return
	}
	w.Header().Set("Content-Type", "text/html; charset=utf-8")
	_ = t.Execute(w, map[string]any{
		"URL":       url,
		"Token":     token,
		"Hostname":  s.hostname,
		"Version":   s.version,
		"QRDataURI": template.URL(qrDataURI),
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
