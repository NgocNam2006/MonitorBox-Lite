//go:build windows

package deck

import (
	"fmt"
	"strings"
	"syscall"
	"time"
)

var (
	macroUser32    = syscall.NewLazyDLL("user32.dll")
	macroKeybdEv   = macroUser32.NewProc("keybd_event")
)

const macroKeyUp = 0x0002

func parseVK(token string) (byte, bool) {
	t := strings.ToUpper(strings.TrimSpace(token))
	switch t {
	case "CTRL", "CONTROL":
		return 0x11, true
	case "SHIFT":
		return 0x10, true
	case "ALT":
		return 0x12, true
	case "WIN", "LWIN", "META", "SUPER":
		return 0x5B, true
	case "TAB":
		return 0x09, true
	case "ENTER", "RETURN":
		return 0x0D, true
	case "ESC", "ESCAPE":
		return 0x1B, true
	case "SPACE":
		return 0x20, true
	case "BACKSPACE", "BS":
		return 0x08, true
	case "DEL", "DELETE":
		return 0x2E, true
	case "PRINTSCREEN", "PRTSC":
		return 0x2C, true
	case "UP":
		return 0x26, true
	case "DOWN":
		return 0x28, true
	case "LEFT":
		return 0x25, true
	case "RIGHT":
		return 0x27, true
	case "MUTE":
		return 0xAD, true
	case "PLAY", "PLAYPAUSE":
		return 0xB3, true
	}
	if len(t) == 1 {
		c := t[0]
		if (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') {
			return c, true
		}
	}
	if strings.HasPrefix(t, "F") && len(t) >= 2 && len(t) <= 3 {
		n := 0
		for i := 1; i < len(t); i++ {
			if t[i] < '0' || t[i] > '9' {
				return 0, false
			}
			n = n*10 + int(t[i]-'0')
		}
		if n >= 1 && n <= 24 {
			return byte(0x6F + n), true
		}
	}
	return 0, false
}

// sendHotkeyCombo presses a Windows hotkey combo like "Ctrl+Shift+M", "Win+Shift+S", "Alt+Tab", "F13".
func sendHotkeyCombo(combo string) error {
	parts := strings.Split(combo, "+")
	var keys []byte
	for _, p := range parts {
		if vk, ok := parseVK(p); ok {
			keys = append(keys, vk)
		}
	}
	if len(keys) == 0 {
		return fmt.Errorf("invalid macro combo: %s", combo)
	}
	for _, vk := range keys {
		_, _, _ = macroKeybdEv.Call(uintptr(vk), 0, 0, 0)
		time.Sleep(12 * time.Millisecond)
	}
	time.Sleep(25 * time.Millisecond)
	for i := len(keys) - 1; i >= 0; i-- {
		_, _, _ = macroKeybdEv.Call(uintptr(keys[i]), 0, macroKeyUp, 0)
		time.Sleep(12 * time.Millisecond)
	}
	return nil
}
