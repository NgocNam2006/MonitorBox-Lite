package main

import (
	"context"
	"encoding/json"
	"flag"
	"fmt"
	"log"
	"net"
	"net/http"
	"os"
	"os/signal"
	"path/filepath"
	"strings"
	"syscall"
	"time"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/config"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/deck"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/desktop"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/media"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/monitor"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/server"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/webhook"
)

var version = "v2.5.1"

func main() {
	defaultCfg := config.DefaultIsolatedConfigPath()
	// One-time seamless migration if a legacy config.json sits next to the .exe and this machine has no isolated config yet
	if _, err := os.Stat(defaultCfg); os.IsNotExist(err) {
		if exe, eErr := os.Executable(); eErr == nil {
			legacyCfg := filepath.Join(filepath.Dir(exe), "config.json")
			if raw, rErr := os.ReadFile(legacyCfg); rErr == nil && len(raw) > 0 {
				_ = os.MkdirAll(filepath.Dir(defaultCfg), 0o700)
				_ = os.WriteFile(defaultCfg, raw, 0o600)
			}
		}
	}

	cfgPath := flag.String("config", defaultCfg, "Path to MonitorBox Lite config.json")
	listenOverride := flag.String("listen", "", "Override listen address (e.g. :5353)")
	minimized := flag.Bool("minimized", false, "Start minimized in the system tray without opening the desktop window")
	flag.Parse()

	cfg, _, err := config.LoadOrCreate(*cfgPath)
	if err != nil {
		log.Fatalf("Failed to load config (%s): %v", *cfgPath, err)
	}
	if *listenOverride != "" {
		cfg.Listen = *listenOverride
	}

	port := "5353"
	if _, p, err := net.SplitHostPort(cfg.Listen); err == nil && p != "" {
		port = p
	}
	appURL := fmt.Sprintf("http://127.0.0.1:%s/", port)

	ln, err := net.Listen("tcp", cfg.Listen)
	if err != nil {
		// Check if an older version of MonitorBox Lite is holding the port; if so, ask it to quit and replace it seamlessly!
		if shouldReplaceRunningInstance(port, version) {
			requestLocalQuit(port)
			for attempt := 0; attempt < 15; attempt++ {
				time.Sleep(200 * time.Millisecond)
				ln, err = net.Listen("tcp", cfg.Listen)
				if err == nil {
					break
				}
			}
		}
		if err != nil {
			// Same version is already running — just open its desktop window and exit cleanly.
			if !*minimized {
				desktop.OpenAppWindow(appURL)
			}
			return
		}
	}

	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()

	sampler := monitor.NewSampler()
	mediaCtrl := media.NewController()
	deckExec := deck.NewExecutor(cfg, mediaCtrl)
	webhookStore := webhook.NewStore()

	srv := server.New(cfg, *cfgPath, version, sampler, mediaCtrl, deckExec, webhookStore, stop)
	srv.StartLoops(ctx)
	srv.StartUDPDiscovery(ctx)

	httpSrv := &http.Server{
		Addr:              cfg.Listen,
		Handler:           srv.Handler(),
		ReadHeaderTimeout: 10 * time.Second,
	}

	go func() {
		if err := httpSrv.Serve(ln); err != nil && err != http.ErrServerClosed {
			log.Printf("HTTP server error: %v", err)
			stop()
		}
	}()

	if !*minimized {
		go func() {
			time.Sleep(250 * time.Millisecond)
			desktop.OpenAppWindow(appURL)
		}()
	}

	go func() {
		<-ctx.Done()
		shutCtx, cancel := context.WithTimeout(context.Background(), 3*time.Second)
		defer cancel()
		_ = httpSrv.Shutdown(shutCtx)
	}()

	desktop.RunTray(appURL, stop, ctx.Done())
}

func shouldReplaceRunningInstance(port, myVer string) bool {
	client := &http.Client{Timeout: 1200 * time.Millisecond}
	resp, err := client.Get(fmt.Sprintf("http://127.0.0.1:%s/api/health", port))
	if err != nil {
		return false
	}
	defer resp.Body.Close()
	var body struct {
		App     string `json:"app"`
		Version string `json:"version"`
	}
	if err := json.NewDecoder(resp.Body).Decode(&body); err != nil {
		return false
	}
	if !strings.Contains(body.App, "MonitorBox") {
		return false
	}
	return strings.TrimSpace(body.Version) != strings.TrimSpace(myVer)
}

func requestLocalQuit(port string) {
	client := &http.Client{Timeout: 1200 * time.Millisecond}
	req, err := http.NewRequest(http.MethodPost, fmt.Sprintf("http://127.0.0.1:%s/api/local/quit", port), strings.NewReader("{}"))
	if err != nil {
		return
	}
	resp, err := client.Do(req)
	if err == nil && resp != nil {
		_ = resp.Body.Close()
	}
}
