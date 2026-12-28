//go:build !windows

package monitor

func readCPUClocksGHz() (float64, float64) { return 0, 0 }

func readCPUTempC() float64 { return 0 }
