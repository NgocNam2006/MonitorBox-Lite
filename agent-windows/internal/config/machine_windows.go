//go:build windows

package config

import (
	"crypto/sha256"
	"encoding/hex"
	"os"
	"strings"
	"sync"

	"golang.org/x/sys/windows/registry"
)

var (
	machineIDOnce sync.Once
	cachedMachID  string
)

// CurrentMachineID returns a stable, unique per-Windows-installation ID derived from HKLM MachineGuid.
func CurrentMachineID() string {
	machineIDOnce.Do(func() {
		var raw string
		k, err := registry.OpenKey(registry.LOCAL_MACHINE, `SOFTWARE\Microsoft\Cryptography`, registry.QUERY_VALUE|registry.WOW64_64KEY)
		if err == nil {
			defer k.Close()
			if v, _, err := k.GetStringValue("MachineGuid"); err == nil && strings.TrimSpace(v) != "" {
				raw = strings.TrimSpace(v)
			}
		}
		if raw == "" {
			host, _ := os.Hostname()
			home, _ := os.UserHomeDir()
			raw = host + "|" + home
		}
		sum := sha256.Sum256([]byte("monitorbox-lite-v1:" + strings.ToLower(raw)))
		cachedMachID = "mbx-" + hex.EncodeToString(sum[:8])
	})
	return cachedMachID
}
