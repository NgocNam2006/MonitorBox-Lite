//go:build windows

package deck

import (
	"fmt"
	"os/exec"
	"strings"
	"syscall"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/desktop"
)

var (
	user32Deck       = syscall.NewLazyDLL("user32.dll")
	procLockStation  = user32Deck.NewProc("LockWorkStation")
	procSendMessageW = user32Deck.NewProc("SendMessageW")
	powrprof         = syscall.NewLazyDLL("powrprof.dll")
	procSetSuspend   = powrprof.NewProc("SetSuspendState")
)

func launchApp(target, args, workDir string) error {
	target = strings.TrimSpace(target)
	if target == "" {
		return fmt.Errorf("empty app target")
	}
	cmdArgs := []string{"/C", "start", "", target}
	if strings.TrimSpace(args) != "" {
		cmdArgs = append(cmdArgs, strings.Fields(args)...)
	}
	cmd := exec.Command("cmd", cmdArgs...)
	if strings.TrimSpace(workDir) != "" {
		cmd.Dir = strings.TrimSpace(workDir)
	}
	desktop.HideCommandWindow(cmd)
	return cmd.Start()
}

func openURL(url string) error {
	url = strings.TrimSpace(url)
	if !strings.HasPrefix(url, "http://") && !strings.HasPrefix(url, "https://") {
		return fmt.Errorf("url must start with http:// or https://")
	}
	cmd := exec.Command("rundll32", "url.dll,FileProtocolHandler", url)
	desktop.HideCommandWindow(cmd)
	return cmd.Start()
}

func lockWorkstation() error {
	r, _, err := procLockStation.Call()
	if r == 0 {
		return err
	}
	return nil
}

func turnScreenOff() error {
	// HWND_BROADCAST (0xFFFF), WM_SYSCOMMAND (0x0112), SC_MONITORPOWER (0xF170), 2 (Power off)
	_, _, _ = procSendMessageW.Call(0xFFFF, 0x0112, 0xF170, 2)
	return nil
}

func sleepWorkstation() error {
	// SetSuspendState(bHibernate=0, bForce=0, bWakeupEventsDisabled=0)
	_, _, _ = procSetSuspend.Call(0, 0, 0)
	return nil
}
