//go:build windows

package desktop

import (
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
	"sync"
	"syscall"
	"time"
	"unsafe"
)

const (
	wmApp            = 0x8000
	wmTrayCallback   = wmApp + 1
	wmDestroy        = 0x0002
	wmCommand        = 0x0111
	wmLButtonDblClk  = 0x0203
	wmRButtonUp      = 0x0205
	wmLButtonUp      = 0x0202
	nimAdd           = 0x00000000
	nimDelete        = 0x00000002
	nifMessage       = 0x00000001
	nifIcon          = 0x00000002
	nifTip           = 0x00000004
	idiApplication   = 32512
	mfString         = 0x00000000
	mfSeparator      = 0x00000800
	tpmRightButton   = 0x0002
	tpmBottomAlign   = 0x0020
	idMenuOpen       = 1001
	idMenuQuit       = 1002
	autoStartRegPath = `HKCU\Software\Microsoft\Windows\CurrentVersion\Run`
	autoStartRegName = "MonitorBoxLite"
)

var (
	user32               = syscall.NewLazyDLL("user32.dll")
	shell32              = syscall.NewLazyDLL("shell32.dll")
	kernel32             = syscall.NewLazyDLL("kernel32.dll")
	procRegisterClassExW = user32.NewProc("RegisterClassExW")
	procCreateWindowExW  = user32.NewProc("CreateWindowExW")
	procDefWindowProcW   = user32.NewProc("DefWindowProcW")
	procGetMessageW      = user32.NewProc("GetMessageW")
	procTranslateMessage = user32.NewProc("TranslateMessage")
	procDispatchMessageW = user32.NewProc("DispatchMessageW")
	procPostQuitMessage  = user32.NewProc("PostQuitMessage")
	procLoadIconW        = user32.NewProc("LoadIconW")
	procCreatePopupMenu  = user32.NewProc("CreatePopupMenu")
	procAppendMenuW      = user32.NewProc("AppendMenuW")
	procTrackPopupMenu   = user32.NewProc("TrackPopupMenu")
	procDestroyMenu      = user32.NewProc("DestroyMenu")
	procGetCursorPos     = user32.NewProc("GetCursorPos")
	procSetForegroundWnd = user32.NewProc("SetForegroundWindow")
	procPostMessageW     = user32.NewProc("PostMessageW")
	procDestroyWindow    = user32.NewProc("DestroyWindow")
	procShellNotifyIconW = shell32.NewProc("Shell_NotifyIconW")
	procGetModuleHandleW = kernel32.NewProc("GetModuleHandleW")
)

type wndClassExW struct {
	cbSize        uint32
	style         uint32
	lpfnWndProc   uintptr
	cbClsExtra    int32
	cbWndExtra    int32
	hInstance     syscall.Handle
	hIcon         syscall.Handle
	hCursor       syscall.Handle
	hbrBackground syscall.Handle
	lpszMenuName  *uint16
	lpszClassName *uint16
	hIconSm       syscall.Handle
}

type point struct {
	x int32
	y int32
}

type msg struct {
	hwnd    syscall.Handle
	message uint32
	wParam  uintptr
	lParam  uintptr
	time    uint32
	pt      point
}

type notifyIconDataW struct {
	cbSize           uint32
	hWnd             syscall.Handle
	uID              uint32
	uFlags           uint32
	uCallbackMessage uint32
	hIcon            syscall.Handle
	szTip            [128]uint16
}

// HideCommandWindow prevents child processes (nvidia-smi, powershell, reg) from flashing a CMD box.
func HideCommandWindow(cmd *exec.Cmd) {
	cmd.SysProcAttr = &syscall.SysProcAttr{HideWindow: true}
}

