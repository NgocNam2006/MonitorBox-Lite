//go:build windows

package extdisplay

import (
	"bytes"
	"fmt"
	"image"
	"image/jpeg"
	"os/exec"
	"strings"
	"sync"
	"syscall"
	"unsafe"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/desktop"
)

var (
	edUser32               = syscall.NewLazyDLL("user32.dll")
	edGdi32                = syscall.NewLazyDLL("gdi32.dll")
	procEnumDisplayMons    = edUser32.NewProc("EnumDisplayMonitors")
	procGetMonitorInfoW    = edUser32.NewProc("GetMonitorInfoW")
	procGetDC              = edUser32.NewProc("GetDC")
	procReleaseDC          = edUser32.NewProc("ReleaseDC")
	procSetCursorPos       = edUser32.NewProc("SetCursorPos")
	procMouseEvent         = edUser32.NewProc("mouse_event")
	procCreateCompatibleDC = edGdi32.NewProc("CreateCompatibleDC")
	procCreateCompatBmp    = edGdi32.NewProc("CreateCompatibleBitmap")
	procSelectObject       = edGdi32.NewProc("SelectObject")
	procBitBlt             = edGdi32.NewProc("BitBlt")
	procGetDIBits          = edGdi32.NewProc("GetDIBits")
	procDeleteObject       = edGdi32.NewProc("DeleteObject")
	procDeleteDC           = edGdi32.NewProc("DeleteDC")
)

const (
	srccopy            = 0x00CC0020
	captureblt         = 0x40000000
	biRGB              = 0
	dibRGBColors       = 0
	monitorinfoPrimary = 1

	mouseeventfLeftDown  = 0x0002
	mouseeventfLeftUp    = 0x0004
	mouseeventfRightDown = 0x0008
	mouseeventfRightUp   = 0x0010
	mouseeventfWheel     = 0x0800
)

type rect struct {
	Left, Top, Right, Bottom int32
}

type monitorInfoExW struct {
	CbSize    uint32
	RcMonitor rect
	RcWork    rect
	DwFlags   uint32
	SzDevice  [32]uint16
}

type bitmapInfoHeader struct {
	BiSize          uint32
	BiWidth         int32
	BiHeight        int32
	BiPlanes        uint16
	BiBitCount      uint16
	BiCompression   uint32
	BiSizeImage     uint32
	BiXPelsPerMeter int32
	BiYPelsPerMeter int32
	BiClrUsed       uint32
	BiClrImportant  uint32
}

type bitmapInfo struct {
	BmiHeader bitmapInfoHeader
	BmiColors [3]uint32
}

