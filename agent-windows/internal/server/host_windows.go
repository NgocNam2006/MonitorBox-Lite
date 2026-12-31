//go:build windows

package server

import (
	"os"
	"strings"
	"syscall"
	"unicode/utf16"
	"unsafe"
)

var (
	advapi32Host        = syscall.NewLazyDLL("advapi32.dll")
	procRegOpenKeyExW   = advapi32Host.NewProc("RegOpenKeyExW")
	procRegQueryValueEx = advapi32Host.NewProc("RegQueryValueExW")
	procRegCloseKey     = advapi32Host.NewProc("RegCloseKey")
)

const (
	hkeyLocalMachine = 0x80000002
	keyRead          = 0x20019
)

func readPCDisplayName() string {
	mfg := cleanMfg(readRegString(hkeyLocalMachine, `HARDWARE\DESCRIPTION\System\BIOS`, "SystemManufacturer"))
	prod := strings.TrimSpace(readRegString(hkeyLocalMachine, `HARDWARE\DESCRIPTION\System\BIOS`, "SystemProductName"))

	// Strip trailing model SKU suffix like "_FA507NU" if clean name exists, or keep readable model
	if idx := strings.Index(prod, "_"); idx > 4 {
		prod = strings.TrimSpace(prod[:idx])
	}

	isGeneric := func(s string) bool {
		l := strings.ToLower(s)
		return l == "" || strings.Contains(l, "to be filled") || strings.Contains(l, "default string") || strings.Contains(l, "system product")
	}

	if !isGeneric(prod) {
		if mfg != "" && !strings.HasPrefix(strings.ToLower(prod), strings.ToLower(mfg)) {
			return mfg + " " + prod
		}
		return prod
	}

	host, _ := os.Hostname()
	if host == "" {
		return "Windows PC"
	}
	return host
}

func cleanMfg(s string) string {
	s = strings.TrimSpace(s)
	l := strings.ToLower(s)
	switch {
	case strings.Contains(l, "asus"):
		return "ASUS"
	case strings.Contains(l, "lenovo"):
		return "Lenovo"
	case strings.Contains(l, "hewlett") || l == "hp":
		return "HP"
	case strings.Contains(l, "dell"):
		return "Dell"
	case strings.Contains(l, "acer"):
		return "Acer"
	case strings.Contains(l, "micro-star") || l == "msi":
		return "MSI"
	case strings.Contains(l, "gigabyte"):
		return "Gigabyte"
	case strings.Contains(l, "razer"):
		return "Razer"
	case strings.Contains(l, "apple"):
		return "Apple"
	default:
		return s
	}
}

func readRegString(root uintptr, subKey, valueName string) string {
	sk, err := syscall.UTF16PtrFromString(subKey)
	if err != nil {
		return ""
	}
	vn, err := syscall.UTF16PtrFromString(valueName)
	if err != nil {
		return ""
	}
	var hKey uintptr
	r, _, _ := procRegOpenKeyExW.Call(root, uintptr(unsafe.Pointer(sk)), 0, keyRead, uintptr(unsafe.Pointer(&hKey)))
	if r != 0 || hKey == 0 {
		return ""
	}
	defer procRegCloseKey.Call(hKey)

	var buf [256]uint16
	bufBytes := uint32(len(buf) * 2)
	var valType uint32
	r, _, _ = procRegQueryValueEx.Call(
		hKey,
		uintptr(unsafe.Pointer(vn)),
		0,
		uintptr(unsafe.Pointer(&valType)),
		uintptr(unsafe.Pointer(&buf[0])),
		uintptr(unsafe.Pointer(&bufBytes)),
	)
	if r != 0 || bufBytes < 2 {
		return ""
	}
	n := int(bufBytes / 2)
	if n > len(buf) {
		n = len(buf)
	}
	for i := 0; i < n; i++ {
		if buf[i] == 0 {
			return strings.TrimSpace(string(utf16.Decode(buf[:i])))
		}
	}
	return strings.TrimSpace(string(utf16.Decode(buf[:n])))
}
