package config

import (
	"path/filepath"
	"testing"
)

func TestLoadOrCreatePagesAndPublicDeck(t *testing.T) {
	dir := t.TempDir()
	path := filepath.Join(dir, "config.json")

	cfg, created, err := LoadOrCreate(path)
	if err != nil {
		t.Fatalf("LoadOrCreate error: %v", err)
	}
	if !created {
		t.Fatalf("expected created=true on first run")
	}
	if len(cfg.APIToken) < 16 {
		t.Fatalf("expected generated token, got %q", cfg.APIToken)
	}
	if len(cfg.Pages) < 1 || len(cfg.EnabledPages()) != 1 {
		t.Fatalf("expected 1 enabled home page by default, got %d", len(cfg.EnabledPages()))
	}

	pub := cfg.PublicDeck()
	if len(pub) == 0 {
		t.Fatalf("expected default deck actions")
	}
	if _, ok := cfg.FindAction("mute-toggle"); !ok {
		t.Fatalf("expected mute-toggle action to exist")
	}

	cfg2, created2, err := LoadOrCreate(path)
	if err != nil || created2 || cfg2.APIToken != cfg.APIToken {
		t.Fatalf("reload mismatch: err=%v created2=%v", err, created2)
	}
}
