package server

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"path/filepath"
	"strings"
	"testing"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/config"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/deck"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/media"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/monitor"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/webhook"
)

func newTestServer(t *testing.T) (*Server, *config.Config) {
	t.Helper()
	cfg := config.Default()
	cfg.APIToken = "test-secret-token"
	cfgPath := filepath.Join(t.TempDir(), "config.json")
	mc := media.NewController()
	de := deck.NewExecutor(cfg, mc)
	ws := webhook.NewStore()
	srv := New(cfg, cfgPath, "test", monitor.NewSampler(), mc, de, ws, nil)
	return srv, cfg
}

func TestHealthAndAuthAndDesktopAPIs(t *testing.T) {
	srv, cfg := newTestServer(t)
	h := srv.Handler()

	// 1. Health works without auth
	req := httptest.NewRequest(http.MethodGet, "/api/health", nil)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK {
		t.Fatalf("expected 200 health, got %d", rec.Code)
	}

	// 2. Public config rejects missing auth
	req = httptest.NewRequest(http.MethodGet, "/api/config/public", nil)
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusUnauthorized {
		t.Fatalf("expected 401 without token, got %d", rec.Code)
	}

	// 3. Public config strips private command targets
	req = httptest.NewRequest(http.MethodGet, "/api/config/public", nil)
	req.Header.Set("Authorization", "Bearer "+cfg.APIToken)
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK || strings.Contains(rec.Body.String(), "taskmgr.exe") {
		t.Fatalf("unexpected public config response: %d", rec.Code)
	}

	// 4. Local-only APIs block non-loopback
	req = httptest.NewRequest(http.MethodGet, "/api/local/status", nil)
	req.RemoteAddr = "100.64.0.22:50000"
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusForbidden {
		t.Fatalf("expected 403 for remote local/status, got %d", rec.Code)
	}

	// 5. Desktop App UI, favicon, full-config and QR endpoint work on 127.0.0.1
	req = httptest.NewRequest(http.MethodGet, "/favicon.ico", nil)
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK || rec.Body.Len() == 0 {
		t.Fatalf("expected 200 favicon.ico, got %d", rec.Code)
	}

	req = httptest.NewRequest(http.MethodGet, "/api/local/full-config", nil)
	req.RemoteAddr = "127.0.0.1:50000"
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK || !strings.Contains(rec.Body.String(), `"pages"`) {
		t.Fatalf("expected 200 full-config with pages, got %d", rec.Code)
	}

	req = httptest.NewRequest(http.MethodGet, "/", nil)
	req.RemoteAddr = "127.0.0.1:50000"
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK || !strings.Contains(rec.Body.String(), "MonitorBox Lite") {
		t.Fatalf("expected 200 desktop app HTML, got %d", rec.Code)
	}

	req = httptest.NewRequest(http.MethodGet, "/api/local/qr?url=http://100.64.0.1:5353", nil)
	req.RemoteAddr = "127.0.0.1:50000"
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK || rec.Header().Get("Content-Type") != "image/png" {
		t.Fatalf("expected 200 PNG QR, got %d (%s)", rec.Code, rec.Header().Get("Content-Type"))
	}

	// 6. Wi-Fi discovery & 1-tap LAN/Tailscale pair claim
	req = httptest.NewRequest(http.MethodGet, "/api/discover", nil)
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK || !strings.Contains(rec.Body.String(), `"MonitorBox Lite"`) {
		t.Fatalf("expected 200 /api/discover, got %d: %s", rec.Code, rec.Body.String())
	}

	req = httptest.NewRequest(http.MethodPost, "/api/pair/claim", bytes.NewBufferString(`{}`))
	req.RemoteAddr = "192.168.1.25:51000"
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK || !strings.Contains(rec.Body.String(), `"token"`) {
		t.Fatalf("expected 200 /api/pair/claim on private LAN, got %d: %s", rec.Code, rec.Body.String())
	}

	// Public internet IP must be rejected by /api/pair/claim
	req = httptest.NewRequest(http.MethodPost, "/api/pair/claim", bytes.NewBufferString(`{}`))
	req.RemoteAddr = "8.8.8.8:51000"
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusForbidden {
		t.Fatalf("expected 403 /api/pair/claim for public IP, got %d", rec.Code)
	}

	// 7. Local deck save & token rotation
	saveBody := `{"actions":[{"id":"calc","label":"Calculator","color":"#22c55e","type":"app","target":"calc.exe"}]}`
	req = httptest.NewRequest(http.MethodPost, "/api/local/deck", bytes.NewBufferString(saveBody))
	req.RemoteAddr = "127.0.0.1:50000"
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK {
		t.Fatalf("expected 200 local deck save, got %d", rec.Code)
	}

	req = httptest.NewRequest(http.MethodPost, "/api/local/token/rotate", nil)
	req.RemoteAddr = "127.0.0.1:50000"
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK {
		t.Fatalf("expected 200 token rotate, got %d", rec.Code)
	}
	var rot map[string]string
	_ = json.Unmarshal(rec.Body.Bytes(), &rot)
	if rot["token"] == "" || rot["token"] == "test-secret-token" {
		t.Fatalf("expected rotated token, got %+v", rot)
	}
}
