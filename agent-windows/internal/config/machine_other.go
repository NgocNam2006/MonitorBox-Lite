//go:build !windows

package config

import (
	"crypto/sha256"
	"encoding/hex"
	"os"
	"strings"
	"sync"
)

var (
	machineIDOnce sync.Once
	cachedMachID  string
)

func CurrentMachineID() string {
	machineIDOnce.Do(func() {
		host, _ := os.Hostname()
		home, _ := os.UserHomeDir()
		sum := sha256.Sum256([]byte("monitorbox-lite-v1:" + strings.ToLower(host+"|"+home)))
		cachedMachID = "mbx-" + hex.EncodeToString(sum[:8])
	})
	return cachedMachID
}
