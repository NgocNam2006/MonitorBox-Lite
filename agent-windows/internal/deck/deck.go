package deck

import (
	"context"
	"fmt"
	"sync"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/config"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/media"
)

type Executor struct {
	mu    sync.RWMutex
	cfg   *config.Config
	media media.Controller
}

func NewExecutor(cfg *config.Config, mc media.Controller) *Executor {
	return &Executor{cfg: cfg, media: mc}
}

func (e *Executor) UpdateConfig(cfg *config.Config) {
	e.mu.Lock()
	e.cfg = cfg
	e.mu.Unlock()
}

func (e *Executor) Trigger(ctx context.Context, id string) error {
	e.mu.RLock()
	action, ok := e.cfg.FindAction(id)
	e.mu.RUnlock()
	if !ok {
		return fmt.Errorf("unknown action id: %s", id)
	}
	switch action.Type {
	case "media_key":
		return e.media.Execute(ctx, media.Command{Action: action.Target})
	case "app":
		return launchApp(action.Target, action.Args, action.WorkingDir)
	case "url":
		return openURL(action.Target)
	case "lock":
		return lockWorkstation()
	case "screen_off":
		return turnScreenOff()
	case "sleep":
		return sleepWorkstation()
	case "macro":
		return sendHotkeyCombo(action.Target)
	default:
		return fmt.Errorf("unsupported action type: %s", action.Type)
	}
}

func (e *Executor) TriggerMacro(combo string) error {
	return sendHotkeyCombo(combo)
}

func (e *Executor) RunPowerAction(action string) error {
	switch action {
	case "lock":
		return lockWorkstation()
	case "screen_off":
		return turnScreenOff()
	case "sleep":
		return sleepWorkstation()
	default:
		return fmt.Errorf("unsupported power action: %s", action)
	}
}
