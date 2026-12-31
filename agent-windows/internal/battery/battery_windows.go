//go:build windows

package battery

import (
	"context"
	"encoding/binary"
	"fmt"
	"os/exec"
	"strconv"
	"strings"
	"sync"
	"syscall"
	"time"
	"unicode/utf16"
	"unsafe"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/desktop"
)

const (
	digcfPresent         = 0x00000002
	digcfAllClasses      = 0x00000004
	digcfDeviceInterface = 0x00000010

	genericRead     = 0x80000000
	genericWrite    = 0x40000000
	fileShareRead   = 0x00000001
	fileShareWrite  = 0x00000002
	openExisting    = 3
	fileFlagOverlap = 0x40000000
	waitObject0     = 0x00000000
	invalidHandle   = ^uintptr(0)
)

var (
	kernel32Bat              = syscall.NewLazyDLL("kernel32.dll")
	procGetSystemPower       = kernel32Bat.NewProc("GetSystemPowerStatus")
	procCreateFileW          = kernel32Bat.NewProc("CreateFileW")
	procCloseHandle          = kernel32Bat.NewProc("CloseHandle")
	procReadFile             = kernel32Bat.NewProc("ReadFile")
	procWriteFile            = kernel32Bat.NewProc("WriteFile")
	procCreateEventW         = kernel32Bat.NewProc("CreateEventW")
	procWaitForSingleObject  = kernel32Bat.NewProc("WaitForSingleObject")
	procGetOverlappedResult  = kernel32Bat.NewProc("GetOverlappedResult")
	procCancelIoEx           = kernel32Bat.NewProc("CancelIoEx")

	setupapi                   = syscall.NewLazyDLL("setupapi.dll")
	procSetupDiGetClassDevs    = setupapi.NewProc("SetupDiGetClassDevsW")
	procSetupDiEnumDevInfo     = setupapi.NewProc("SetupDiEnumDeviceInfo")
	procSetupDiGetInstID       = setupapi.NewProc("SetupDiGetDeviceInstanceIdW")
	procSetupDiGetDevProp      = setupapi.NewProc("SetupDiGetDevicePropertyW")
	procSetupDiEnumIfaces      = setupapi.NewProc("SetupDiEnumDeviceInterfaces")
	procSetupDiGetIfaceDetail  = setupapi.NewProc("SetupDiGetDeviceInterfaceDetailW")
	procSetupDiDestroyList     = setupapi.NewProc("SetupDiDestroyDeviceInfoList")

	hidDll                 = syscall.NewLazyDLL("hid.dll")
	procHidDGetHidGuid     = hidDll.NewProc("HidD_GetHidGuid")
	procHidDGetAttributes  = hidDll.NewProc("HidD_GetAttributes")
	procHidDGetPreparsed   = hidDll.NewProc("HidD_GetPreparsedData")
	procHidDFreePreparsed  = hidDll.NewProc("HidD_FreePreparsedData")
	procHidPGetCaps        = hidDll.NewProc("HidP_GetCaps")
	procHidPGetValueCaps   = hidDll.NewProc("HidP_GetValueCaps")
	procHidPGetUsageValue  = hidDll.NewProc("HidP_GetUsageValue")
	procHidDGetProductStr  = hidDll.NewProc("HidD_GetProductString")
	procHidDGetFeature     = hidDll.NewProc("HidD_GetFeature")
	procHidDSetFeature     = hidDll.NewProc("HidD_SetFeature")

	// {104EA319-6EE2-4701-BD47-8DDBF425BBE5}, pid 2 — Windows Bluetooth & PnP Battery %
	pkeyBatteryLevel = devPropKey{
		fmtid: guid{0x104EA319, 0x6EE2, 0x4701, [8]byte{0xBD, 0x47, 0x8D, 0xDB, 0xF4, 0x25, 0xBB, 0xE5}},
		pid:   2,
	}
	// {A45C254E-DF1C-4EFD-8020-67D146A850E0}, pid 14 — DEVPKEY_Device_FriendlyName
	pkeyFriendlyName = devPropKey{
		fmtid: guid{0xA45C254E, 0xDF1C, 0x4EFD, [8]byte{0x80, 0x20, 0x67, 0xD1, 0x46, 0xA8, 0x50, 0xE0}},
		pid:   14,
	}
	// {A45C254E-DF1C-4EFD-8020-67D146A850E0}, pid 2 — DEVPKEY_Device_DeviceDesc
	pkeyDeviceDesc = devPropKey{
		fmtid: guid{0xA45C254E, 0xDF1C, 0x4EFD, [8]byte{0x80, 0x20, 0x67, 0xD1, 0x46, 0xA8, 0x50, 0xE0}},
		pid:   2,
	}
	// {83DA6326-97A6-4088-9453-A1923F573B29}, pid 15 — DEVPKEY_Device_IsConnected
	pkeyIsConnected = devPropKey{
		fmtid: guid{0x83DA6326, 0x97A6, 0x4088, [8]byte{0x94, 0x53, 0xA1, 0x92, 0x3F, 0x57, 0x3B, 0x29}},
		pid:   15,
	}
)

