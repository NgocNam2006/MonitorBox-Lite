package deck

import (
	"context"
	"fmt"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/config"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/media"
)

type Executor struct {
	cfg   *config.Config
	media media.Controller
}

func NewExecutor(cfg *config.Config, mc media.Controller) *Executor {
	return &Executor{cfg: cfg, media: mc}
}

func (e *Executor) Trigger(ctx context.Context, id string) error {
	action, ok := e.cfg.FindAction(id)
	if !ok {
		return fmt.Errorf("unknown action id: %s", id)
	}
	switch action.Type {
	case "media_key":
		return e.media.Execute(ctx, media.Command{Action: action.Target})
	case "app":
		return launchApp(action.Target)
	case "url":
		return openURL(action.Target)
	case "lock":
		return lockWorkstation()
	default:
		return fmt.Errorf("unsupported action type: %s", action.Type)
	}
}
