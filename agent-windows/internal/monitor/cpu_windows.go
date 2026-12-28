//go:build windows

package monitor

import (
	"os/exec"
	"strconv"
	"strings"
	"syscall"
	"unsafe"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/desktop"
)

type processorPowerInfo struct {
	Number           uint32
	MaxMhz           uint32
	CurrentMhz       uint32
	MhzLimit         uint32
	MaxIdleState     uint32
	CurrentIdleState uint32
}

var (
	powrprofMon               = syscall.NewLazyDLL("powrprof.dll")
	procCallNtPowerInfo       = powrprofMon.NewProc("CallNtPowerInformation")
	kernel32Mon               = syscall.NewLazyDLL("kernel32.dll")
	procGetActiveProcessorCnt = kernel32Mon.NewProc("GetActiveProcessorCount")
)

// readCPUClocksGHz reads live Current & Max CPU frequency via Win32 CallNtPowerInformation (<0.05ms).
func readCPUClocksGHz() (curGHz float64, maxGHz float64) {
	cnt, _, _ := procGetActiveProcessorCnt.Call(0xFFFF)
	n := int(cnt)
	if n <= 0 || n > 256 {
		n = 16
	}
	infos := make([]processorPowerInfo, n)
	bufSize := uintptr(n) * unsafe.Sizeof(processorPowerInfo{})
	// InformationLevel 11 = ProcessorInformation
	status, _, _ := procCallNtPowerInfo.Call(
		11,
		0, 0,
		uintptr(unsafe.Pointer(&infos[0])),
		bufSize,
	)
	if status != 0 {
		return 0, 0
	}

	var sumCur, sumMax uint64
	var valid uint64
	for _, info := range infos {
		if info.MaxMhz == 0 {
			continue
		}
		cur := info.CurrentMhz
		if cur == 0 {
			cur = info.MhzLimit
		}
		sumCur += uint64(cur)
		sumMax += uint64(info.MaxMhz)
		valid++
	}
	if valid == 0 {
		return 0, 0
	}
	curGHz = round2(float64(sumCur) / float64(valid) / 1000.0)
	maxGHz = round2(float64(sumMax) / float64(valid) / 1000.0)
	return curGHz, maxGHz
}

// readCPUTempC queries ACPI thermal zones on Windows laptops/boards (returns 0 if unavailable).
func readCPUTempC() float64 {
	ps := `$ErrorActionPreference='SilentlyContinue'; $t=(Get-CimInstance -Namespace root/WMI -ClassName MSAcpi_ThermalZoneTemperature | Select-Object -First 1).CurrentTemperature; if($t){ [math]::Round(($t/10)-273.15,1) }`
	cmd := exec.Command("powershell", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", ps)
	desktop.HideCommandWindow(cmd)
	out, err := cmd.Output()
	if err != nil {
		return 0
	}
	val, err := strconv.ParseFloat(strings.TrimSpace(string(out)), 64)
	if err != nil || val < 10 || val > 125 {
		return 0
	}
	return round1(val)
}