type guid struct {
	data1 uint32
	data2 uint16
	data3 uint16
	data4 [8]byte
}

type devPropKey struct {
	fmtid guid
	pid   uint32
}

type spDevInfoData struct {
	cbSize    uint32
	classGuid guid
	devInst   uint32
	reserved  uintptr
}

type spDeviceInterfaceData struct {
	cbSize             uint32
	interfaceClassGuid guid
	flags              uint32
	reserved           uintptr
}

type hiddAttributes struct {
	size          uint32
	vendorID      uint16
	productID     uint16
	versionNumber uint16
}

type hidpCaps struct {
	usage                     uint16
	usagePage                 uint16
	inputReportByteLength     uint16
	outputReportByteLength    uint16
	featureReportByteLength   uint16
	reserved                  [17]uint16
	numberLinkCollectionNodes uint16
	numberInputButtonCaps     uint16
	numberInputValueCaps      uint16
	numberInputDataIndices    uint16
	numberOutputButtonCaps    uint16
	numberOutputValueCaps     uint16
	numberOutputDataIndices   uint16
	numberFeatureButtonCaps   uint16
	numberFeatureValueCaps    uint16
	numberFeatureDataIndices  uint16
}

type overlapped struct {
	internal     uintptr
	internalHigh uintptr
	offset       uint32
	offsetHigh   uint32
	hEvent       uintptr
}

type systemPowerStatus struct {
	acLineStatus        byte
	batteryFlag         byte
	batteryLifePercent  byte
	systemStatusFlag    byte
	batteryLifeTime     uint32
	batteryFullLifeTime uint32
}

type Reader struct {
	mu          sync.Mutex
	lastPeripAt time.Time
	cachedPerip []DeviceBattery
	scanning    bool
}

func NewReader() *Reader {
	r := &Reader{
		cachedPerip: []DeviceBattery{},
		scanning:    true,
	}
	go r.refreshPeripherals()
	return r
}

// Read returns an instant Laptop battery reading + cached (12s TTL) Bluetooth & USB HID peripheral batteries.
func (r *Reader) Read() Snapshot {
	snap := Snapshot{
		LaptopLevel: -1,
		Devices:     make([]DeviceBattery, 0, 8),
	}

	// 1. Read Laptop internal battery via Win32 GetSystemPowerStatus (<0.01ms)
	var sps systemPowerStatus
	ret, _, _ := procGetSystemPower.Call(uintptr(unsafe.Pointer(&sps)))
	if ret != 0 && sps.batteryFlag != 128 && sps.batteryLifePercent <= 100 {
		snap.HasLaptop = true
		snap.LaptopLevel = int(sps.batteryLifePercent)
		snap.LaptopPlugged = sps.acLineStatus == 1
		snap.LaptopCharging = (sps.batteryFlag&8 != 0) || (sps.acLineStatus == 1 && sps.batteryLifePercent < 100)
		snap.Devices = append(snap.Devices, DeviceBattery{
			ID:       "laptop",
			Name:     "Pin Laptop",
			Level:    snap.LaptopLevel,
			Kind:     "laptop",
			Charging: snap.LaptopCharging || snap.LaptopPlugged,
		})
	}

	// 2. Refresh Bluetooth + USB HID (Logitech, Razer, SONiX, Standard HID Battery) peripherals asynchronously if stale
	r.mu.Lock()
	shouldScan := time.Since(r.lastPeripAt) >= 8*time.Second && !r.scanning
	if shouldScan {
		r.scanning = true
		go r.refreshPeripherals()
	}
	perips := append([]DeviceBattery(nil), r.cachedPerip...)
	r.mu.Unlock()

	snap.Devices = append(snap.Devices, perips...)
	return snap
}

func (r *Reader) refreshPeripherals() {
	defer func() {
		r.mu.Lock()
		r.scanning = false
		r.lastPeripAt = time.Now()
		r.mu.Unlock()
	}()

	combined := make([]DeviceBattery, 0, 8)
	seenNames := make(map[string]bool)

	addUnique := func(list []DeviceBattery) {
		for _, d := range list {
			k := strings.ToLower(strings.TrimSpace(d.Name))
			if k == "" || seenNames[k] {
				continue
			}
			seenNames[k] = true
			combined = append(combined, d)
		}
	}

	// Source A: Windows Bluetooth & PnP Battery SetupAPI (instant, <20ms)
	addUnique(readSetupAPIBatteries())
	// Source A2: XInput wireless controllers (Xbox / 2.4GHz XInput gamepads, <1ms)
	addUnique(readXInputBatteries())
	// Publish SetupAPI + XInput results immediately so UI never waits for slower HID/PowerShell scans
	if len(combined) > 0 {
		r.mu.Lock()
		r.cachedPerip = append([]DeviceBattery(nil), combined...)
		r.mu.Unlock()
	}

	// Source B: USB HID Logitech HID++ 2.0, Razer Wireless, SONiX 2.4GHz, Standard HID Battery
	addUnique(readUSBHidBatteries())
	// Source C: PowerShell Get-PnpDeviceProperty fallback (with strict timeout)
	addUnique(readPnpBatteryFallback())

	r.mu.Lock()
	r.cachedPerip = combined
	r.mu.Unlock()
}

