package main

import (
	"context"
	"flag"
	"fmt"
	"log"
	"net"
	"net/http"
	"os"
	"os/signal"
	"path/filepath"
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

var version = "v1.1.0"

func main() {
	defaultCfg := "config.json"
	if exe, err := os.Executable(); err == nil {
		defaultCfg = filepath.Join(filepath.Dir(exe), "config.json")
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

	port := "5353"
	if _, p, err := net.SplitHostPort(cfg.Listen); err == nil && p != "" {
		port = p
	}
	appURL := fmt.Sprintf("http://127.0.0.1:%s/", port)

	ln, err := net.Listen("tcp", cfg.Listen)
	if err != nil {
		// If another instance is already listening on this port, just focus/open its desktop window and exit cleanly.
		if !*minimized {
			desktop.OpenAppWindow(appURL)
		}
		return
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

	// Keep the app alive with a native Windows System Tray icon (no CMD console window).
	desktop.RunTray(appURL, stop, ctx.Done())
}
