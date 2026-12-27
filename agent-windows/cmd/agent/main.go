package main

import (
	"context"
	"flag"
	"fmt"
	"log"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/config"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/deck"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/media"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/monitor"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/server"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/webhook"
)

var version = "dev"

func main() {
	cfgPath := flag.String("config", "config.json", "Path to MonitorBox Lite config.json")
	listenOverride := flag.String("listen", "", "Override listen address (e.g. :5353)")
	flag.Parse()

	cfg, created, err := config.LoadOrCreate(*cfgPath)
	if err != nil {
		log.Fatalf("Failed to load config (%s): %v", *cfgPath, err)
	}
	if *listenOverride != "" {
		cfg.Listen = *listenOverride
	}

	if created {
		log.Printf("Created new config at %s with a fresh API token.", *cfgPath)
	}

	sampler := monitor.NewSampler()
	mediaCtrl := media.NewController()
	deckExec := deck.NewExecutor(cfg, mediaCtrl)
	webhookStore := webhook.NewStore()

	srv := server.New(cfg, *cfgPath, version, sampler, mediaCtrl, deckExec, webhookStore)

	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()

	srv.StartLoops(ctx)

	httpSrv := &http.Server{
		Addr:              cfg.Listen,
		Handler:           srv.Handler(),
		ReadHeaderTimeout: 10 * time.Second,
	}

	tsIP := server.DetectTailscaleIP()
	fmt.Println("==========================================")
	fmt.Printf(" MonitorBox Lite Agent (%s)\n", version)
	fmt.Printf(" Listening: %s\n", cfg.Listen)
	if tsIP != "" {
		fmt.Printf(" Tailscale URL: http://%s%s\n", tsIP, cfg.Listen)
	} else {
		fmt.Println(" Tailscale IP: (not detected - start Tailscale or use your PC Tailscale IP)")
	}
	fmt.Printf(" Pair page: http://127.0.0.1%s/pair\n", cfg.Listen)
	fmt.Printf(" API Token: %s\n", cfg.APIToken)
	fmt.Println("==========================================")

	go func() {
		<-ctx.Done()
		shutCtx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()
		_ = httpSrv.Shutdown(shutCtx)
	}()

	if err := httpSrv.ListenAndServe(); err != nil && err != http.ErrServerClosed {
		log.Fatalf("Server error: %v", err)
	}
}