type xinputBatteryInfo struct {
	BatteryType  byte
	BatteryLevel byte
}

var (
	xinputDll            = syscall.NewLazyDLL("xinput1_4.dll")
	procXInputGetBattery = xinputDll.NewProc("XInputGetBatteryInformation")
)

func readXInputBatteries() []DeviceBattery {
	if err := xinputDll.Load(); err != nil {
		return nil
	}
	var out []DeviceBattery
	for idx := uintptr(0); idx < 4; idx++ {
		var bi xinputBatteryInfo
		// BATTERY_DEVTYPE_GAMEPAD = 0
		ret, _, _ := procXInputGetBattery.Call(idx, 0, uintptr(unsafe.Pointer(&bi)))
		if ret != 0 {
			continue
		}
		// 0 = disconnected, 1 = wired (no battery needed), 2 = alkaline, 3 = nimh
		if bi.BatteryType != 2 && bi.BatteryType != 3 {
			continue
		}
		lvl := map[byte]int{0: 10, 1: 35, 2: 70, 3: 100}[bi.BatteryLevel]
		out = append(out, DeviceBattery{
			ID:    fmt.Sprintf("xinput-%d", idx),
			Name:  fmt.Sprintf("Tay cầm Xbox #%d", idx+1),
			Level: lvl,
			Kind:  "controller",
		})
	}
	return out
}

/* ==================== SOURCE A: WINDOWS SETUPAPI BLUETOOTH / PNP ==================== */

func readSetupAPIBatteries() []DeviceBattery {
	set, _, _ := procSetupDiGetClassDevs.Call(0, 0, 0, uintptr(digcfPresent|digcfAllClasses))
	if set == 0 || set == invalidHandle {
		return nil
	}
	defer func() {
		_, _, _ = procSetupDiDestroyList.Call(set)
	}()

	var nodes []RawNode
	idBuf := make([]uint16, 512)
	propBuf := make([]byte, 1024)

	for index := uint32(0); index < 4096; index++ {
		var data spDevInfoData
		data.cbSize = uint32(unsafe.Sizeof(data))
		ok, _, _ := procSetupDiEnumDevInfo.Call(set, uintptr(index), uintptr(unsafe.Pointer(&data)))
		if ok == 0 {
			break
		}

		var reqChars uint32
		okID, _, _ := procSetupDiGetInstID.Call(
			set,
			uintptr(unsafe.Pointer(&data)),
			uintptr(unsafe.Pointer(&idBuf[0])),
			uintptr(len(idBuf)),
			uintptr(unsafe.Pointer(&reqChars)),
		)
		if okID == 0 {
			continue
		}
		instID := utf16SliceToString(idBuf)
		upperID := strings.ToUpper(instID)
		if !strings.HasPrefix(upperID, "BTH") && !strings.HasPrefix(upperID, "HID\\") && !strings.HasPrefix(upperID, "USB\\") {
			continue
		}

		var connectedPtr *bool
		if b, _, okConn := getDevicePropertyBytes(set, &data, &pkeyIsConnected, propBuf); okConn && len(b) > 0 {
			c := b[0] != 0
			connectedPtr = &c
		}

		lvlBytes, propType, hasLvl := getDevicePropertyBytes(set, &data, &pkeyBatteryLevel, propBuf)
		name := getDevicePropertyString(set, &data, &pkeyFriendlyName, propBuf)
		if name == "" {
			name = getDevicePropertyString(set, &data, &pkeyDeviceDesc, propBuf)
		}
		if !hasLvl || len(lvlBytes) < 1 {
			if strings.HasPrefix(upperID, "BTH") {
				nodes = append(nodes, RawNode{InstanceID: instID, Name: name, Level: -1, Connected: connectedPtr})
			}
			continue
		}

		var level int
		if len(lvlBytes) >= 4 && (propType == 7 || propType == 6) {
			level = int(binary.LittleEndian.Uint32(lvlBytes[:4]))
		} else {
			level = int(lvlBytes[0])
		}
		if level < 0 || level > 100 {
			continue
		}

		nodes = append(nodes, RawNode{
			InstanceID: instID,
			Name:       name,
			Level:      level,
			Connected:  connectedPtr,
		})
	}

	return DeduplicateNodes(nodes)
}

