//go:build !windows

package deck

func sendHotkeyCombo(_ string) error {
	return nil
}
