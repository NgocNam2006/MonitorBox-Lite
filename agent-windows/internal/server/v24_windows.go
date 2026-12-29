//go:build windows

package server

import (
	"context"
	"encoding/json"
	"fmt"
	"os/exec"
	"strings"
	"syscall"
	"time"
	"unsafe"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/desktop"
)

var (
	cbUser32          = syscall.NewLazyDLL("user32.dll")
	cbKernel32        = syscall.NewLazyDLL("kernel32.dll")
	procOpenClip      = cbUser32.NewProc("OpenClipboard")
	procCloseClip     = cbUser32.NewProc("CloseClipboard")
	procEmptyClip     = cbUser32.NewProc("EmptyClipboard")
	procGetClipData   = cbUser32.NewProc("GetClipboardData")
	procSetClipData   = cbUser32.NewProc("SetClipboardData")
	procGlobalAlloc   = cbKernel32.NewProc("GlobalAlloc")
	procGlobalLock    = cbKernel32.NewProc("GlobalLock")
	procGlobalUnlock  = cbKernel32.NewProc("GlobalUnlock")
)

const (
	cfUnicodeText = 13
	gmemMoveable  = 0x0002
)

func readWindowsClipboard() string {
	r, _, _ := procOpenClip.Call(0)
	if r == 0 {
		return ""
	}
	defer procCloseClip.Call()
	h, _, _ := procGetClipData.Call(cfUnicodeText)
	if h == 0 {
		return ""
	}
	ptr, _, _ := procGlobalLock.Call(h)
	if ptr == 0 {
		return ""
	}
	defer procGlobalUnlock.Call(h)

	// Read up to 4096 UTF-16 code units safely
	buf := make([]uint16, 0, 256)
	for i := uintptr(0); i < 4096; i++ {
		ch := *(*uint16)(unsafe.Pointer(ptr + i*2))
		if ch == 0 {
			break
		}
		buf = append(buf, ch)
	}
	return syscall.UTF16ToString(buf)
}

func writeWindowsClipboard(text string) error {
	u16, err := syscall.UTF16FromString(text)
	if err != nil {
		return err
	}
	byteLen := uintptr(len(u16) * 2)
	hMem, _, _ := procGlobalAlloc.Call(gmemMoveable, byteLen)
	if hMem == 0 {
		return fmt.Errorf("GlobalAlloc failed")
	}
	ptr, _, _ := procGlobalLock.Call(hMem)
	if ptr == 0 {
		return fmt.Errorf("GlobalLock failed")
	}
	dst := unsafe.Slice((*uint16)(unsafe.Pointer(ptr)), len(u16))
	copy(dst, u16)
	procGlobalUnlock.Call(hMem)

	r, _, _ := procOpenClip.Call(0)
	if r == 0 {
		return fmt.Errorf("OpenClipboard failed")
	}
	defer procCloseClip.Call()
	procEmptyClip.Call()
	if s, _, _ := procSetClipData.Call(cfUnicodeText, hMem); s == 0 {
		return fmt.Errorf("SetClipboardData failed")
	}
	return nil
}