var (
	enumMu   sync.Mutex
	enumList []MonitorInfo
	enumCB   = syscall.NewCallback(func(hMon uintptr, _ uintptr, _ *rect, _ uintptr) uintptr {
		var mi monitorInfoExW
		mi.CbSize = uint32(unsafe.Sizeof(mi))
		r, _, _ := procGetMonitorInfoW.Call(hMon, uintptr(unsafe.Pointer(&mi)))
		if r != 0 {
			w := int(mi.RcMonitor.Right - mi.RcMonitor.Left)
			h := int(mi.RcMonitor.Bottom - mi.RcMonitor.Top)
			if w > 0 && h > 0 {
				dev := syscall.UTF16ToString(mi.SzDevice[:])
				idx := len(enumList)
				primary := (mi.DwFlags & monitorinfoPrimary) != 0
				label := fmt.Sprintf("Màn hình %d (%dx%d)", idx+1, w, h)
				if primary {
					label += " · Chính"
				} else {
					label += " · Màn phụ"
				}
				if dev != "" {
					label += " [" + strings.TrimPrefix(dev, `\\.\`) + "]"
				}
				enumList = append(enumList, MonitorInfo{
					Index:     idx,
					Name:      label,
					X:         int(mi.RcMonitor.Left),
					Y:         int(mi.RcMonitor.Top),
					Width:     w,
					Height:    h,
					IsPrimary: primary,
				})
			}
		}
		return 1
	})
)

func ListMonitors() []MonitorInfo {
	enumMu.Lock()
	defer enumMu.Unlock()
	enumList = nil
	_, _, _ = procEnumDisplayMons.Call(0, 0, enumCB, 0)
	out := make([]MonitorInfo, len(enumList))
	copy(out, enumList)
	return out
}

// PickMonitor chooses the requested monitor index, or automatically picks the first secondary monitor if index < 0.
func PickMonitor(index int) (MonitorInfo, bool) {
	mons := ListMonitors()
	if len(mons) == 0 {
		return MonitorInfo{}, false
	}
	if index >= 0 && index < len(mons) {
		return mons[index], true
	}
	for _, m := range mons {
		if !m.IsPrimary {
			return m, true
		}
	}
	return mons[0], true
}

// CaptureMonitorJPEG captures the specified monitor region via GDI BitBlt, scales to maxWidth, and encodes as JPEG.
func CaptureMonitorJPEG(mon MonitorInfo, maxWidth int, quality int) ([]byte, error) {
	if mon.Width <= 0 || mon.Height <= 0 {
		return nil, fmt.Errorf("invalid monitor bounds")
	}
	if maxWidth < 480 {
		maxWidth = 1280
	}
	if quality < 35 || quality > 95 {
		quality = 72
	}

	screenDC, _, _ := procGetDC.Call(0)
	if screenDC == 0 {
		return nil, fmt.Errorf("GetDC failed")
	}
	defer procReleaseDC.Call(0, screenDC)

	memDC, _, _ := procCreateCompatibleDC.Call(screenDC)
	if memDC == 0 {
		return nil, fmt.Errorf("CreateCompatibleDC failed")
	}
	defer procDeleteDC.Call(memDC)

	hBmp, _, _ := procCreateCompatBmp.Call(screenDC, uintptr(mon.Width), uintptr(mon.Height))
	if hBmp == 0 {
		return nil, fmt.Errorf("CreateCompatibleBitmap failed")
	}
	defer procDeleteObject.Call(hBmp)

	oldObj, _, _ := procSelectObject.Call(memDC, hBmp)
	defer procSelectObject.Call(memDC, oldObj)

	r, _, _ := procBitBlt.Call(
		memDC, 0, 0, uintptr(mon.Width), uintptr(mon.Height),
		screenDC, uintptr(mon.X), uintptr(mon.Y),
		srccopy|captureblt,
	)
	if r == 0 {
		return nil, fmt.Errorf("BitBlt failed")
	}

	var bi bitmapInfo
	bi.BmiHeader.BiSize = uint32(unsafe.Sizeof(bi.BmiHeader))
	bi.BmiHeader.BiWidth = int32(mon.Width)
	bi.BmiHeader.BiHeight = -int32(mon.Height) // top-down DIB
	bi.BmiHeader.BiPlanes = 1
	bi.BmiHeader.BiBitCount = 32
	bi.BmiHeader.BiCompression = biRGB

	raw := make([]byte, mon.Width*mon.Height*4)
	lines, _, _ := procGetDIBits.Call(
		memDC, hBmp, 0, uintptr(mon.Height),
		uintptr(unsafe.Pointer(&raw[0])),
		uintptr(unsafe.Pointer(&bi)),
		dibRGBColors,
	)
	if lines == 0 {
		return nil, fmt.Errorf("GetDIBits failed")
	}

	// Fast nearest-neighbor / box downscale directly from BGRA raw bytes into RGBA image
	dstW := mon.Width
	dstH := mon.Height
	if dstW > maxWidth {
		dstH = (mon.Height * maxWidth) / mon.Width
		dstW = maxWidth
		if dstH < 1 {
			dstH = 1
		}
	}

	img := image.NewRGBA(image.Rect(0, 0, dstW, dstH))
	srcStride := mon.Width * 4
	dstPix := img.Pix
	for y := 0; y < dstH; y++ {
		sy := (y * mon.Height) / dstH
		sRow := sy * srcStride
		dRow := y * img.Stride
		for x := 0; x < dstW; x++ {
			sx := (x * mon.Width) / dstW
			si := sRow + sx*4
			di := dRow + x*4
			dstPix[di+0] = raw[si+2] // R
			dstPix[di+1] = raw[si+1] // G
			dstPix[di+2] = raw[si+0] // B
			dstPix[di+3] = 255       // A
		}
	}

	var buf bytes.Buffer
	if err := jpeg.Encode(&buf, img, &jpeg.Options{Quality: quality}); err != nil {
		return nil, err
	}
	return buf.Bytes(), nil
}

// InjectInput maps normalized (0..1) touch coordinates from Android to the target Windows monitor.
func InjectInput(mon MonitorInfo, ev InputEvent) {
	if mon.Width <= 0 || mon.Height <= 0 {
		return
	}
	nx := ev.NX
	ny := ev.NY
	if nx < 0 {
		nx = 0
	} else if nx > 1 {
		nx = 1
	}
	if ny < 0 {
		ny = 0
	} else if ny > 1 {
		ny = 1
	}
	px := mon.X + int(nx*float64(mon.Width-1))
	py := mon.Y + int(ny*float64(mon.Height-1))
	_, _, _ = procSetCursorPos.Call(uintptr(px), uintptr(py))

	switch strings.ToLower(strings.TrimSpace(ev.Action)) {
	case "tap":
		_, _, _ = procMouseEvent.Call(mouseeventfLeftDown, 0, 0, 0, 0)
		_, _, _ = procMouseEvent.Call(mouseeventfLeftUp, 0, 0, 0, 0)
	case "double_tap":
		_, _, _ = procMouseEvent.Call(mouseeventfLeftDown, 0, 0, 0, 0)
		_, _, _ = procMouseEvent.Call(mouseeventfLeftUp, 0, 0, 0, 0)
		_, _, _ = procMouseEvent.Call(mouseeventfLeftDown, 0, 0, 0, 0)
		_, _, _ = procMouseEvent.Call(mouseeventfLeftUp, 0, 0, 0, 0)
	case "right_click":
		_, _, _ = procMouseEvent.Call(mouseeventfRightDown, 0, 0, 0, 0)
		_, _, _ = procMouseEvent.Call(mouseeventfRightUp, 0, 0, 0, 0)
	case "down":
		_, _, _ = procMouseEvent.Call(mouseeventfLeftDown, 0, 0, 0, 0)
	case "up":
		_, _, _ = procMouseEvent.Call(mouseeventfLeftUp, 0, 0, 0, 0)
	case "scroll":
		delta := ev.DeltaY
		if delta == 0 {
			delta = -120
		}
		_, _, _ = procMouseEvent.Call(mouseeventfWheel, 0, 0, uintptr(int32(delta)), 0)
	}
}

func CheckVirtualDisplayDriver() DriverStatus {
	ps := `
$ErrorActionPreference = 'SilentlyContinue'
$d = Get-PnpDevice -Class Display | Where-Object { $_.FriendlyName -match 'Virtual|IddSample|MttVDD|SudoMaker|Indirect' } | Select-Object -First 1
if ($d) { Write-Output $d.FriendlyName }
`
	cmd := exec.Command("powershell", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", ps)
	desktop.HideCommandWindow(cmd)
	out, err := cmd.Output()
	if err != nil {
		return DriverStatus{}
	}
	name := strings.TrimSpace(string(out))
	return DriverStatus{
		Installed: name != "",
		Name:      name,
	}
}

func OpenWindowsDisplaySettings() error {
	cmd := exec.Command("cmd", "/c", "start", "", "ms-settings:display")
	desktop.HideCommandWindow(cmd)
	return cmd.Start()
}
