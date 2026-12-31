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
	mu            sync.Mutex
	cached        State
	lastAt        time.Time
	running       bool
	lastArtKey    string
	cachedArtB64  string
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

	w.mu.Lock()
	prevArtKey := w.lastArtKey
	prevArtB64 := w.cachedArtB64
	w.mu.Unlock()

	st := queryWindowsSMTC(ctx, prevArtKey)
	artKey := strings.TrimSpace(st.Title + "|" + st.Artist)
	if artKey != "" {
		if st.ArtworkBase64 != "" {
			prevArtKey = artKey
			prevArtB64 = st.ArtworkBase64
		} else if artKey == prevArtKey && prevArtB64 != "" {
			st.ArtworkBase64 = prevArtB64
		}
	} else {
		prevArtKey = ""
		prevArtB64 = ""
	}

	w.mu.Lock()
	w.cached = st
	w.lastArtKey = prevArtKey
	w.cachedArtB64 = prevArtB64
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
	case "set_volume":
		setWindowsMasterVolume(cmd.Value)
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

func setWindowsMasterVolume(pct int) {
	if pct < 0 {
		pct = 0
	}
	if pct > 100 {
		pct = 100
	}
	level := float64(pct) / 100.0
	ps := fmt.Sprintf(`
$ErrorActionPreference = 'SilentlyContinue'
Add-Type -TypeDefinition @"
using System;
using System.Runtime.InteropServices;
[Guid("5CDF2C82-841E-4546-9722-0CF74078229A"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IAudioEndpointVolume {
    int RegisterControlChangeNotify(IntPtr pNotify);
    int UnregisterControlChangeNotify(IntPtr pNotify);
    int GetChannelCount(out int pnChannelCount);
    int SetMasterVolumeLevel(float fLevelDB, Guid pguidEventContext);
    int SetMasterVolumeLevelScalar(float fLevel, Guid pguidEventContext);
    int GetMasterVolumeLevel(out float pfLevelDB);
    int GetMasterVolumeLevelScalar(out float pfLevel);
    int SetChannelVolumeLevel(uint nChannel, float fLevelDB, Guid pguidEventContext);
    int SetChannelVolumeLevelScalar(uint nChannel, float fLevel, Guid pguidEventContext);
    int GetChannelVolumeLevel(uint nChannel, out float pfLevelDB);
    int GetChannelVolumeLevelScalar(uint nChannel, out float pfLevel);
    int SetMute([MarshalAs(UnmanagedType.Bool)] bool bMute, Guid pguidEventContext);
    int GetMute(out bool pbMute);
}
[Guid("D666063F-1587-4E43-81F1-B948E807363F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IMMDevice {
    int Activate(ref Guid id, int clsCtx, IntPtr activationParams, [MarshalAs(UnmanagedType.IUnknown)] out object iface);
}
[Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IMMDeviceEnumerator {
    int EnumAudioEndpoints(int dataFlow, int stateMask, out IntPtr devices);
    int GetDefaultAudioEndpoint(int dataFlow, int role, out IMMDevice endpoint);
}
[ComImport, Guid("BCDE0395-E52F-467C-8E3D-C4579291692E")]
class MMDeviceEnumeratorCom {}
public class WinVol {
    public static void Set(float level) {
        var en = (IMMDeviceEnumerator)(new MMDeviceEnumeratorCom());
        IMMDevice dev;
        en.GetDefaultAudioEndpoint(0, 1, out dev);
        var iid = typeof(IAudioEndpointVolume).GUID;
        object o;
        dev.Activate(ref iid, 23, IntPtr.Zero, out o);
        var vol = (IAudioEndpointVolume)o;
        vol.SetMute(false, Guid.Empty);
        vol.SetMasterVolumeLevelScalar(level, Guid.Empty);
    }
}
"@
[WinVol]::Set([float]%.3f)
`, level)
	cmd := exec.Command("powershell", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", ps)
	desktop.HideCommandWindow(cmd)
	_ = cmd.Run()
}

const psWinRTAwaitHelper = `
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
  $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation` + "`" + `1'
})[0]
function AwaitOp($WinRtTask, $ResultType) {
  if ($null -eq $WinRtTask) { return $null }
  $netTask = $asTaskGeneric.MakeGenericMethod($ResultType).Invoke($null, @($WinRtTask))
  $null = $netTask.Wait(2500)
  if ($netTask.IsCompleted -and -not $netTask.IsFaulted) { return $netTask.Result }
  return $null
}
`

func seekWindowsSMTC(deltaSec int) {
	ps := psWinRTAwaitHelper + fmt.Sprintf(`
$ErrorActionPreference = 'SilentlyContinue'
[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]
$mgr = AwaitOp ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
if ($null -eq $mgr) { exit 0 }
$s = $null
foreach ($cand in $mgr.GetSessions()) {
  $pb = $cand.GetPlaybackInfo()
  if ($pb -and $pb.PlaybackStatus -eq 4) { $s = $cand; break }
}
if ($null -eq $s) { $s = $mgr.GetCurrentSession() }
if ($null -eq $s) { exit 0 }
$tl = $s.GetTimelineProperties()
if ($null -eq $tl) { exit 0 }
$cur = $tl.Position.Ticks
$delta = [TimeSpan]::FromSeconds(%d).Ticks
$next = [Math]::Max($tl.StartTime.Ticks, [Math]::Min($tl.EndTime.Ticks, $cur + $delta))
$null = AwaitOp ($s.TryChangePlaybackPositionAsync([long]$next)) ([bool])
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

func queryWindowsSMTC(ctx context.Context, skipArtForKey string) State {
	tctx, cancel := context.WithTimeout(ctx, 4000*time.Millisecond)
	defer cancel()

	safeSkip := strings.ReplaceAll(skipArtForKey, "'", "''")

	// Windows PowerShell 5.1 compatible WinRT SMTC query with AsTask awaiter + smart active session picker + thumbnail JPEG.
	ps := psWinRTAwaitHelper + fmt.Sprintf(`
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = 'SilentlyContinue'
[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]
[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties,Windows.Media.Control,ContentType=WindowsRuntime]
[void][Windows.Storage.Streams.IRandomAccessStreamWithContentType,Windows.Storage.Streams,ContentType=WindowsRuntime]
[void][Windows.Storage.Streams.DataReader,Windows.Storage.Streams,ContentType=WindowsRuntime]
$mgr = AwaitOp ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
if ($null -eq $mgr) { Write-Output '{"volume":-1}'; exit 0 }
$sessions = @($mgr.GetSessions())
$s = $null
foreach ($cand in $sessions) {
  $pb0 = $cand.GetPlaybackInfo()
  if ($pb0 -and $pb0.PlaybackStatus -eq 4) { $s = $cand; break }
}
if ($null -eq $s) { $s = $mgr.GetCurrentSession() }
if ($null -eq $s -and $sessions.Count -gt 0) { $s = $sessions[0] }
if ($null -eq $s) { Write-Output '{"volume":-1}'; exit 0 }
$p = AwaitOp ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
$pb = $s.GetPlaybackInfo()
$tl = $s.GetTimelineProperties()
$posSec = if ($tl) { [int64][Math]::Max(0, [Math]::Floor($tl.Position.TotalSeconds)) } else { 0 }
$durSec = if ($tl) { [int64][Math]::Max(0, [Math]::Floor($tl.EndTime.TotalSeconds)) } else { 0 }
$appRaw = [string]$s.SourceAppUserModelId
$appShort = ($appRaw -split '[!\\.]') | Where-Object { $_ -and $_ -notmatch '^(exe|App|com|org|net|Microsoft)$' } | Select-Object -First 1
if (-not $appShort) { $appShort = $appRaw }
$title = if ($p) { [string]$p.Title } else { "" }
$artist = if ($p) { [string]$p.Artist } else { "" }
$artKey = ($title + '|' + $artist).Trim()
$artB64 = ""
if ($p -and $p.Thumbnail -and $artKey -ne '' -and $artKey -ne '%s') {
  try {
    $stream = AwaitOp ($p.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
    if ($stream -and $stream.Size -gt 0 -and $stream.Size -lt 5242880) {
      $size = [uint32]$stream.Size
      $reader = New-Object Windows.Storage.Streams.DataReader($stream.GetInputStreamAt(0))
      $null = AwaitOp ($reader.LoadAsync($size)) ([uint32])
      $bytes = New-Object byte[] $size
      $reader.ReadBytes($bytes)
      $reader.Dispose()
      $stream.Dispose()
      Add-Type -AssemblyName System.Drawing
      $msIn = New-Object System.IO.MemoryStream(,$bytes)
      $img = [System.Drawing.Image]::FromStream($msIn)
      $maxDim = 180
      $scale = [Math]::Min(1.0, [Math]::Min($maxDim / [double]$img.Width, $maxDim / [double]$img.Height))
      $nw = [Math]::Max(1, [int][Math]::Round($img.Width * $scale))
      $nh = [Math]::Max(1, [int][Math]::Round($img.Height * $scale))
      $bmp = New-Object System.Drawing.Bitmap($nw, $nh)
      $g = [System.Drawing.Graphics]::FromImage($bmp)
      $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
      $g.DrawImage($img, 0, 0, $nw, $nh)
      $g.Dispose()
      $img.Dispose()
      $msIn.Dispose()
      $msOut = New-Object System.IO.MemoryStream
      $bmp.Save($msOut, [System.Drawing.Imaging.ImageFormat]::Jpeg)
      $bmp.Dispose()
      $artB64 = [Convert]::ToBase64String($msOut.ToArray())
      $msOut.Dispose()
    }
  } catch {}
}
$obj = [PSCustomObject]@{
  title = $title
  artist = $artist
  appName = [string]$appShort
  isPlaying = ($pb -and $pb.PlaybackStatus -eq 4)
  volume = -1
  muted = $false
  positionSec = $posSec
  durationSec = $durSec
  artworkBase64 = $artB64
}
$obj | ConvertTo-Json -Compress
`, safeSkip)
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
