//go:build windows

package deck

import (
	"fmt"
	"os/exec"
	"strings"
	"syscall"
)

var (
	user32Deck      = syscall.NewLazyDLL("user32.dll")
	procLockStation = user32Deck.NewProc("LockWorkStation")
)

func launchApp(target string) error {
	target = strings.TrimSpace(target)
	if target == "" {
		return fmt.Errorf("empty app target")
	}
	cmd := exec.Command("cmd", "/C", "start", "", target)
	return cmd.Start()
}

func openURL(url string) error {
	url = strings.TrimSpace(url)
	if !strings.HasPrefix(url, "http://") && !strings.HasPrefix(url, "https://") {
		return fmt.Errorf("url must start with http:// or https://")
	}
	cmd := exec.Command("rundll32", "url.dll,FileProtocolHandler", url)
	return cmd.Start()
}

func lockWorkstation() error {
	r, _, err := procLockStation.Call()
	if r == 0 {
		return err
	}
	return nil
}
