package config

import (
	"path/filepath"
	"testing"
)

func TestLoadOrCreateAndPublicDeck(t *testing.T) {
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

	pub := cfg.PublicDeck()
	if len(pub) == 0 {
		t.Fatalf("expected default deck actions")
	}
	if _, ok := cfg.FindAction("mute-toggle"); !ok {
		t.Fatalf("expected mute-toggle action to exist")
	}

	cfg2, created2, err := LoadOrCreate(path)
	if err != nil {
		t.Fatalf("second LoadOrCreate error: %v", err)
	}
	if created2 {
		t.Fatalf("expected created=false on second run")
	}
	if cfg2.APIToken != cfg.APIToken {
		t.Fatalf("token should persist across reloads")
	}
}
