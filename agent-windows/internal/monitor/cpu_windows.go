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

type pdhFmtCounterValue struct {
	CStatus     uint32
	_           uint32
	DoubleValue float64
}

var (
	powrprofMon               = syscall.NewLazyDLL("powrprof.dll")
	procCallNtPowerInfo       = powrprofMon.NewProc("CallNtPowerInformation")
	kernel32Mon               = syscall.NewLazyDLL("kernel32.dll")
	procGetActiveProcessorCnt = kernel32Mon.NewProc("GetActiveProcessorCount")

	pdhDLL                        = syscall.NewLazyDLL("pdh.dll")
	procPdhOpenQueryW             = pdhDLL.NewProc("PdhOpenQueryW")
	procPdhAddEnglishCounterW     = pdhDLL.NewProc("PdhAddEnglishCounterW")
	procPdhCollectQueryData       = pdhDLL.NewProc("PdhCollectQueryData")
	procPdhGetFormattedCounterVal = pdhDLL.NewProc("PdhGetFormattedCounterValue")
)

const pdhFmtDouble = 0x00000200

var (
	pdhInitOnce sync.Once
	pdhQuery    uintptr
	pdhPerfCtr  uintptr
	pdhTempCtr  uintptr
	pdhWarmup   bool

	cpuClockMu    sync.Mutex
	cachedMaxGHz  float64
	cachedLiveGHz float64
)

func ensurePDH() {
	pdhInitOnce.Do(func() {
		r, _, _ := procPdhOpenQueryW.Call(0, 0, uintptr(unsafe.Pointer(&pdhQuery)))
		if r != 0 || pdhQuery == 0 {
			return
		}
		perfPath, _ := syscall.UTF16PtrFromString(`\Processor Information(_Total)\% Processor Performance`)
		procPdhAddEnglishCounterW.Call(pdhQuery, uintptr(unsafe.Pointer(perfPath)), 0, uintptr(unsafe.Pointer(&pdhPerfCtr)))

		tempPath, _ := syscall.UTF16PtrFromString(`\Thermal Zone Information(*)\Temperature`)
		procPdhAddEnglishCounterW.Call(pdhQuery, uintptr(unsafe.Pointer(tempPath)), 0, uintptr(unsafe.Pointer(&pdhTempCtr)))

		// Initial baseline collection (rate counters need 2 collections)
		procPdhCollectQueryData.Call(pdhQuery)
	})
}

func readPDHValues() (perfPct float64, tempC float64) {
	ensurePDH()
	if pdhQuery == 0 {
		return 0, 0
	}
	if !pdhWarmup {
		time.Sleep(80 * time.Millisecond)
		pdhWarmup = true
	}
	r, _, _ := procPdhCollectQueryData.Call(pdhQuery)
	if r != 0 {
		return 0, 0
	}
	if pdhPerfCtr != 0 {
		var val pdhFmtCounterValue
		r2, _, _ := procPdhGetFormattedCounterVal.Call(pdhPerfCtr, pdhFmtDouble, 0, uintptr(unsafe.Pointer(&val)))
		if r2 == 0 && val.CStatus == 0 && val.DoubleValue > 0 && val.DoubleValue <= 300 {
			perfPct = val.DoubleValue
		}
	}
	if pdhTempCtr != 0 {
		var val pdhFmtCounterValue
		r2, _, _ := procPdhGetFormattedCounterVal.Call(pdhTempCtr, pdhFmtDouble, 0, uintptr(unsafe.Pointer(&val)))
		if r2 == 0 && val.CStatus == 0 {
			v := val.DoubleValue
			if v > 200 {
				v -= 273.15
			}
			if v > 15 && v < 120 {
				tempC = round1(v)
			}
		}
	}
	return perfPct, tempC
}

