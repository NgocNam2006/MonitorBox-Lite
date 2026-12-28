//go:build !windows

package deck

import "fmt"

func launchApp(target, _, _ string) error {
	return fmt.Errorf("launchApp(%s) is only supported on Windows", target)
}

func openURL(url string) error {
	return fmt.Errorf("openURL(%s) is only supported on Windows", url)
}

func lockWorkstation() error {
	return fmt.Errorf("lockWorkstation is only supported on Windows")
}

func turnScreenOff() error {
	return fmt.Errorf("turnScreenOff is only supported on Windows")
}

func sleepWorkstation() error {
	return fmt.Errorf("sleepWorkstation is only supported on Windows")
}
