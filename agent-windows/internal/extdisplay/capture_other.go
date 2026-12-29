//go:build !windows

package extdisplay

import "fmt"

func ListMonitors() []MonitorInfo { return nil }

func PickMonitor(_ int) (MonitorInfo, bool) { return MonitorInfo{}, false }

func CaptureMonitorJPEG(_ MonitorInfo, _ int, _ int) ([]byte, error) {
	return nil, fmt.Errorf("extended display capture is only supported on Windows")
}

func InjectInput(_ MonitorInfo, _ InputEvent) {}

func CheckVirtualDisplayDriver() DriverStatus { return DriverStatus{} }

func OpenWindowsDisplaySettings() error { return nil }
