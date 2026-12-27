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
	srv := New(cfg, cfgPath, "test", monitor.NewSampler(), mc, de, ws)
	return srv, cfg
}

func TestHealthAndAuthAndWebhooks(t *testing.T) {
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

	// 3. Public config succeeds with token and strips private targets
	req = httptest.NewRequest(http.MethodGet, "/api/config/public", nil)
	req.Header.Set("Authorization", "Bearer "+cfg.APIToken)
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK {
		t.Fatalf("expected 200 public config, got %d", rec.Code)
	}
	if strings.Contains(rec.Body.String(), "taskmgr.exe") {
		t.Fatalf("public config leaked private command target")
	}

	// 4. Local-only deck editor blocks non-loopback and saves on 127.0.0.1
	saveBody := `{"actions":[{"id":"calc","label":"Calculator","color":"#22c55e","type":"app","target":"calc.exe"}]}`
	req = httptest.NewRequest(http.MethodPost, "/api/local/deck", bytes.NewBufferString(saveBody))
	req.RemoteAddr = "100.64.0.22:50000"
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusForbidden {
		t.Fatalf("expected 403 for remote deck edit, got %d", rec.Code)
	}

	req = httptest.NewRequest(http.MethodPost, "/api/local/deck", bytes.NewBufferString(saveBody))
	req.RemoteAddr = "127.0.0.1:50000"
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK {
		t.Fatalf("expected 200 for local deck edit, got %d: %s", rec.Code, rec.Body.String())
	}

	// 5. Pair page serves QR code on 127.0.0.1
	req = httptest.NewRequest(http.MethodGet, "/pair", nil)
	req.RemoteAddr = "127.0.0.1:50000"
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK || !strings.Contains(rec.Body.String(), "data:image/png;base64,") {
		t.Fatalf("expected 200 pair page with QR image, got %d", rec.Code)
	}

	// 6. Notify & Push webhooks
	body := bytes.NewBufferString(`{"title":"Deploy","message":"Done"}`)
	req = httptest.NewRequest(http.MethodPost, "/api/notify", body)
	req.Header.Set("Authorization", "Bearer "+cfg.APIToken)
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK {
		t.Fatalf("expected 200 notify, got %d", rec.Code)
	}

	pushBody := bytes.NewBufferString(`{"label":"CI","value":"GREEN","color":"#22c55e"}`)
	req = httptest.NewRequest(http.MethodPost, "/api/push/ci", pushBody)
	req.Header.Set("Authorization", "Bearer "+cfg.APIToken)
	rec = httptest.NewRecorder()
	h.ServeHTTP(rec, req)
	if rec.Code != http.StatusOK {
		t.Fatalf("expected 200 push, got %d", rec.Code)
	}
	var pv webhook.PushValue
	if err := json.Unmarshal(rec.Body.Bytes(), &pv); err != nil || pv.Key != "ci" || pv.Value != "GREEN" {
		t.Fatalf("unexpected push response: %s", rec.Body.String())
	}
}