func readPnpBatteryFallback() []DeviceBattery {
	ps := `
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = 'SilentlyContinue'
$devs = Get-PnpDevice -PresentOnly | Where-Object { $_.InstanceId -match '^(BTH|HID|USB)' }
foreach ($d in $devs) {
  $lvl = -1
  foreach ($key in @('{104EA319-6EE2-4701-BD47-8DDBF425BBE5} 2', '{49CD1F76-5626-4B17-A4E8-18B4AA1A2213} 10')) {
    $p = Get-PnpDeviceProperty -InstanceId $d.InstanceId -KeyName $key
    if ($p -and $p.Data -ne $null) {
      $v = [int]$p.Data
      if ($v -ge 0 -and $v -le 100) { $lvl = $v; break }
    }
  }
  if ($lvl -ge 0 -or $d.InstanceId -match '^BTH') {
    $name = if ($d.FriendlyName) { $d.FriendlyName } else { $d.Name }
    Write-Output ($name + '|' + $d.InstanceId + '|' + $lvl)
  }
}
`
	ctx, cancel := context.WithTimeout(context.Background(), 8*time.Second)
	defer cancel()
	cmd := exec.CommandContext(ctx, "powershell", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", ps)
	desktop.HideCommandWindow(cmd)
	out, err := cmd.Output()
	if err != nil {
		return nil
	}
	var nodes []RawNode
	for _, line := range strings.Split(string(out), "\n") {
		line = strings.TrimSpace(line)
		if line == "" {
			continue
		}
		parts := strings.SplitN(line, "|", 3)
		if len(parts) != 3 {
			continue
		}
		lvl, err := strconv.Atoi(strings.TrimSpace(parts[2]))
		if err != nil || lvl > 100 {
			continue
		}
		tVal := true
		nodes = append(nodes, RawNode{
			Name:       strings.TrimSpace(parts[0]),
			InstanceID: strings.TrimSpace(parts[1]),
			Level:      lvl,
			Connected:  &tVal,
		})
	}
	return DeduplicateNodes(nodes)
}

/* ==================== SOURCE B: USB HID DIRECT READERS (LOGITECH, RAZER, SONIX) ==================== */

type hidDeviceInfo struct {
	path      string
	vid       uint16
	pid       uint16
	usagePage uint16
	usage     uint16
	inLen     uint16
	outLen    uint16
	featLen   uint16
	product   string
}

func readUSBHidBatteries() []DeviceBattery {
	ifaces := enumerateHidInterfaces()
	if len(ifaces) == 0 {
		return nil
	}

	var out []DeviceBattery
	seen := make(map[string]bool)
	add := func(d DeviceBattery) {
		k := strings.ToLower(strings.TrimSpace(d.Name))
		if k == "" || seen[k] {
			return
		}
		seen[k] = true
		out = append(out, d)
	}

	// 1. Logitech HID++ 2.0 (VID 0x046D)
	for _, dev := range ifaces {
		if dev.vid != 0x046D {
			continue
		}
		isHidpp := (dev.usagePage == 0xFF00 && (dev.usage == 0x0001 || dev.usage == 0x0002)) ||
			(dev.usagePage == 0xFF43 && dev.usage == 0x0202)
		if !isHidpp || dev.inLen < 7 || dev.outLen < 7 {
			continue
		}
		for _, d := range queryLogitechDevice(dev) {
			add(d)
		}
	}

	// 2. Razer Wireless (VID 0x1532, 91-byte Feature Report)
	razerDone := make(map[uint16]bool)
	for _, dev := range ifaces {
		if dev.vid != 0x1532 || razerDone[dev.pid] || dev.featLen < 91 {
			continue
		}
		if d, ok := queryRazerFeature(dev); ok {
			razerDone[dev.pid] = true
			add(d)
		}
	}

	// 3. SONiX 2.4GHz Wireless Keyboards (AULA F75/F108, AJAZZ AK820, VID 0x05AC / 0x0C45)
	for _, dev := range ifaces {
		if (dev.vid != 0x05AC && dev.vid != 0x0C45) || dev.usagePage != 0xFF60 || dev.usage != 0x0061 {
			continue
		}
		if dev.inLen < 33 || dev.outLen < 33 {
			continue
		}
		if d, ok := querySonixKeyboard(dev); ok {
			add(d)
		}
	}

	// 4. Standard HID Battery / Generic Device BatteryStrength (strictly filter UsagePage 0x85 or 0x06 to prevent blocking)
	for _, dev := range ifaces {
		if dev.featLen < 2 || (dev.usagePage != 0x85 && dev.usagePage != 0x06) {
			continue
		}
		if d, ok := queryStandardHidBattery(dev); ok {
			add(d)
		}
	}

	return out
}

type hidpValueCaps struct {
	usagePage        uint16
	reportID         byte
	isAlias          byte
	bitField         uint16
	linkCollection   uint16
	linkUsage        uint16
	linkUsagePage    uint16
	isRange          byte
	isStringRange    byte
	isDesignatorRange byte
	isAbsolute       byte
	hasNull          byte
	reserved         byte
	bitSize          uint16
	reportCount      uint16
	reserved2        [5]uint16
	unitsExp         uint32
	units            uint32
	logicalMin       int32
	logicalMax       int32
	physicalMin      int32
	physicalMax      int32
	usageMin         uint16
	usageMax         uint16
	stringMin        uint16
	stringMax        uint16
	designatorMin    uint16
	designatorMax    uint16
	dataIndexMin     uint16
	dataIndexMax     uint16
}

func queryStandardHidBattery(dev hidDeviceInfo) (DeviceBattery, bool) {
	h := openHidHandle(dev.path, genericRead)
	if h == invalidHandle {
		return DeviceBattery{}, false
	}
	defer func() { _, _, _ = procCloseHandle.Call(h) }()

	var preparsed uintptr
	if okP, _, _ := procHidDGetPreparsed.Call(h, uintptr(unsafe.Pointer(&preparsed))); okP == 0 || preparsed == 0 {
		return DeviceBattery{}, false
	}
	defer func() { _, _, _ = procHidDFreePreparsed.Call(preparsed) }()

	var caps hidpCaps
	if status, _, _ := procHidPGetCaps.Call(preparsed, uintptr(unsafe.Pointer(&caps))); status != 0x00110000 {
		return DeviceBattery{}, false
	}
	if caps.numberFeatureValueCaps == 0 {
		return DeviceBattery{}, false
	}

	valCaps := make([]hidpValueCaps, caps.numberFeatureValueCaps)
	cnt := caps.numberFeatureValueCaps
	// HidP_Feature = 2
	st, _, _ := procHidPGetValueCaps.Call(2, uintptr(unsafe.Pointer(&valCaps[0])), uintptr(unsafe.Pointer(&cnt)), preparsed)
	if st != 0x00110000 {
		return DeviceBattery{}, false
	}

	for i := 0; i < int(cnt); i++ {
		vc := valCaps[i]
		// UsagePage 0x06 (Generic Device) Usage 0x20 (Battery Strength) OR UsagePage 0x85 (Battery System) Usage 0x65/0x66 (StateOfCharge)
		isGenBat := vc.usagePage == 0x06 && vc.usageMin <= 0x20 && vc.usageMax >= 0x20
		isSysBat := vc.usagePage == 0x85 && ((vc.usageMin <= 0x65 && vc.usageMax >= 0x65) || (vc.usageMin <= 0x66 && vc.usageMax >= 0x66))
		if !isGenBat && !isSysBat {
			continue
		}
		targetUsage := uint16(0x20)
		if isSysBat {
			if vc.usageMin <= 0x65 && vc.usageMax >= 0x65 {
				targetUsage = 0x65
			} else {
				targetUsage = 0x66
			}
		}

		buf := make([]byte, dev.featLen)
		buf[0] = vc.reportID
		okGet, _, _ := procHidDGetFeature.Call(h, uintptr(unsafe.Pointer(&buf[0])), uintptr(len(buf)))
		if okGet == 0 {
			continue
		}
		var rawVal uint32
		stVal, _, _ := procHidPGetUsageValue.Call(
			2, // HidP_Feature
			uintptr(vc.usagePage),
			uintptr(vc.linkCollection),
			uintptr(targetUsage),
			uintptr(unsafe.Pointer(&rawVal)),
			preparsed,
			uintptr(unsafe.Pointer(&buf[0])),
			uintptr(len(buf)),
		)
		if stVal != 0x00110000 {
			continue
		}
		lvl := int(rawVal)
		if vc.logicalMax > 100 && vc.logicalMax > vc.logicalMin {
			lvl = int(float64(int32(rawVal)-vc.logicalMin) * 100.0 / float64(vc.logicalMax-vc.logicalMin))
		}
		if lvl < 0 || lvl > 100 {
			continue
		}
		name := dev.product
		if name == "" {
			name = fmt.Sprintf("2.4GHz Device (%04X:%04X)", dev.vid, dev.pid)
		}
		kind := KindOf(name, "")
		if kind == "other" {
			kind = "mouse"
		}
		return DeviceBattery{
			ID:    fmt.Sprintf("hidbat-%04x-%04x", dev.vid, dev.pid),
			Name:  name,
			Level: lvl,
			Kind:  kind,
		}, true
	}
	return DeviceBattery{}, false
}

func enumerateHidInterfaces() []hidDeviceInfo {
	var hidGuid guid
	_, _, _ = procHidDGetHidGuid.Call(uintptr(unsafe.Pointer(&hidGuid)))

	set, _, _ := procSetupDiGetClassDevs.Call(
		uintptr(unsafe.Pointer(&hidGuid)),
		0, 0,
		uintptr(digcfPresent|digcfDeviceInterface),
	)
	if set == 0 || set == invalidHandle {
		return nil
	}
	defer func() {
		_, _, _ = procSetupDiDestroyList.Call(set)
	}()

	var list []hidDeviceInfo
	detailBuf := make([]byte, 1024)
	// On 64-bit Windows, SP_DEVICE_INTERFACE_DETAIL_DATA_W.cbSize is 8; on 32-bit it is 6.
	cbSize := uint32(8)
	if unsafe.Sizeof(uintptr(0)) == 4 {
		cbSize = 6
	}

	for i := uint32(0); i < 512; i++ {
		var ifData spDeviceInterfaceData
		ifData.cbSize = uint32(unsafe.Sizeof(ifData))
		ok, _, _ := procSetupDiEnumIfaces.Call(set, 0, uintptr(unsafe.Pointer(&hidGuid)), uintptr(i), uintptr(unsafe.Pointer(&ifData)))
		if ok == 0 {
			break
		}

		binary.LittleEndian.PutUint32(detailBuf[:4], cbSize)
		var reqSize uint32
		okDet, _, _ := procSetupDiGetIfaceDetail.Call(
			set,
			uintptr(unsafe.Pointer(&ifData)),
			uintptr(unsafe.Pointer(&detailBuf[0])),
			uintptr(len(detailBuf)),
			uintptr(unsafe.Pointer(&reqSize)),
			0,
		)
		if okDet == 0 || reqSize <= 4 {
			continue
		}

		u16Len := (int(reqSize) - 4) / 2
		if u16Len <= 0 || 4+u16Len*2 > len(detailBuf) {
			continue
		}
		u16 := unsafe.Slice((*uint16)(unsafe.Pointer(&detailBuf[4])), u16Len)
		path := utf16SliceToString(u16)
		if path == "" {
			continue
		}

		h := openHidHandle(path, 0)
		if h == invalidHandle {
			continue
		}
		var attr hiddAttributes
		attr.size = uint32(unsafe.Sizeof(attr))
		okAttr, _, _ := procHidDGetAttributes.Call(h, uintptr(unsafe.Pointer(&attr)))
		var caps hidpCaps
		okCaps := false
		if okAttr != 0 {
			var preparsed uintptr
			if okP, _, _ := procHidDGetPreparsed.Call(h, uintptr(unsafe.Pointer(&preparsed))); okP != 0 && preparsed != 0 {
				if status, _, _ := procHidPGetCaps.Call(preparsed, uintptr(unsafe.Pointer(&caps))); status == 0x00110000 {
					okCaps = true
				}
				_, _, _ = procHidDFreePreparsed.Call(preparsed)
			}
		}
		prod := ""
		if okCaps {
			var prodBuf [128]uint16
			if okStr, _, _ := procHidDGetProductStr.Call(h, uintptr(unsafe.Pointer(&prodBuf[0])), uintptr(len(prodBuf)*2)); okStr != 0 {
				prod = strings.TrimSpace(utf16SliceToString(prodBuf[:]))
			}
		}
		_, _, _ = procCloseHandle.Call(h)

		if okAttr != 0 && okCaps {
			list = append(list, hidDeviceInfo{
				path:      path,
				vid:       attr.vendorID,
				pid:       attr.productID,
				usagePage: caps.usagePage,
				usage:     caps.usage,
				inLen:     caps.inputReportByteLength,
				outLen:    caps.outputReportByteLength,
				featLen:   caps.featureReportByteLength,
				product:   prod,
			})
		}
	}
	return list
}

func openHidHandle(path string, access uint32) uintptr {
	p16, err := syscall.UTF16PtrFromString(path)
	if err != nil {
		return invalidHandle
	}
	flags := uint32(0)
	if access != 0 {
		flags = fileFlagOverlap
	}
	h, _, _ := procCreateFileW.Call(
		uintptr(unsafe.Pointer(p16)),
		uintptr(access),
		uintptr(fileShareRead|fileShareWrite),
		0,
		uintptr(openExisting),
		uintptr(flags),
		0,
	)
	return h
}

func writeAndReadHid(h uintptr, req []byte, inLen int, timeoutMs uint32, match func([]byte) bool) []byte {
	var ovW overlapped
	evW, _, _ := procCreateEventW.Call(0, 1, 0, 0)
	if evW == 0 {
		return nil
	}
	defer func() { _, _, _ = procCloseHandle.Call(evW) }()
	ovW.hEvent = evW

	var written uint32
	okW, _, _ := procWriteFile.Call(h, uintptr(unsafe.Pointer(&req[0])), uintptr(len(req)), uintptr(unsafe.Pointer(&written)), uintptr(unsafe.Pointer(&ovW)))
	if okW == 0 {
		wRes, _, _ := procWaitForSingleObject.Call(evW, uintptr(timeoutMs))
		if wRes != waitObject0 {
			_, _, _ = procCancelIoEx.Call(h, uintptr(unsafe.Pointer(&ovW)))
			return nil
		}
	}

	deadline := time.Now().Add(time.Duration(timeoutMs) * time.Millisecond)
	buf := make([]byte, inLen)
	for time.Now().Before(deadline) {
		remMs := uint32(time.Until(deadline).Milliseconds())
		if remMs < 20 {
			remMs = 20
		}
		var ovR overlapped
		evR, _, _ := procCreateEventW.Call(0, 1, 0, 0)
		if evR == 0 {
			return nil
		}
		ovR.hEvent = evR
		var readBytes uint32
		okR, _, _ := procReadFile.Call(h, uintptr(unsafe.Pointer(&buf[0])), uintptr(len(buf)), uintptr(unsafe.Pointer(&readBytes)), uintptr(unsafe.Pointer(&ovR)))
		if okR == 0 {
			wRes, _, _ := procWaitForSingleObject.Call(evR, uintptr(remMs))
			if wRes != waitObject0 {
				_, _, _ = procCancelIoEx.Call(h, uintptr(unsafe.Pointer(&ovR)))
				_, _, _ = procCloseHandle.Call(evR)
				return nil
			}
			_, _, _ = procGetOverlappedResult.Call(h, uintptr(unsafe.Pointer(&ovR)), uintptr(unsafe.Pointer(&readBytes)), 0)
		}
		_, _, _ = procCloseHandle.Call(evR)
		if readBytes > 0 && match(buf[:readBytes]) {
			cp := make([]byte, readBytes)
			copy(cp, buf[:readBytes])
			return cp
		}
	}
	return nil
}

/* ---------- Logitech HID++ 2.0 ---------- */

func queryLogitechDevice(dev hidDeviceInfo) []DeviceBattery {
	h := openHidHandle(dev.path, genericRead|genericWrite)
	if h == invalidHandle {
		return nil
	}
	defer func() { _, _, _ = procCloseHandle.Call(h) }()

	const swID = byte(0x07)
	reportLen := int(dev.outLen)
	if reportLen > 20 {
		reportLen = 20
	} else if reportLen < 20 {
		reportLen = 7
	}
	reportID := byte(0x10)
	if reportLen >= 20 {
		reportID = 0x11
	}

	hidppCall := func(devIdx, feat, fn byte, params ...byte) []byte {
		req := make([]byte, reportLen)
		req[0] = reportID
		req[1] = devIdx
		req[2] = feat
		req[3] = (fn << 4) | swID
		copy(req[4:], params)
		return writeAndReadHid(h, req, int(dev.inLen), 240, func(r []byte) bool {
			return len(r) >= 6 && (r[0] == 0x10 || r[0] == 0x11) && r[1] == devIdx && r[2] == feat && r[3] == ((fn<<4)|swID)
		})
	}

	indices := []byte{0xFF, 1, 2, 3, 4, 5, 6}
	var results []DeviceBattery
	for _, idx := range indices {
		// Query Unified Battery (0x1004) or Battery Status (0x1000) or Battery Voltage (0x1001)
		featIdx := byte(0)
		featType := uint16(0)
		for _, f := range []uint16{0x1004, 0x1000, 0x1001} {
			resp := hidppCall(idx, 0x00, 0x00, byte(f>>8), byte(f&0xFF))
			if len(resp) >= 5 && resp[4] != 0 {
				featIdx = resp[4]
				featType = f
				break
			}
			// If direct device (0xFF) failed completely, stop; if receiver slot 1 didn't answer, continue slots
			if resp == nil && idx == 0xFF {
				break
			}
		}
		if featIdx == 0 {
			continue
		}

		level := -1
		charging := false
		switch featType {
		case 0x1004:
			r := hidppCall(idx, featIdx, 0x01)
			if len(r) >= 7 && r[4] <= 100 {
				level = int(r[4])
				charging = r[6] >= 1 && r[6] <= 4
				if level == 0 {
					switch r[5] {
					case 8:
						level = 90
					case 4:
						level = 50
					case 2:
						level = 20
					case 1:
						level = 5
					}
				}
			}
		case 0x1000:
			r := hidppCall(idx, featIdx, 0x00)
			if len(r) >= 7 && r[4] <= 100 {
				level = int(r[4])
				charging = r[6] >= 1 && r[6] <= 4
			}
		case 0x1001:
			r := hidppCall(idx, featIdx, 0x00)
			if len(r) >= 7 {
				mv := int(r[4])<<8 | int(r[5])
				if mv >= 2500 && mv <= 5000 {
					level = mvToPercent(mv)
					charging = (r[6] & 0x80) != 0
				}
			}
		}
		if level < 0 || level > 100 {
			continue
		}

		// Read device friendly name via 0x0005 if available
		name := dev.product
		if nameFeat := hidppCall(idx, 0x00, 0x00, 0x00, 0x05); len(nameFeat) >= 5 && nameFeat[4] != 0 {
			if lenResp := hidppCall(idx, nameFeat[4], 0x00); len(lenResp) >= 5 && lenResp[4] > 0 {
				nameLen := int(lenResp[4])
				if nameLen > 48 {
					nameLen = 48
				}
				var nb []byte
				for off := 0; off < nameLen; off += 16 {
					chunk := hidppCall(idx, nameFeat[4], 0x01, byte(off))
					if len(chunk) > 4 {
						nb = append(nb, chunk[4:]...)
					}
				}
				if len(nb) >= nameLen {
					nb = nb[:nameLen]
				}
				if s := strings.TrimSpace(strings.TrimRight(string(nb), "\x00")); s != "" {
					name = s
				}
			}
		}
		if name == "" {
			name = fmt.Sprintf("Logitech (%04X)", dev.pid)
		}
		results = append(results, DeviceBattery{
			ID:       fmt.Sprintf("logi-%04x-%d", dev.pid, idx),
			Name:     name,
			Level:    level,
			Kind:     KindOf(name, ""),
			Charging: charging,
		})
		if idx == 0xFF {
			break
		}
	}
	return results
}

func mvToPercent(mv int) int {
	if mv >= 4180 {
		return 100
	}
	if mv <= 3500 {
		return 0
	}
	return (mv - 3500) * 100 / (4180 - 3500)
}

/* ---------- Razer Wireless (Feature Report) ---------- */

func queryRazerFeature(dev hidDeviceInfo) (DeviceBattery, bool) {
	h := openHidHandle(dev.path, genericRead|genericWrite)
	if h == invalidHandle {
		return DeviceBattery{}, false
	}
	defer func() { _, _, _ = procCloseHandle.Call(h) }()

	for _, tx := range []byte{0x1F, 0x3F, 0xFF} {
		req := make([]byte, 91)
		req[2] = tx
		req[6] = 0x02
		req[7] = 0x07 // RazerClassPower
		req[8] = 0x80 // RazerCmdBattery
		var crc byte
		for i := 3; i <= 88; i++ {
			crc ^= req[i]
		}
		req[89] = crc

		okSet, _, _ := procHidDSetFeature.Call(h, uintptr(unsafe.Pointer(&req[0])), uintptr(len(req)))
		if okSet == 0 {
			continue
		}
		time.Sleep(45 * time.Millisecond)

		resp := make([]byte, 91)
		okGet, _, _ := procHidDGetFeature.Call(h, uintptr(unsafe.Pointer(&resp[0])), uintptr(len(resp)))
		if okGet == 0 || resp[1] != 0x02 || resp[7] != 0x07 || resp[8] != 0x80 || resp[10] == 0 {
			continue
		}
		lvl := int((float64(resp[10])*100.0)/255.0 + 0.5)
		if lvl < 0 {
			lvl = 0
		} else if lvl > 100 {
			lvl = 100
		}
		name := dev.product
		if name == "" {
			name = fmt.Sprintf("Razer (%04X)", dev.pid)
		}
		kind := KindOf(name, "")
		if kind == "other" {
			kind = "mouse"
		}
		return DeviceBattery{
			ID:    fmt.Sprintf("razer-%04x", dev.pid),
			Name:  name,
			Level: lvl,
			Kind:  kind,
		}, true
	}
	return DeviceBattery{}, false
}

/* ---------- SONiX 2.4GHz Keyboards (AULA / AJAZZ) ---------- */

func querySonixKeyboard(dev hidDeviceInfo) (DeviceBattery, bool) {
	h := openHidHandle(dev.path, genericRead|genericWrite)
	if h == invalidHandle {
		return DeviceBattery{}, false
	}
	defer func() { _, _, _ = procCloseHandle.Call(h) }()

	req := make([]byte, 33)
	req[1] = 0x20
	req[2] = 0x01
	var sum uint32
	for i := 1; i < 32; i++ {
		sum += uint32(req[i])
	}
	req[32] = byte(sum & 0xFF)

	resp := writeAndReadHid(h, req, int(dev.inLen), 400, func(r []byte) bool {
		return len(r) >= 10 && r[1] == 0x20 && r[2] == 0x01
	})
	if len(resp) < 6 {
		return DeviceBattery{}, false
	}
	lvl := int(resp[4])
	if lvl <= 0 || lvl > 100 {
		return DeviceBattery{}, false
	}
	name := dev.product
	if name == "" {
		name = "Bàn phím 2.4GHz"
	}
	return DeviceBattery{
		ID:    fmt.Sprintf("sonix-%04x-%04x", dev.vid, dev.pid),
		Name:  name,
		Level: lvl,
		Kind:  "keyboard",
	}, true
}

/* ---------- Helpers ---------- */

func getDevicePropertyBytes(set uintptr, data *spDevInfoData, key *devPropKey, buf []byte) ([]byte, uint32, bool) {
	var propType uint32
	var reqSize uint32
	ok, _, _ := procSetupDiGetDevProp.Call(
		set,
		uintptr(unsafe.Pointer(data)),
		uintptr(unsafe.Pointer(key)),
		uintptr(unsafe.Pointer(&propType)),
		uintptr(unsafe.Pointer(&buf[0])),
		uintptr(len(buf)),
		uintptr(unsafe.Pointer(&reqSize)),
		0,
	)
	if ok == 0 || reqSize == 0 || int(reqSize) > len(buf) {
		return nil, 0, false
	}
	return buf[:reqSize], propType, true
}

func getDevicePropertyString(set uintptr, data *spDevInfoData, key *devPropKey, buf []byte) string {
	b, _, ok := getDevicePropertyBytes(set, data, key, buf)
	if !ok || len(b) < 2 {
		return ""
	}
	u16 := unsafe.Slice((*uint16)(unsafe.Pointer(&b[0])), len(b)/2)
	return strings.TrimSpace(utf16SliceToString(u16))
}

func utf16SliceToString(s []uint16) string {
	for i, v := range s {
		if v == 0 {
			return string(utf16.Decode(s[:i]))
		}
	}
	return string(utf16.Decode(s))
}

// DebugReport returns a summary of all Bluetooth/USB HID battery-capable interfaces detected on this PC.
func DebugReport() []string {
	var lines []string
	for _, dev := range enumerateHidInterfaces() {
		if dev.vid == 0x046D || dev.vid == 0x1532 || dev.vid == 0x05AC || dev.vid == 0x0C45 || dev.usagePage >= 0xFF00 {
			lines = append(lines, fmt.Sprintf("USB HID VID=%04X PID=%04X Usage=%04X:%04X Name=%q", dev.vid, dev.pid, dev.usagePage, dev.usage, dev.product))
		}
	}
	return lines
}