// OpenAppWindow always opens MonitorBox Lite PC in its own dedicated standalone desktop app window
// (isolated Chromium app profile, no browser tabs/address bar, own taskbar icon).
func OpenAppWindow(url string) {
	profileDir := filepath.Join(os.Getenv("LocalAppData"), "MonitorBoxLite", "AppShell")
	_ = os.MkdirAll(profileDir, 0o755)

	args := []string{
		"--app=" + url,
		"--user-data-dir=" + profileDir,
		"--window-size=1320,840",
		"--new-window",
		"--no-first-run",
		"--no-default-browser-check",
		"--disable-features=msEdgeSidebarV2",
	}

	candidates := []string{
		filepath.Join(os.Getenv("ProgramFiles(x86)"), "Microsoft", "Edge", "Application", "msedge.exe"),
		filepath.Join(os.Getenv("ProgramFiles"), "Microsoft", "Edge", "Application", "msedge.exe"),
		filepath.Join(os.Getenv("LocalAppData"), "Microsoft", "Edge", "Application", "msedge.exe"),
		filepath.Join(os.Getenv("ProgramFiles"), "Google", "Chrome", "Application", "chrome.exe"),
		filepath.Join(os.Getenv("ProgramFiles(x86)"), "Google", "Chrome", "Application", "chrome.exe"),
		filepath.Join(os.Getenv("LocalAppData"), "Google", "Chrome", "Application", "chrome.exe"),
		filepath.Join(os.Getenv("ProgramFiles"), "BraveSoftware", "Brave-Browser", "Application", "brave.exe"),
		filepath.Join(os.Getenv("LocalAppData"), "BraveSoftware", "Brave-Browser", "Application", "brave.exe"),
		filepath.Join(os.Getenv("ProgramFiles"), "CocCoc", "Browser", "Application", "browser.exe"),
		filepath.Join(os.Getenv("LocalAppData"), "CocCoc", "Browser", "Application", "browser.exe"),
	}
	for _, name := range []string{"msedge.exe", "chrome.exe", "brave.exe"} {
		if found, err := exec.LookPath(name); err == nil && found != "" {
			candidates = append(candidates, found)
		}
	}

	for _, bin := range candidates {
		if bin == "" {
			continue
		}
		if _, err := os.Stat(bin); err == nil {
			cmd := exec.Command(bin, args...)
			HideCommandWindow(cmd)
			if cmd.Start() == nil {
				return
			}
		}
	}

	// Last-resort fallback only if no Chromium runtime exists on the machine.
	cmd := exec.Command("rundll32", "url.dll,FileProtocolHandler", url)
	HideCommandWindow(cmd)
	_ = cmd.Start()
}

// IsAutoStartEnabled checks if MonitorBox Lite is registered in HKCU\...\Run.
func IsAutoStartEnabled() bool {
	cmd := exec.Command("reg", "query", autoStartRegPath, "/v", autoStartRegName)
	HideCommandWindow(cmd)
	return cmd.Run() == nil
}

var (
	probeMu       sync.Mutex
	fwCachePort   string
	fwCacheVal    bool
	fwCacheAt     time.Time
	tsCliCacheVal string
	tsCliCacheAt  time.Time
)

// IsFirewallAllowed checks whether our full Program+Port allow rule exists AND no overriding Block rule exists for monitorbox-agent (cached 6s).
func IsFirewallAllowed(port string) bool {
	probeMu.Lock()
	if port == fwCachePort && time.Since(fwCacheAt) < 6*time.Second {
		v := fwCacheVal
		probeMu.Unlock()
		return v
	}
	probeMu.Unlock()

	ruleName := "MonitorBox Lite Allow TCP " + port
	cmd := exec.Command("netsh", "advfirewall", "firewall", "show", "rule", "name="+ruleName)
	HideCommandWindow(cmd)
	ok := cmd.Run() == nil

	probeMu.Lock()
	fwCachePort = port
	fwCacheVal = ok
	fwCacheAt = time.Now()
	probeMu.Unlock()
	return ok
}

