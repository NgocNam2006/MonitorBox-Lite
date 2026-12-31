//go:build !windows

package desktop

import "os/exec"

func HideCommandWindow(_ *exec.Cmd) {}

func OpenAppWindow(_ string) {}

func IsAutoStartEnabled() bool { return false }

func SetAutoStart(_ bool) error { return nil }

func IsFirewallAllowed(_ string) bool { return true }

func AllowFirewallPort(_ string) error { return nil }

func DetectTailscaleCLI() string { return "" }

func RunTray(_ string, _ func(), quitCh <-chan struct{}) {
	<-quitCh
}
