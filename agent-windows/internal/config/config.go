package config

import (
	"crypto/rand"
	"encoding/hex"
	"encoding/json"
	"errors"
	"os"
	"strings"
)

type DeckAction struct {
	ID     string `json:"id"`
	Label  string `json:"label"`
	Icon   string `json:"icon"`
	Color  string `json:"color"`
	Type   string `json:"type"`   // app | url | media_key | lock
	Target string `json:"target"` // kept private on PC; stripped in PublicDeckAction
}

type PublicDeckAction struct {
	ID    string `json:"id"`
	Label string `json:"label"`
	Icon  string `json:"icon"`
	Color string `json:"color"`
}

type Config struct {
	Listen         string       `json:"listen"`
	APIToken       string       `json:"api_token"`
	PollIntervalMs int          `json:"poll_interval_ms"`
	DeckActions    []DeckAction `json:"deck_actions"`
}

func Default() *Config {
	return &Config{
		Listen:         ":5353",
		APIToken:       generateToken(),
		PollIntervalMs: 1500,
		DeckActions: []DeckAction{
			{ID: "mute-toggle", Label: "Mute PC", Icon: "volume_off", Color: "#ef4444", Type: "media_key", Target: "mute"},
			{ID: "play-pause", Label: "Play / Pause", Icon: "play_pause", Color: "#3b82f6", Type: "media_key", Target: "play_pause"},
			{ID: "open-taskmgr", Label: "Task Mgr", Icon: "memory", Color: "#10b981", Type: "app", Target: "taskmgr.exe"},
			{ID: "open-terminal", Label: "Terminal", Icon: "terminal", Color: "#8b5cf6", Type: "app", Target: "wt.exe"},
			{ID: "open-youtube", Label: "YouTube", Icon: "public", Color: "#f97316", Type: "url", Target: "https://www.youtube.com"},
			{ID: "lock-pc", Label: "Lock PC", Icon: "lock", Color: "#64748b", Type: "lock", Target: ""},
		},
	}
}

func LoadOrCreate(path string) (*Config, bool, error) {
	data, err := os.ReadFile(path)
	if err != nil {
		if errors.Is(err, os.ErrNotExist) {
			cfg := Default()
			if saveErr := Save(path, cfg); saveErr != nil {
				return cfg, true, saveErr
			}
			return cfg, true, nil
		}
		return nil, false, err
	}

	var cfg Config
	if err := json.Unmarshal(data, &cfg); err != nil {
		return nil, false, err
	}

	changed := cfg.Normalize()
	if changed {
		_ = Save(path, &cfg)
	}
	return &cfg, false, nil
}

func (c *Config) Normalize() bool {
	changed := false
	if strings.TrimSpace(c.Listen) == "" {
		c.Listen = ":5353"
		changed = true
	}
	if strings.TrimSpace(c.APIToken) == "" || strings.HasPrefix(c.APIToken, "CHANGE_ME") {
		c.APIToken = generateToken()
		changed = true
	}
	if c.PollIntervalMs < 500 || c.PollIntervalMs > 10000 {
		c.PollIntervalMs = 1500
		changed = true
	}
	if c.DeckActions == nil {
		c.DeckActions = Default().DeckActions
		changed = true
	}
	return changed
}

func (c *Config) PublicDeck() []PublicDeckAction {
	out := make([]PublicDeckAction, 0, len(c.DeckActions))
	for _, a := range c.DeckActions {
		if strings.TrimSpace(a.ID) == "" {
			continue
		}
		out = append(out, PublicDeckAction{
			ID:    a.ID,
			Label: a.Label,
			Icon:  a.Icon,
			Color: a.Color,
		})
	}
	return out
}

func (c *Config) FindAction(id string) (DeckAction, bool) {
	for _, a := range c.DeckActions {
		if a.ID == id {
			return a, true
		}
	}
	return DeckAction{}, false
}

func Save(path string, cfg *Config) error {
	raw, err := json.MarshalIndent(cfg, "", "  ")
	if err != nil {
		return err
	}
	return os.WriteFile(path, raw, 0o600)
}

func generateToken() string {
	buf := make([]byte, 16)
	if _, err := rand.Read(buf); err != nil {
		return "monitorbox-dev-token-0001"
	}
	return hex.EncodeToString(buf)
}
