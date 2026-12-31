package battery

import "testing"

func TestKindOfAndDeduplicateNodes(t *testing.T) {
	if got := KindOf("Logitech MX Master 3S", ""); got != "mouse" {
		t.Fatalf("expected mouse, got %s", got)
	}
	if got := KindOf("Sony WH-1000XM5", ""); got != "headphones" {
		t.Fatalf("expected headphones, got %s", got)
	}
	if got := KindOf("AirPods Pro", ""); got != "headphones" {
		t.Fatalf("expected headphones, got %s", got)
	}
	if got := KindOf("Keychron K2", ""); got != "keyboard" {
		t.Fatalf("expected keyboard, got %s", got)
	}

	tVal := true
	fVal := false
	nodes := []RawNode{
		{InstanceID: `BTHENUM\DEV_AABBCCDDEEFF\8&1234`, Connected: &tVal, Level: -1},
		{InstanceID: `BTHLE\DEV_AABBCCDDEEFF\9&5678`, Name: "Razer Basilisk V3", Connected: &fVal, Level: 78},
		{InstanceID: `BTHENUM\{0000111e-0000-1000-8000-00805f9b34fb}_LOCALMFG&0002\7&111&0&112233445566_C00000000`, Name: "Galaxy Buds2 Pro Hands-Free AG Audio", Connected: &tVal, Level: 90},
	}

	devs := DeduplicateNodes(nodes)
	if len(devs) != 2 {
		t.Fatalf("expected 2 deduplicated devices, got %d: %+v", len(devs), devs)
	}
	if devs[0].Kind != "mouse" || devs[0].Level != 78 {
		t.Fatalf("expected mouse 78%% first, got %+v", devs[0])
	}
	if devs[1].Kind != "headphones" || devs[1].Name != "Galaxy Buds2 Pro" || devs[1].Level != 90 {
		t.Fatalf("expected cleaned headphones 90%% second, got %+v", devs[1])
	}
}