// readCPUClocksGHz starts live frequency at 0.0 (never defaulting to baseGHz) and reads
// live % Processor Performance via native PDH so idle drops cleanly and never exceeds maxGHz.
func readCPUClocksGHz() (curGHz float64, maxGHz float64) {
	baseGHz := readBaseMaxGHz()
	perfPct, _ := readPDHValues()

	cpuClockMu.Lock()
	defer cpuClockMu.Unlock()

	if baseGHz > cachedMaxGHz {
		cachedMaxGHz = baseGHz
	}
	maxOut := cachedMaxGHz
	if maxOut <= 0 {
		maxOut = baseGHz
	}

	if baseGHz > 0 && perfPct > 1.0 {
		live := round2(baseGHz * (perfPct / 100.0))
		if live > maxOut {
			// If Turbo Boost exceeds base clock, raise maxOut to match so curGHz <= maxGHz always
			maxOut = live
			cachedMaxGHz = live
		}
		cachedLiveGHz = live
	}
	return cachedLiveGHz, maxOut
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

func round1(v float64) float64 {
	return float64(int(v*10+0.5)) / 10.0
}

// readCPUTempC tries multiple non-admin & admin sources:
// 1. Native PDH Thermal Zone counter
// 2. LibreHardwareMonitor local web server (127.0.0.1:8085/data.json)
// 3. WMI Win32_PerfFormattedData_Counters_ThermalZoneInformation (no admin needed)
// 4. WMI root/LibreHardwareMonitor, root/OpenHardwareMonitor, root/WMI MSAcpi_ThermalZoneTemperature
func readCPUTempC() float64 {
	if _, t := readPDHValues(); t > 0 {
		return t
	}
	if t := readLHMHttpCPUTemp(); t > 0 {
		return t
	}

	ps := `
$ErrorActionPreference = 'SilentlyContinue'
# 1. LibreHardwareMonitor / OpenHardwareMonitor WMI
foreach ($ns in @('root\LibreHardwareMonitor', 'root\OpenHardwareMonitor')) {
  $s = Get-CimInstance -Namespace $ns -ClassName Sensor | Where-Object { $_.SensorType -eq 'Temperature' -and ($_.Name -match 'CPU Package|Core \(Tctl|Tdie|CPU') } | Select-Object -First 1
  if ($s -and $s.Value -gt 15 -and $s.Value -lt 125) { [math]::Round($s.Value, 1); exit 0 }
}
# 2. Win32_PerfFormattedData_Counters_ThermalZoneInformation (works without Admin)
$tz = Get-CimInstance -Namespace root\cimv2 -ClassName Win32_PerfFormattedData_Counters_ThermalZoneInformation
if ($tz) {
  $vals = $tz | ForEach-Object {
    $v = [double]$_.HighPrecisionTemperature
    if ($v -gt 2000) { $v = ($v / 10.0) - 273.15 }
    elseif ($v -gt 200) { $v = $v - 273.15 }
    if ($v -le 15) {
      $v2 = [double]$_.Temperature
      if ($v2 -gt 200) { $v2 = $v2 - 273.15 }
      $v = $v2
    }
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
	v, err := strconv.ParseFloat(strings.TrimSpace(string(out)), 64)
	if err != nil || v <= 15 || v > 125 {
		return 0
	}
	return v
}

func readLHMHttpCPUTemp() float64 {
	client := &http.Client{Timeout: 350 * time.Millisecond}
	resp, err := client.Get("http://127.0.0.1:8085/data.json")
	if err != nil {
		return 0
	}
	defer resp.Body.Close()
	var root map[string]any
	if err := json.NewDecoder(resp.Body).Decode(&root); err != nil {
		return 0
	}
	return findLHMTempNode(root)
}

func findLHMTempNode(node map[string]any) float64 {
	text, _ := node["Text"].(string)
	valStr, _ := node["Value"].(string)
	if strings.Contains(text, "CPU Package") || strings.Contains(text, "Core (Tctl/Tdie)") || strings.Contains(text, "Core Max") {
		clean := strings.TrimSpace(strings.ReplaceAll(valStr, "°C", ""))
		clean = strings.ReplaceAll(clean, ",", ".")
		if v, err := strconv.ParseFloat(clean, 64); err == nil && v > 15 && v < 125 {
			return v
		}
	}
	if children, ok := node["Children"].([]any); ok {
		for _, ch := range children {
			if m, ok := ch.(map[string]any); ok {
				if t := findLHMTempNode(m); t > 0 {
					return t
				}
			}
		}
	}
	return 0
}
