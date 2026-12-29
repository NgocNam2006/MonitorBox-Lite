//go:build windows

package media

import (
	"context"
	"encoding/json"
	"fmt"
	"os/exec"
	"strings"
	"sync"
	"syscall"
	"time"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/desktop"
)

const (
	vkVolumeMute     = 0xAD
	vkVolumeDown     = 0xAE
	vkVolumeUp       = 0xAF
	vkMediaNextTrack = 0xB0
	vkMediaPrevTrack = 0xB1
	vkMediaPlayPause = 0xB3
	keyeventfKeyUp   = 0x0002
)

var (
	user32         = syscall.NewLazyDLL("user32.dll")
	procKeybdEvent = user32.NewProc("keybd_event")
)

type windowsController struct {
	mu      sync.Mutex
	cached  State
	lastAt  time.Time
	running bool
}

func NewController() Controller {
	return &windowsController{
		cached: State{Volume: -1},
	}
}

// Snapshot reads current Windows media session via WinRT SMTC (throttled to avoid CPU overhead).
func (w *windowsController) Snapshot(ctx context.Context) State {
	w.mu.Lock()
	if time.Since(w.lastAt) < 2*time.Second || w.running {
		st := w.cached
		w.mu.Unlock()
		return st
	}
	w.running = true
	w.mu.Unlock()

	defer func() {
		w.mu.Lock()
		w.running = false
		w.mu.Unlock()
	}()

	st := queryWindowsSMTC(ctx)
	w.mu.Lock()
	w.cached = st
	w.lastAt = time.Now()
	w.mu.Unlock()
	return st
}

func (w *windowsController) Execute(_ context.Context, cmd Command) error {
	switch strings.ToLower(strings.TrimSpace(cmd.Action)) {
	case "play_pause":
		tapKey(vkMediaPlayPause)
	case "next":
		tapKey(vkMediaNextTrack)
	case "prev", "previous":
		tapKey(vkMediaPrevTrack)
	case "mute":
		tapKey(vkVolumeMute)
	case "vol_up":
		tapKey(vkVolumeUp)
	case "vol_down":
		tapKey(vkVolumeDown)
	case "seek_back":
		seekWindowsSMTC(-10)
	case "seek_fwd":
		seekWindowsSMTC(10)
	case "seek_back_30":
		seekWindowsSMTC(-30)
	case "seek_fwd_30":
		seekWindowsSMTC(30)
	default:
		return fmt.Errorf("unsupported media action: %s", cmd.Action)
	}
	w.mu.Lock()
	w.lastAt = time.Time{} // refresh on next tick
	w.mu.Unlock()
	return nil
}

func seekWindowsSMTC(deltaSec int) {
	ps := fmt.Sprintf(`
$ErrorActionPreference = 'SilentlyContinue'
[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]
$mgr = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync().GetAwaiter().GetResult()
$s = $mgr.GetCurrentSession()
if ($null -eq $s) { exit 0 }
$tl = $s.GetTimelineProperties()
if ($null -eq $tl) { exit 0 }
$cur = $tl.Position.Ticks
$delta = [TimeSpan]::FromSeconds(%d).Ticks
$next = [Math]::Max($tl.StartTime.Ticks, [Math]::Min($tl.EndTime.Ticks, $cur + $delta))
$null = $s.TryChangePlaybackPositionAsync([long]$next).GetAwaiter().GetResult()
`, deltaSec)
	cmd := exec.Command("powershell", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", ps)
	desktop.HideCommandWindow(cmd)
	_ = cmd.Run()
}

func tapKey(vk byte) {
	_, _, _ = procKeybdEvent.Call(uintptr(vk), 0, 0, 0)
	time.Sleep(15 * time.Millisecond)
	_, _, _ = procKeybdEvent.Call(uintptr(vk), 0, keyeventfKeyUp, 0)
}

func queryWindowsSMTC(ctx context.Context) State {
	tctx, cancel := context.WithTimeout(ctx, 2500*time.Millisecond)
	defer cancel()

	// Lightweight PowerShell WinRT SMTC query with explicit UTF-8 output encoding for Vietnamese/CJK track names.
	ps := `
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = 'SilentlyContinue'
[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]
$mgr = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync().GetAwaiter().GetResult()
$s = $mgr.GetCurrentSession()
if ($null -eq $s) { Write-Output '{"volume":-1}'; exit 0 }
$p = $s.TryGetMediaPropertiesAsync().GetAwaiter().GetResult()
$pb = $s.GetPlaybackInfo()
$tl = $s.GetTimelineProperties()
$posSec = if ($tl) { [int64][Math]::Max(0, [Math]::Floor($tl.Position.TotalSeconds)) } else { 0 }
$durSec = if ($tl) { [int64][Math]::Max(0, [Math]::Floor($tl.EndTime.TotalSeconds)) } else { 0 }
$appRaw = [string]$s.SourceAppUserModelId
$appShort = ($appRaw -split '[!\\.]') | Where-Object { $_ -and $_ -notmatch '^(exe|App|com|org|net|Microsoft)$' } | Select-Object -First 1
if (-not $appShort) { $appShort = $appRaw }
$obj = [PSCustomObject]@{
  title = if ($p) { [string]$p.Title } else { "" }
  artist = if ($p) { [string]$p.Artist } else { "" }
  appName = [string]$appShort
  isPlaying = ($pb -and $pb.PlaybackStatus -eq 4)
  volume = -1
  muted = $false
  positionSec = $posSec
  durationSec = $durSec
}
$obj | ConvertTo-Json -Compress
`
	cmd := exec.CommandContext(tctx, "powershell", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", ps)
	desktop.HideCommandWindow(cmd)
	out, err := cmd.Output()
	if err != nil {
		return State{Volume: -1}
	}
	var st State
	st.Volume = -1
	if err := json.Unmarshal([]byte(strings.TrimSpace(string(out))), &st); err != nil {
		return State{Volume: -1}
	}
	return st
}
