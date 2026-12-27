package monitor

import (
	"context"
	"math"
	"os/exec"
	"runtime"
	"strconv"
	"strings"
	"sync"
	"time"

	"github.com/shirou/gopsutil/v4/cpu"
	"github.com/shirou/gopsutil/v4/disk"
	"github.com/shirou/gopsutil/v4/mem"
	"github.com/shirou/gopsutil/v4/net"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/desktop"
)

type Metrics struct {
	CPUPercent      float64 `json:"cpuPercent"`
	RAMUsedGB       float64 `json:"ramUsedGb"`
	RAMTotalGB      float64 `json:"ramTotalGb"`
	RAMPercent      float64 `json:"ramPercent"`
	GPUPercent      float64 `json:"gpuPercent"`
	GPUTempC        float64 `json:"gpuTempC"`
	GPUName         string  `json:"gpuName"`
	DiskUsedPercent float64 `json:"diskUsedPercent"`
	DiskFreeGB      float64 `json:"diskFreeGb"`
	NetDownMbps     float64 `json:"netDownMbps"`
	NetUpMbps       float64 `json:"netUpMbps"`
}

type Sampler struct {
	mu           sync.Mutex
	lastNetRecv  uint64
	lastNetSent  uint64
	lastNetAt    time.Time
	hasLastNet   bool
	lastGPUAt    time.Time
	cachedGPU    gpuReading
	hasNvidiaSMI *bool
}

type gpuReading struct {
	name    string
	percent float64
	tempC   float64
}

func NewSampler() *Sampler {
	return &Sampler{}
}

func (s *Sampler) Sample(ctx context.Context) Metrics {
	var m Metrics

	if pcts, err := cpu.PercentWithContext(ctx, 0, false); err == nil && len(pcts) > 0 {
		m.CPUPercent = round1(pcts[0])
	}

	if vm, err := mem.VirtualMemoryWithContext(ctx); err == nil && vm != nil {
		const gb = 1024.0 * 1024.0 * 1024.0
		m.RAMUsedGB = round1(float64(vm.Used) / gb)
		m.RAMTotalGB = round1(float64(vm.Total) / gb)
		m.RAMPercent = round1(vm.UsedPercent)
	}

	diskPath := "/"
	if runtime.GOOS == "windows" {
		diskPath = "C:\\"
	}
	if du, err := disk.UsageWithContext(ctx, diskPath); err == nil && du != nil {
		const gb = 1024.0 * 1024.0 * 1024.0
		m.DiskUsedPercent = round1(du.UsedPercent)
		m.DiskFreeGB = round1(float64(du.Free) / gb)
	}

	if ios, err := net.IOCountersWithContext(ctx, false); err == nil && len(ios) > 0 {
		now := time.Now()
		recv := ios[0].BytesRecv
		sent := ios[0].BytesSent

		s.mu.Lock()
		if s.hasLastNet {
			dt := now.Sub(s.lastNetAt).Seconds()
			if dt > 0.1 {
				if recv >= s.lastNetRecv {
					m.NetDownMbps = round2(float64(recv-s.lastNetRecv) * 8.0 / (dt * 1_000_000.0))
				}
				if sent >= s.lastNetSent {
					m.NetUpMbps = round2(float64(sent-s.lastNetSent) * 8.0 / (dt * 1_000_000.0))
				}
			}
		}
		s.lastNetRecv = recv
		s.lastNetSent = sent
		s.lastNetAt = now
		s.hasLastNet = true
		s.mu.Unlock()
	}

	gpu := s.sampleGPU(ctx)
	m.GPUName = gpu.name
	m.GPUPercent = round1(gpu.percent)
	m.GPUTempC = round1(gpu.tempC)

	return m
}

func (s *Sampler) sampleGPU(ctx context.Context) gpuReading {
	s.mu.Lock()
	if s.hasNvidiaSMI != nil && !*s.hasNvidiaSMI {
		s.mu.Unlock()
		return gpuReading{}
	}
	if time.Since(s.lastGPUAt) < 3*time.Second && s.cachedGPU.name != "" {
		g := s.cachedGPU
		s.mu.Unlock()
		return g
	}
	s.mu.Unlock()

	tctx, cancel := context.WithTimeout(ctx, 1200*time.Millisecond)
	defer cancel()

	cmd := exec.CommandContext(
		tctx,
		"nvidia-smi",
		"--query-gpu=name,utilization.gpu,temperature.gpu",
		"--format=csv,noheader,nounits",
	)
	desktop.HideCommandWindow(cmd)
	out, err := cmd.Output()
	if err != nil {
		if _, lookErr := exec.LookPath("nvidia-smi"); lookErr != nil {
			f := false
			s.mu.Lock()
			s.hasNvidiaSMI = &f
			s.mu.Unlock()
		}
		return gpuReading{}
	}

	t := true
	line := strings.TrimSpace(strings.Split(string(out), "\n")[0])
	parts := strings.Split(line, ",")
	var g gpuReading
	if len(parts) >= 3 {
		g.name = strings.TrimSpace(parts[0])
		g.percent, _ = strconv.ParseFloat(strings.TrimSpace(parts[1]), 64)
		g.tempC, _ = strconv.ParseFloat(strings.TrimSpace(parts[2]), 64)
	}

	s.mu.Lock()
	s.hasNvidiaSMI = &t
	s.cachedGPU = g
	s.lastGPUAt = time.Now()
	s.mu.Unlock()
	return g
}

func round1(v float64) float64 {
	return math.Round(v*10) / 10
}

func round2(v float64) float64 {
	return math.Round(v*100) / 100
}