func listWindowsAppAudioSessions(ctx context.Context) []AppAudioSession {
	tctx, cancel := context.WithTimeout(ctx, 4000*time.Millisecond)
	defer cancel()

	ps := `
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = 'SilentlyContinue'
Add-Type -TypeDefinition @"
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Runtime.InteropServices;

[Guid("BCDE0395-E52F-467C-8E3D-C4579291692E"), ComImport]
class MMDevEnum {}

[Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IMMDevEnum {
    int EnumAudioEndpoints(int dataFlow, int stateMask, out IntPtr devices);
    int GetDefaultAudioEndpoint(int dataFlow, int role, out IMMDev endpoint);
}

[Guid("D666063F-1587-4E43-81F1-B948E807363F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IMMDev {
    int Activate(ref Guid iid, int dwClsCtx, IntPtr pActivationParams, [MarshalAs(UnmanagedType.IUnknown)] out object ppInterface);
}

[Guid("77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IAudioSessionMgr2 {
    int GetAudioSessionControl(IntPtr AudioSessionGuid, int StreamFlags, out IntPtr SessionControl);
    int GetSimpleAudioVolume(IntPtr AudioSessionGuid, int StreamFlags, out IntPtr AudioVolume);
    int GetSessionEnumerator(out IAudioSessionEnum SessionEnum);
}

[Guid("E2F5BB11-0570-40CA-ACDD-3AA01277DEE8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IAudioSessionEnum {
    int GetCount(out int SessionCount);
    int GetSession(int SessionCount, out IAudioSessionCtrl2 Session);
}

[Guid("bfb7ff88-7239-4fc9-8fa2-07c950be9c6d"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IAudioSessionCtrl2 {
    int GetState(out int pRetVal);
    int GetDisplayName([MarshalAs(UnmanagedType.LPWStr)] out string pRetVal);
    int SetDisplayName([MarshalAs(UnmanagedType.LPWStr)] string Value, ref Guid EventContext);
    int GetIconPath([MarshalAs(UnmanagedType.LPWStr)] out string pRetVal);
    int SetIconPath([MarshalAs(UnmanagedType.LPWStr)] string Value, ref Guid EventContext);
    int GetGroupingParam(out Guid pRetVal);
    int SetGroupingParam(ref Guid Override, ref Guid EventContext);
    int RegisterAudioSessionNotification(IntPtr NewNotifications);
    int UnregisterAudioSessionNotification(IntPtr NewNotifications);
    int GetSessionIdentifier([MarshalAs(UnmanagedType.LPWStr)] out string pRetVal);
    int GetSessionInstanceIdentifier([MarshalAs(UnmanagedType.LPWStr)] out string pRetVal);
    int GetProcessId(out int pRetVal);
}

[Guid("87CE5498-68D6-44E5-9215-6DA47EF883D8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface ISimpleAudioVol {
    int SetMasterVolume(float fLevel, ref Guid EventContext);
    int GetMasterVolume(out float pfLevel);
    int SetMute(bool bMute, ref Guid EventContext);
    int GetMute(out bool pbMute);
}

public class AppAudioInfo {
    public int pid;
    public string name;
    public int volume;
    public bool muted;
}

public class AppMixer {
    public static List<AppAudioInfo> List() {
        var res = new List<AppAudioInfo>();
        var seen = new HashSet<int>();
        var en = (IMMDevEnum)(new MMDevEnum());
        IMMDev dev;
        en.GetDefaultAudioEndpoint(0, 1, out dev);
        var iid = typeof(IAudioSessionMgr2).GUID;
        object o;
        dev.Activate(ref iid, 23, IntPtr.Zero, out o);
        var mgr = (IAudioSessionMgr2)o;
        IAudioSessionEnum sEnum;
        mgr.GetSessionEnumerator(out sEnum);
        int count;
        sEnum.GetCount(out count);
        for (int i = 0; i < count; i++) {
            IAudioSessionCtrl2 ctrl;
            sEnum.GetSession(i, out ctrl);
            int pid;
            ctrl.GetProcessId(out pid);
            if (pid <= 0 || seen.Contains(pid)) continue;
            seen.Add(pid);
            string pname = "";
            try { pname = Process.GetProcessById(pid).ProcessName; } catch { continue; }
            if (string.IsNullOrEmpty(pname)) continue;
            var vol = ctrl as ISimpleAudioVol;
            if (vol == null) continue;
            float lvl;
            bool muted;
            vol.GetMasterVolume(out lvl);
            vol.GetMute(out muted);
            res.Add(new AppAudioInfo { pid = pid, name = pname, volume = (int)Math.Round(lvl * 100), muted = muted });
        }
        return res;
    }
}
"@
[AppMixer]::List() | ConvertTo-Json -Compress
`
	cmd := exec.CommandContext(tctx, "powershell", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", ps)
	desktop.HideCommandWindow(cmd)
	out, err := cmd.Output()
	if err != nil {
		return nil
	}
	raw := strings.TrimSpace(string(out))
	if raw == "" || raw == "null" {
		return nil
	}
	var list []AppAudioSession
	if strings.HasPrefix(raw, "[") {
		_ = json.Unmarshal([]byte(raw), &list)
	} else {
		var single AppAudioSession
		if json.Unmarshal([]byte(raw), &single) == nil && single.PID > 0 {
			list = append(list, single)
		}
	}
	if len(list) > 8 {
		list = list[:8]
	}
	return list
}

func setWindowsAppAudioVolume(pid int, volume int, muted *bool) error {
	if pid <= 0 {
		return fmt.Errorf("invalid pid")
	}
	if volume < 0 {
		volume = 0
	}
	if volume > 100 {
		volume = 100
	}
	muteClause := ""
	if muted != nil {
		if *muted {
			muteClause = "vol.SetMute(true, ref g);"
		} else {
			muteClause = "vol.SetMute(false, ref g);"
		}
	}
	ps := fmt.Sprintf(`
$ErrorActionPreference = 'SilentlyContinue'
Add-Type -TypeDefinition @"
using System;
using System.Runtime.InteropServices;
[Guid("BCDE0395-E52F-467C-8E3D-C4579291692E"), ComImport] class MMDevEnum2 {}
[Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IMMDevEnum2 { int EnumAudioEndpoints(int d, int s, out IntPtr p); int GetDefaultAudioEndpoint(int d, int r, out IMMDev2 e); }
[Guid("D666063F-1587-4E43-81F1-B948E807363F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IMMDev2 { int Activate(ref Guid iid, int c, IntPtr a, [MarshalAs(UnmanagedType.IUnknown)] out object o); }
[Guid("77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IAudioSessionMgr2B { int A(IntPtr g, int s, out IntPtr c); int B(IntPtr g, int s, out IntPtr v); int GetSessionEnumerator(out IAudioSessionEnum2 e); }
[Guid("E2F5BB11-0570-40CA-ACDD-3AA01277DEE8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IAudioSessionEnum2 { int GetCount(out int c); int GetSession(int i, out IAudioSessionCtrl2B s); }
[Guid("bfb7ff88-7239-4fc9-8fa2-07c950be9c6d"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IAudioSessionCtrl2B {
    int a(out int r); int b([MarshalAs(UnmanagedType.LPWStr)] out string r); int c([MarshalAs(UnmanagedType.LPWStr)] string v, ref Guid g);
    int d([MarshalAs(UnmanagedType.LPWStr)] out string r); int e([MarshalAs(UnmanagedType.LPWStr)] string v, ref Guid g);
    int f(out Guid r); int g(ref Guid o, ref Guid e); int h(IntPtr n); int i(IntPtr n);
    int j([MarshalAs(UnmanagedType.LPWStr)] out string r); int k([MarshalAs(UnmanagedType.LPWStr)] out string r);
    int GetProcessId(out int pRetVal);
}
[Guid("87CE5498-68D6-44E5-9215-6DA47EF883D8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface ISimpleAudioVol2 {
    int SetMasterVolume(float fLevel, ref Guid EventContext);
    int GetMasterVolume(out float pfLevel);
    int SetMute(bool bMute, ref Guid EventContext);
    int GetMute(out bool pbMute);
}
public class AppMixerSet {
    public static void Apply(int targetPid, float lvl) {
        var en = (IMMDevEnum2)(new MMDevEnum2());
        IMMDev2 dev;
        en.GetDefaultAudioEndpoint(0, 1, out dev);
        var iid = typeof(IAudioSessionMgr2B).GUID;
        object o;
        dev.Activate(ref iid, 23, IntPtr.Zero, out o);
        var mgr = (IAudioSessionMgr2B)o;
        IAudioSessionEnum2 sEnum;
        mgr.GetSessionEnumerator(out sEnum);
        int count;
        sEnum.GetCount(out count);
        var g = Guid.Empty;
        for (int i = 0; i < count; i++) {
            IAudioSessionCtrl2B ctrl;
            sEnum.GetSession(i, out ctrl);
            int pid;
            ctrl.GetProcessId(out pid);
            if (pid != targetPid) continue;
            var vol = ctrl as ISimpleAudioVol2;
            if (vol == null) continue;
            vol.SetMasterVolume(lvl, ref g);
            %s
        }
    }
}
"@
[AppMixerSet]::Apply(%d, [float]%.3f)
`, muteClause, pid, float64(volume)/100.0)
	cmd := exec.Command("powershell", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", ps)
	desktop.HideCommandWindow(cmd)
	return cmd.Run()
}
