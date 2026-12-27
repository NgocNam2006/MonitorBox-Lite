package server

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/config"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/deck"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/media"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/monitor"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/webhook"
)

func newTestServer() (*Server, *config.Config) {
	cfg := config.Default()
	cfg.APIToken = "test-secret-token"
	mc := media.NewController()
	de := deck.NewExecutor(cfg, mc)
	ws := webhook.NewStore()
	srv := New(cfg, "test", monitor.NewSampler(), mc, de, ws)
	return srv, cfg
}

func TestHealthAndAuthAndWebhooks(t *testing.T) {
	srv, cfg := newTestServer()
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

	// 4. Notify & Push webhooks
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
