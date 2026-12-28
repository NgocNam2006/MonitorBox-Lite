//go:build windows

package battery

import (
	"strings"
	"sync"
	"syscall"
	"time"
	"unicode/utf16"
	"unsafe"
)

const (
	digcfPresent    = 0x00000002
	digcfAllClasses = 0x00000004
)

var (
	kernel32Bat             = syscall.NewLazyDLL("kernel32.dll")
	procGetSystemPower      = kernel32Bat.NewProc("GetSystemPowerStatus")
	setupapi                = syscall.NewLazyDLL("setupapi.dll")
	procSetupDiGetClassDevs = setupapi.NewProc("SetupDiGetClassDevsW")
	procSetupDiEnumDevInfo  = setupapi.NewProc("SetupDiEnumDeviceInfo")
	procSetupDiGetInstID    = setupapi.NewProc("SetupDiGetDeviceInstanceIdW")
	procSetupDiGetDevProp   = setupapi.NewProc("SetupDiGetDevicePropertyW")
	procSetupDiDestroyList  = setupapi.NewProc("SetupDiDestroyDeviceInfoList")

	// {104EA319-6EE2-4701-BD47-8DDBF425BBE5}, pid 2 — Windows Bluetooth & PnP Battery % (0..100 byte)
	pkeyBatteryLevel = devPropKey{
		fmtid: guid{0x104EA319, 0x6EE2, 0x4701, [8]byte{0xBD, 0x47, 0x8D, 0xDB, 0xF4, 0x25, 0xBB, 0xE5}},
		pid:   2,
	}
	// {A45C254E-DF1C-4EFD-8020-67D146A850E0}, pid 14 — DEVPKEY_Device_FriendlyName
	pkeyFriendlyName = devPropKey{
		fmtid: guid{0xA45C254E, 0xDF1C, 0x4EFD, [8]byte{0x80, 0x20, 0x67, 0xD1, 0x46, 0xA8, 0x50, 0xE0}},
		pid:   14,
	}
	// {A45C254E-DF1C-4EFD-8020-67D146A850E0}, pid 2 — DEVPKEY_Device_DeviceDesc (fallback when FriendlyName empty)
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
}

func NewReader() *Reader {
	return &Reader{
		cachedPerip: []DeviceBattery{},
	}
}

// Read returns an instant Laptop battery reading + cached (12s TTL) Bluetooth & wireless HID peripheral batteries.
func (r *Reader) Read() Snapshot {
	snap := Snapshot{
		LaptopLevel: -1,
		Devices:     make([]DeviceBattery, 0, 6),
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

	// 2. Read Bluetooth & wireless HID mice, headsets, keyboards, controllers via SetupAPI (cached 12s)
	r.mu.Lock()
	if time.Since(r.lastPeripAt) >= 12*time.Second {
		r.cachedPerip = readSetupAPIBatteries()
		r.lastPeripAt = time.Now()
	}
	perips := append([]DeviceBattery(nil), r.cachedPerip...)
	r.mu.Unlock()

	snap.Devices = append(snap.Devices, perips...)
	return snap
}

func readSetupAPIBatteries() []DeviceBattery {
	set, _, _ := procSetupDiGetClassDevs.Call(0, 0, 0, uintptr(digcfPresent|digcfAllClasses))
	if set == 0 || set == ^uintptr(0) {
		return nil
	}
	defer func() {
		_, _, _ = procSetupDiDestroyList.Call(set)
	}()

	var nodes []RawNode
	idBuf := make([]uint16, 512)
	propBuf := make([]byte, 1024)

	var index uint32
	for index = 0; index < 4096; index++ {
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
		// Inspect Bluetooth Classic, Bluetooth LE, and Wireless USB/HID receivers (skip internal ACPI laptop battery nodes)
		if !strings.HasPrefix(upperID, "BTH") && !strings.HasPrefix(upperID, "HID\\") && !strings.HasPrefix(upperID, "USB\\") {
			continue
		}

		var connectedPtr *bool
		if b, okConn := getDevicePropertyBytes(set, &data, &pkeyIsConnected, propBuf); okConn && len(b) > 0 {
			c := b[0] != 0
			connectedPtr = &c
		}

		lvlBytes, hasLvl := getDevicePropertyBytes(set, &data, &pkeyBatteryLevel, propBuf)
		if !hasLvl || len(lvlBytes) < 1 {
			if connectedPtr != nil && *connectedPtr && strings.HasPrefix(upperID, "BTH") {
				nodes = append(nodes, RawNode{InstanceID: instID, Level: -1, Connected: connectedPtr})
			}
			continue
		}
		level := int(lvlBytes[0])
		if level < 0 || level > 100 {
			continue
		}

		name := getDevicePropertyString(set, &data, &pkeyFriendlyName, propBuf)
		if name == "" {
			name = getDevicePropertyString(set, &data, &pkeyDeviceDesc, propBuf)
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

func getDevicePropertyBytes(set uintptr, data *spDevInfoData, key *devPropKey, buf []byte) ([]byte, bool) {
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
		return nil, false
	}
	return buf[:reqSize], true
}

func getDevicePropertyString(set uintptr, data *spDevInfoData, key *devPropKey, buf []byte) string {
	b, ok := getDevicePropertyBytes(set, data, key, buf)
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