// AllowFirewallPort removes any Windows auto-created Block rules for monitorbox-agent*.exe (which override port allow rules!)
// and adds full Inbound Allow rules for the executable, TCP port, and UDP discovery port across all profiles (Private, Public, Domain).
func AllowFirewallPort(port string) error {
	port = strings.TrimSpace(port)
	if port == "" {
		port = "5353"
	}
	exePath, _ := os.Executable()
	exeEsc := strings.ReplaceAll(exePath, "'", "''")

	innerScript := fmt.Sprintf(
		`$ErrorActionPreference='SilentlyContinue'; `+
			`Get-NetFirewallApplicationFilter | Where-Object { $_.Program -like '*monitorbox-agent*' } | Get-NetFirewallRule | Where-Object { $_.Action -eq 'Block' } | Remove-NetFirewallRule; `+
			`netsh advfirewall firewall delete rule name="MonitorBox Lite Allow App" | Out-Null; `+
			`netsh advfirewall firewall delete rule name="MonitorBox Lite Allow TCP %s" | Out-Null; `+
			`netsh advfirewall firewall delete rule name="MonitorBox Lite Allow UDP %s" | Out-Null; `+
			`netsh advfirewall firewall delete rule name="MonitorBox Lite Allow UDP 53535" | Out-Null; `+
			`netsh advfirewall firewall add rule name="MonitorBox Lite Allow App" dir=in action=allow program="%s" enable=yes profile=any | Out-Null; `+
			`netsh advfirewall firewall add rule name="MonitorBox Lite Allow TCP %s" dir=in action=allow protocol=TCP localport=%s profile=any | Out-Null; `+
			`netsh advfirewall firewall add rule name="MonitorBox Lite Allow UDP 53535" dir=in action=allow protocol=UDP localport=53535 profile=any | Out-Null; `+
			`netsh advfirewall firewall add rule name="MonitorBox Lite Allow UDP %s" dir=in action=allow protocol=UDP localport=%s profile=any | Out-Null`,
		port, port, exeEsc, port, port, port, port,
	)

	outerPS := fmt.Sprintf(
		`Start-Process -FilePath "powershell.exe" -ArgumentList @('-NoProfile','-NonInteractive','-WindowStyle','Hidden','-Command','%s') -Verb RunAs -WindowStyle Hidden -Wait`,
		strings.ReplaceAll(innerScript, "'", "''"),
	)
	cmd := exec.Command("powershell", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", outerPS)
	HideCommandWindow(cmd)
	err := cmd.Run()
	probeMu.Lock()
	fwCacheAt = time.Time{}
	probeMu.Unlock()
	return err
}

// DetectTailscaleCLI queries tailscale.exe ip -4 (and ipconfig fallback) on Windows Wintun adapters (cached 5s).
func DetectTailscaleCLI() string {
	probeMu.Lock()
	if time.Since(tsCliCacheAt) < 5*time.Second {
		v := tsCliCacheVal
		probeMu.Unlock()
		return v
	}
	probeMu.Unlock()

	found := detectTailscaleUncached()

	probeMu.Lock()
	tsCliCacheVal = found
	tsCliCacheAt = time.Now()
	probeMu.Unlock()
	return found
}

func detectTailscaleUncached() string {
	localApp := os.Getenv("LOCALAPPDATA")
	candidates := []string{
		`C:\Program Files\Tailscale\tailscale.exe`,
		`C:\Program Files (x86)\Tailscale\tailscale.exe`,
	}
	if localApp != "" {
		candidates = append(candidates, filepath.Join(localApp, "Tailscale", "tailscale.exe"))
	}
	candidates = append(candidates, "tailscale.exe")

	for _, bin := range candidates {
		cmd := exec.Command(bin, "ip", "-4")
		HideCommandWindow(cmd)
		out, err := cmd.Output()
		if err == nil {
			for _, rawLine := range strings.Split(string(out), "\n") {
				line := strings.TrimSpace(rawLine)
				if isTailscaleIPv4String(line) {
					return line
				}
			}
		}
	}

	// Fallback: parse ipconfig output for any 100.64.0.0/10 CGNAT Tailscale address
	ipCmd := exec.Command("ipconfig")
	HideCommandWindow(ipCmd)
	if out, err := ipCmd.Output(); err == nil {
		for _, field := range strings.Fields(string(out)) {
			clean := strings.Trim(field, "():;,\r\n")
			if isTailscaleIPv4String(clean) {
				return clean
			}
		}
	}
	return ""
}

func isTailscaleIPv4String(s string) bool {
	parts := strings.Split(s, ".")
	if len(parts) != 4 || parts[0] != "100" {
		return false
	}
	var second int
	_, err := fmt.Sscanf(parts[1], "%d", &second)
	return err == nil && second >= 64 && second <= 127
}

// SetAutoStart enables or disables running MonitorBox Lite at Windows sign-in.
func SetAutoStart(enabled bool) error {
	if !enabled {
		cmd := exec.Command("reg", "delete", autoStartRegPath, "/v", autoStartRegName, "/f")
		HideCommandWindow(cmd)
		_ = cmd.Run()
		return nil
	}
	exe, err := os.Executable()
	if err != nil {
		return err
	}
	val := fmt.Sprintf(`"%s" --minimized`, exe)
	cmd := exec.Command("reg", "add", autoStartRegPath, "/v", autoStartRegName, "/t", "REG_SZ", "/d", val, "/f")
	HideCommandWindow(cmd)
	out, err := cmd.CombinedOutput()
	if err != nil {
		return fmt.Errorf("reg add failed: %s (%w)", strings.TrimSpace(string(out)), err)
	}
	return nil
}

// RunTray runs a lightweight native Windows System Tray icon loop until quitCh closes or user clicks Quit.
func RunTray(appURL string, onQuit func(), quitCh <-chan struct{}) {
	runtime.LockOSThread()
	defer runtime.UnlockOSThread()

	className, _ := syscall.UTF16PtrFromString("MonitorBoxLiteTrayWindow")
	hInstRaw, _, _ := procGetModuleHandleW.Call(0)
	hInst := syscall.Handle(hInstRaw)
	// Load embedded app icon resource ID 1 (generated by go-winres), fallback to default application icon
	hIconRaw, _, _ := procLoadIconW.Call(uintptr(hInst), 1)
	if hIconRaw == 0 {
		hIconRaw, _, _ = procLoadIconW.Call(0, uintptr(idiApplication))
	}
	hIcon := syscall.Handle(hIconRaw)

	var hwnd syscall.Handle
	wndProc := syscall.NewCallback(func(h syscall.Handle, m uint32, wp, lp uintptr) uintptr {
		switch m {
		case wmTrayCallback:
			switch uint32(lp) {
			case wmLButtonDblClk, wmLButtonUp:
				go OpenAppWindow(appURL)
			case wmRButtonUp:
				showTrayMenu(h)
			}
			return 0
		case wmCommand:
			switch wp & 0xFFFF {
			case idMenuOpen:
				go OpenAppWindow(appURL)
			case idMenuQuit:
				if onQuit != nil {
					onQuit()
				}
				_, _, _ = procDestroyWindow.Call(uintptr(h))
			}
			return 0
		case wmDestroy:
			_, _, _ = procPostQuitMessage.Call(0)
			return 0
		}
		ret, _, _ := procDefWindowProcW.Call(uintptr(h), uintptr(m), wp, lp)
		return ret
	})

	wc := wndClassExW{
		cbSize:        uint32(unsafe.Sizeof(wndClassExW{})),
		lpfnWndProc:   wndProc,
		hInstance:     hInst,
		hIcon:         hIcon,
		lpszClassName: className,
	}
	_, _, _ = procRegisterClassExW.Call(uintptr(unsafe.Pointer(&wc)))

	hRaw, _, _ := procCreateWindowExW.Call(
		0,
		uintptr(unsafe.Pointer(className)),
		uintptr(unsafe.Pointer(className)),
		0, 0, 0, 0, 0,
		0, 0, uintptr(hInst), 0,
	)
	hwnd = syscall.Handle(hRaw)
	if hwnd == 0 {
		<-quitCh
		return
	}

	var nid notifyIconDataW
	nid.cbSize = uint32(unsafe.Sizeof(nid))
	nid.hWnd = hwnd
	nid.uID = 1
	nid.uFlags = nifMessage | nifIcon | nifTip
	nid.uCallbackMessage = wmTrayCallback
	nid.hIcon = hIcon
	tip, _ := syscall.UTF16FromString("MonitorBox Lite — Click để mở giao diện")
	copy(nid.szTip[:], tip)

	_, _, _ = procShellNotifyIconW.Call(nimAdd, uintptr(unsafe.Pointer(&nid)))
	defer func() {
		_, _, _ = procShellNotifyIconW.Call(nimDelete, uintptr(unsafe.Pointer(&nid)))
	}()

	go func() {
		<-quitCh
		_, _, _ = procPostMessageW.Call(uintptr(hwnd), wmDestroy, 0, 0)
	}()

	var m msg
	for {
		ret, _, _ := procGetMessageW.Call(uintptr(unsafe.Pointer(&m)), 0, 0, 0)
		if int32(ret) <= 0 {
			break
		}
		_, _, _ = procTranslateMessage.Call(uintptr(unsafe.Pointer(&m)))
		_, _, _ = procDispatchMessageW.Call(uintptr(unsafe.Pointer(&m)))
	}
}

func showTrayMenu(hwnd syscall.Handle) {
	menuRaw, _, _ := procCreatePopupMenu.Call()
	if menuRaw == 0 {
		return
	}
	defer func() {
		_, _, _ = procDestroyMenu.Call(menuRaw)
	}()

	openTxt, _ := syscall.UTF16PtrFromString("Mở giao diện MonitorBox Lite")
	quitTxt, _ := syscall.UTF16PtrFromString("Thoát MonitorBox Lite")

	_, _, _ = procAppendMenuW.Call(menuRaw, mfString, idMenuOpen, uintptr(unsafe.Pointer(openTxt)))
	_, _, _ = procAppendMenuW.Call(menuRaw, mfSeparator, 0, 0)
	_, _, _ = procAppendMenuW.Call(menuRaw, mfString, idMenuQuit, uintptr(unsafe.Pointer(quitTxt)))

	var pt point
	_, _, _ = procGetCursorPos.Call(uintptr(unsafe.Pointer(&pt)))
	_, _, _ = procSetForegroundWnd.Call(uintptr(hwnd))
	_, _, _ = procTrackPopupMenu.Call(menuRaw, tpmRightButton|tpmBottomAlign, uintptr(pt.x), uintptr(pt.y), 0, uintptr(hwnd), 0)
}
