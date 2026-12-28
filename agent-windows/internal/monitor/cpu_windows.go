//go:build windows

package monitor

import (
	"encoding/json"
	"net/http"
	"os/exec"
	"strconv"
	"strings"
	"sync"
	"syscall"
	"time"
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

// readCPUClocksGHz reads Base/Max frequency via CallNtPowerInformation and REAL live frequency
// via "\Processor Information(_Total)\% Processor Performance" (matches Windows Task Manager).
var (
	cpuClockMu      sync.Mutex
	lastPerfSample  time.Time
	cachedLiveGHz   float64
	cachedBaseGHz   float64
	perfQueryActive bool
)

func readCPUClocksGHz() (curGHz float64, maxGHz float64) {
	baseGHz := readBaseMaxGHz()

	cpuClockMu.Lock()
	if time.Since(lastPerfSample) < 1400*time.Millisecond && cachedBaseGHz > 0 {
		c, m := cachedLiveGHz, cachedBaseGHz
		cpuClockMu.Unlock()
		return c, m
	}
	if perfQueryActive {
		c, m := cachedLiveGHz, cachedBaseGHz
		cpuClockMu.Unlock()
		if m > 0 {
			return c, m
		}
		return baseGHz, baseGHz
	}
	perfQueryActive = true
	cpuClockMu.Unlock()

	perfPct := readProcessorPerformancePct()
	live := baseGHz
	if baseGHz > 0 && perfPct > 5 {
		live = round2(baseGHz * (perfPct / 100.0))
	}

	cpuClockMu.Lock()
	cachedBaseGHz = baseGHz
	cachedLiveGHz = live
	lastPerfSample = time.Now()
	perfQueryActive = false
	cpuClockMu.Unlock()

	return live, baseGHz
}

func readBaseMaxGHz() float64 {
	cnt, _, _ := procGetActiveProcessorCnt.Call(0xFFFF)
	n := int(cnt)
	if n <= 0 || n > 256 {
		n = 16
	}
	infos := make([]processorPowerInfo, n)
	bufSize := uintptr(n) * unsafe.Sizeof(processorPowerInfo{})
	status, _, _ := procCallNtPowerInfo.Call(
		11, // ProcessorInformation
		0, 0,
		uintptr(unsafe.Pointer(&infos[0])),
		bufSize,
	)
	if status != 0 {
		return 0
	}

	var sumMax uint64
	var valid uint64
	for _, info := range infos {
		if info.MaxMhz == 0 {
			continue
		}
		sumMax += uint64(info.MaxMhz)
		valid++
	}
	if valid == 0 {
		return 0
	}
	return round2(float64(sumMax) / float64(valid) / 1000.0)
}

func readProcessorPerformancePct() float64 {
	ps := `$ErrorActionPreference='SilentlyContinue'; $s=(Get-Counter '\Processor Information(_Total)\% Processor Performance').CounterSamples | Select-Object -First 1; if($s){ [math]::Round($s.CookedValue, 1) }`
	cmd := exec.Command("powershell", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", ps)
	desktop.HideCommandWindow(cmd)
	out, err := cmd.Output()
	if err != nil {
		return 0
	}
	v, err := strconv.ParseFloat(strings.TrimSpace(string(out)), 64)
	if err != nil || v <= 0 || v > 300 {
		return 0
	}
	return v
}

// readCPUTempC tries multiple non-admin & admin sources:
// 1. LibreHardwareMonitor local web server (127.0.0.1:8085/data.json)
// 2. Windows Performance Counter "\Thermal Zone Information(*)\Temperature" (works without Admin on most laptops)
// 3. WMI root/LibreHardwareMonitor, root/OpenHardwareMonitor, and root/WMI MSAcpi_ThermalZoneTemperature
func readCPUTempC() float64 {
	if t := readLHMHttpCPUTemp(); t > 0 {
		return t
	}

	ps := `
$ErrorActionPreference = 'SilentlyContinue'
# 1. LibreHardwareMonitor / OpenHardwareMonitor WMI
foreach ($ns in @('root\LibreHardwareMonitor', 'root\OpenHardwareMonitor')) {
  $s = Get-CimInstance -Namespace $ns -ClassName Sensor | Where-Object { $_.SensorType -eq 'Temperature' -and ($_.Name -match 'CPU Package|Core \(Tctl|Tdie|CPU') } | Select-Object -First 1
  if ($s -and $s.Value -gt 10 -and $s.Value -lt 125) { [math]::Round($s.Value, 1); exit 0 }
}
# 2. Windows Performance Counter (no admin needed)
$c = Get-Counter '\Thermal Zone Information(*)\Temperature'
if ($c -and $c.CounterSamples) {
  $vals = $c.CounterSamples | ForEach-Object {
    $v = $_.CookedValue
    if ($v -gt 200) { $v = $v - 273.15 }
    if ($v -gt 15 -and $v -lt 120) { $v }
  }
  $best = ($vals | Measure-Object -Maximum).Maximum
  if ($best -gt 15) { [math]::Round($best, 1); exit 0 }
}
# 3. ACPI Thermal Zone (if running elevated)
$t = (Get-CimInstance -Namespace root\WMI -ClassName MSAcpi_ThermalZoneTemperature | Select-Object -First 1).CurrentTemperature
if ($t) {
  $cels = ($t / 10.0) - 273.15
  if ($cels -gt 15 -and $cels -lt 120) { [math]::Round($cels, 1); exit 0 }
}
`
	cmd := exec.Command("powershell", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", ps)
	desktop.HideCommandWindow(cmd)
	out, err := cmd.Output()
	if err != nil {
		return 0
	}
	val, err := strconv.ParseFloat(strings.TrimSpace(string(out)), 64)
	if err != nil || val < 15 || val > 120 {
		return 0
	}
	return round1(val)
}

func readLHMHttpCPUTemp() float64 {
	client := &http.Client{Timeout: 350 * time.Millisecond}
	resp, err := client.Get("http://127.0.0.1:8085/data.json")
	if err != nil {
		return 0
	}
	defer resp.Body.Close()
	var root lhmNode
	if err := json.NewDecoder(resp.Body).Decode(&root); err != nil {
		return 0
	}
	return findLhmCpuTemp(&root, false)
}

type lhmNode struct {
	Text     string    `json:"Text"`
	Value    string    `json:"Value"`
	Children []lhmNode `json:"Children"`
}

func findLhmCpuTemp(n *lhmNode, underCpu bool) float64 {
	if n == nil {
		return 0
	}
	lower := strings.ToLower(n.Text)
	isCpu := underCpu || strings.Contains(lower, "intel") || strings.Contains(lower, "ryzen") || strings.Contains(lower, "amd ") || strings.Contains(lower, "cpu")
	if underCpu && strings.Contains(n.Value, "°C") && (strings.Contains(lower, "package") || strings.Contains(lower, "tctl") || strings.Contains(lower, "core max") || strings.Contains(lower, "cpu")) {
		numStr := strings.TrimSpace(strings.Split(n.Value, "°C")[0])
		numStr = strings.ReplaceAll(numStr, ",", ".")
		if v, err := strconv.ParseFloat(numStr, 64); err == nil && v > 15 && v < 120 {
			return round1(v)
		}
	}
	for i := range n.Children {
		if v := findLhmCpuTemp(&n.Children[i], isCpu); v > 0 {
			return v
		}
	}
	return 0
}
