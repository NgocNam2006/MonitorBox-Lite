package monitor

import (
	"context"
	"math"
	"net"
	"os/exec"
	"runtime"
	"sort"
	"strconv"
	"strings"
	"sync"
	"time"

	"github.com/shirou/gopsutil/v4/cpu"
	"github.com/shirou/gopsutil/v4/disk"
	"github.com/shirou/gopsutil/v4/host"
	"github.com/shirou/gopsutil/v4/mem"
	gnet "github.com/shirou/gopsutil/v4/net"
	"github.com/shirou/gopsutil/v4/process"

	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/battery"
	"github.com/NgocNam2006/MonitorBox-Lite/agent-windows/internal/desktop"
)

type ProcInfo struct {
	Name  string  `json:"name"`
	CPU   float64 `json:"cpu"`
	MemMB float64 `json:"memMb"`
}

type DiskInfo struct {
	Mount       string  `json:"mount"`
	UsedGB      float64 `json:"usedGb"`
	TotalGB     float64 `json:"totalGb"`
	FreeGB      float64 `json:"freeGb"`
	UsedPercent float64 `json:"usedPercent"`
}

type Metrics struct {
	CPUName         string           `json:"cpuName"`
	CPUPercent      float64          `json:"cpuPercent"`
	CPUTempC        float64          `json:"cpuTempC"`
	CPUFreqGHz      float64          `json:"cpuFreqGhz"`
	CPUMaxFreqGHz   float64          `json:"cpuMaxFreqGhz"`
	RAMUsedGB       float64          `json:"ramUsedGb"`
	RAMTotalGB      float64          `json:"ramTotalGb"`
	RAMPercent      float64          `json:"ramPercent"`
	GPUPercent      float64          `json:"gpuPercent"`
	GPUTempC        float64          `json:"gpuTempC"`
	GPUFreqGHz      float64          `json:"gpuFreqGhz"`
	GPUMaxFreqGHz   float64          `json:"gpuMaxFreqGhz"`
	GPUVramUsedGB   float64          `json:"gpuVramUsedGb"`
	GPUVramTotalGB  float64          `json:"gpuVramTotalGb"`
	GPUVramPercent  float64          `json:"gpuVramPercent"`
	GPUName         string           `json:"gpuName"`
	DiskUsedPercent float64          `json:"diskUsedPercent"`
	DiskFreeGB      float64          `json:"diskFreeGb"`
	Disks           []DiskInfo       `json:"disks,omitempty"`
	NetDownMbps     float64          `json:"netDownMbps"`
	NetUpMbps       float64          `json:"netUpMbps"`
	PingMs          float64          `json:"pingMs"`
	PingGoogleMs    float64          `json:"pingGoogleMs"`
	LanIP           string           `json:"lanIp,omitempty"`
	TailscaleIP     string           `json:"tailscaleIp,omitempty"`
	UptimeSec       uint64           `json:"uptimeSec"`
	Batteries       battery.Snapshot `json:"batteries"`
	TopProcs        []ProcInfo       `json:"topProcs,omitempty"`
}

type Sampler struct {
	mu           sync.Mutex
	pingHost     string
	batReader    *battery.Reader
	lastNetRecv  uint64
	lastNetSent  uint64
	lastNetAt    time.Time
	hasLastNet   bool
	lastGPUAt    time.Time
	cachedGPU    gpuReading
	hasNvidiaSMI *bool
	lastCPUTemp  time.Time
	cachedCPUTmp float64
	lastPingAt      time.Time
	cachedPingMs    float64
	cachedPingGMs   float64
	cachedLanIP     string
	cachedTsIP      string
	lastProcsAt  time.Time
	cachedProcs  []ProcInfo
	lastDisksAt  time.Time
	cachedDisks  []DiskInfo
	cachedUptime    uint64
	cpuNameOnce     sync.Once
	cpuName         string
	gpuNameOnce     sync.Once
	gpuFallbackName string
}

type gpuReading struct {
	name        string
	percent     float64
	tempC       float64
	freqGHz     float64
	maxFreqGHz  float64
	vramUsedGB  float64
	vramTotalGB float64
	vramPercent float64
}

func NewSampler() *Sampler {
	return &Sampler{
		pingHost:  "1.1.1.1",
		batReader: battery.NewReader(),
	}
}

func (s *Sampler) SetPingHost(host string) {
	s.mu.Lock()
	s.pingHost = strings.TrimSpace(host)
	s.mu.Unlock()
}

func (s *Sampler) Sample(ctx context.Context) Metrics {
	var m Metrics

	s.cpuNameOnce.Do(func() {
		if infos, err := cpu.InfoWithContext(ctx); err == nil && len(infos) > 0 {
			name := strings.TrimSpace(infos[0].ModelName)
			name = strings.ReplaceAll(name, "(R)", "")
			name = strings.ReplaceAll(name, "(TM)", "")
			if idx := strings.Index(name, " w/ "); idx > 0 {
				name = name[:idx]
			}
			if idx := strings.Index(name, " @ "); idx > 0 {
				name = name[:idx]
			}
			s.cpuName = strings.Join(strings.Fields(name), " ")
		}
	})
	m.CPUName = s.cpuName

	if pcts, err := cpu.PercentWithContext(ctx, 0, false); err == nil && len(pcts) > 0 {
		m.CPUPercent = round1(pcts[0])
	}
	_, m.CPUMaxFreqGHz = readCPUClocksGHz()
	if m.CPUMaxFreqGHz > 0 {
		m.CPUFreqGHz = round2(m.CPUMaxFreqGHz * (m.CPUPercent / 100.0))
	}
	m.CPUTempC = s.sampleCPUTemp()

	if vm, err := mem.VirtualMemoryWithContext(ctx); err == nil && vm != nil {
		const gb = 1024.0 * 1024.0 * 1024.0
		m.RAMUsedGB = round1(float64(vm.Used) / gb)
		m.RAMTotalGB = round1(float64(vm.Total) / gb)
		m.RAMPercent = round1(vm.UsedPercent)
	}

	m.Disks, m.UptimeSec = s.sampleDisksAndUptime(ctx)
	if len(m.Disks) > 0 {
		m.DiskUsedPercent = m.Disks[0].UsedPercent
		m.DiskFreeGB = m.Disks[0].FreeGB
	}

	if ios, err := gnet.IOCountersWithContext(ctx, false); err == nil && len(ios) > 0 {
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
	m.GPUFreqGHz = gpu.freqGHz
	m.GPUMaxFreqGHz = gpu.maxFreqGHz
	m.GPUVramUsedGB = gpu.vramUsedGB
	m.GPUVramTotalGB = gpu.vramTotalGB
	m.GPUVramPercent = gpu.vramPercent

	m.PingMs, m.PingGoogleMs, m.LanIP, m.TailscaleIP = s.sampleNetDetails()
	m.Batteries = s.batReader.Read()
	m.TopProcs = s.sampleTopProcs(ctx)

	return m
}

func (s *Sampler) sampleDisksAndUptime(ctx context.Context) ([]DiskInfo, uint64) {
	s.mu.Lock()
	if time.Since(s.lastDisksAt) < 12*time.Second && len(s.cachedDisks) > 0 {
		cp := append([]DiskInfo(nil), s.cachedDisks...)
		up := s.cachedUptime
		s.mu.Unlock()
		return cp, up
	}
	s.lastDisksAt = time.Now()
	s.mu.Unlock()

	const gb = 1024.0 * 1024.0 * 1024.0
	var disks []DiskInfo
	if runtime.GOOS == "windows" {
		parts, err := disk.PartitionsWithContext(ctx, false)
		if err == nil {
			for _, p := range parts {
				du, uErr := disk.UsageWithContext(ctx, p.Mountpoint)
				if uErr != nil || du == nil || du.Total == 0 {
					continue
				}
				disks = append(disks, DiskInfo{
					Mount:       strings.TrimRight(p.Mountpoint, `\`),
					UsedGB:      round1(float64(du.Used) / gb),
					TotalGB:     round1(float64(du.Total) / gb),
					FreeGB:      round1(float64(du.Free) / gb),
					UsedPercent: round1(du.UsedPercent),
				})
			}
		}
	}
	if len(disks) == 0 {
		root := "/"
		if runtime.GOOS == "windows" {
			root = "C:\\"
		}
		if du, err := disk.UsageWithContext(ctx, root); err == nil && du != nil {
			disks = append(disks, DiskInfo{
				Mount:       strings.TrimRight(root, `\`),
				UsedGB:      round1(float64(du.Used) / gb),
				TotalGB:     round1(float64(du.Total) / gb),
				FreeGB:      round1(float64(du.Free) / gb),
				UsedPercent: round1(du.UsedPercent),
			})
		}
	}

	up, _ := host.UptimeWithContext(ctx)

	s.mu.Lock()
	s.cachedDisks = disks
	s.cachedUptime = up
	s.mu.Unlock()
	return disks, up
}

func (s *Sampler) sampleNetDetails() (float64, float64, string, string) {
	s.mu.Lock()
	hostAddr := s.pingHost
	if time.Since(s.lastPingAt) < 5*time.Second {
		p1, p2, lan, ts := s.cachedPingMs, s.cachedPingGMs, s.cachedLanIP, s.cachedTsIP
		s.mu.Unlock()
		return p1, p2, lan, ts
	}
	s.lastPingAt = time.Now()
	prev1, prev2 := s.cachedPingMs, s.cachedPingGMs
	s.mu.Unlock()

	dialPing := func(addr string) float64 {
		if addr == "" {
			return -1
		}
		target := addr
		if !strings.Contains(target, ":") {
			target = net.JoinHostPort(addr, "443")
		}
		start := time.Now()
		conn, err := net.DialTimeout("tcp", target, 1200*time.Millisecond)
		if err != nil && !strings.Contains(addr, ":") {
			start = time.Now()
			conn, err = net.DialTimeout("tcp", net.JoinHostPort(addr, "53"), 1200*time.Millisecond)
		}
		if err == nil && conn != nil {
			ms := round1(float64(time.Since(start).Microseconds()) / 1000.0)
			_ = conn.Close()
			return ms
		}
		return -1
	}

	p1 := prev1
	if hostAddr != "" {
		p1 = dialPing(hostAddr)
	} else {
		p1 = 0
	}
	p2 := prev2
	p2 = dialPing("8.8.8.8")

	var lanIP, tsIP string
	if ifaces, err := net.Interfaces(); err == nil {
		for _, iface := range ifaces {
			if iface.Flags&net.FlagUp == 0 || iface.Flags&net.FlagLoopback != 0 {
				continue
			}
			addrs, _ := iface.Addrs()
			for _, a := range addrs {
				ipNet, ok := a.(*net.IPNet)
				if !ok || ipNet.IP == nil {
					continue
				}
				ip4 := ipNet.IP.To4()
				if ip4 == nil {
					continue
				}
				if ip4[0] == 100 && ip4[1] >= 64 && ip4[1] <= 127 {
					if tsIP == "" {
						tsIP = ip4.String()
					}
				} else if ip4[0] == 192 && ip4[1] == 168 || ip4[0] == 10 || (ip4[0] == 172 && ip4[1] >= 16 && ip4[1] <= 31) {
					if lanIP == "" {
						lanIP = ip4.String()
					}
				}
			}
		}
	}

	s.mu.Lock()
	s.cachedPingMs = p1
	s.cachedPingGMs = p2
	s.cachedLanIP = lanIP
	s.cachedTsIP = tsIP
	s.mu.Unlock()
	return p1, p2, lanIP, tsIP
}

func (s *Sampler) sampleTopProcs(ctx context.Context) []ProcInfo {
	s.mu.Lock()
	if time.Since(s.lastProcsAt) < 5*time.Second && len(s.cachedProcs) > 0 {
		cp := make([]ProcInfo, len(s.cachedProcs))
		copy(cp, s.cachedProcs)
		s.mu.Unlock()
		return cp
	}
	s.lastProcsAt = time.Now()
	s.mu.Unlock()

	procs, err := process.ProcessesWithContext(ctx)
	if err != nil || len(procs) == 0 {
		return nil
	}
	list := make([]ProcInfo, 0, 32)
	limit := len(procs)
	if limit > 120 {
		limit = 120
	}
	for i := 0; i < limit; i++ {
		p := procs[i]
		mi, err := p.MemoryInfoWithContext(ctx)
		if err != nil || mi == nil {
			continue
		}
		mb := float64(mi.RSS) / (1024.0 * 1024.0)
		if mb < 25 {
			continue
		}
		name, err := p.NameWithContext(ctx)
		if err != nil || name == "" {
			continue
		}
		c, _ := p.CPUPercentWithContext(ctx)
		list = append(list, ProcInfo{
			Name:  name,
			CPU:   round1(c),
			MemMB: round1(mb),
		})
	}
	sort.Slice(list, func(i, j int) bool {
		return list[i].MemMB > list[j].MemMB
	})
	if len(list) > 6 {
		list = list[:6]
	}

	s.mu.Lock()
	s.cachedProcs = list
	s.mu.Unlock()
	return list
}

func (s *Sampler) sampleCPUTemp() float64 {
	s.mu.Lock()
	if time.Since(s.lastCPUTemp) < 6*time.Second {
		v := s.cachedCPUTmp
		s.mu.Unlock()
		return v
	}
	s.lastCPUTemp = time.Now()
	s.mu.Unlock()

	t := readCPUTempC()
	s.mu.Lock()
	s.cachedCPUTmp = t
	s.mu.Unlock()
	return t
}

func (s *Sampler) resolveFallbackGPUName(ctx context.Context) string {
	s.gpuNameOnce.Do(func() {
		if runtime.GOOS != "windows" {
			return
		}
		tctx, cancel := context.WithTimeout(ctx, 3*time.Second)
		defer cancel()
		cmd := exec.CommandContext(
			tctx,
			"powershell",
			"-NoProfile",
			"-NonInteractive",
			"-Command",
			"(Get-CimInstance Win32_VideoController | Select-Object -ExpandProperty Name) -join \"`n\"",
		)
		desktop.HideCommandWindow(cmd)
		out, err := cmd.Output()
		if err != nil {
			return
		}
		var best, first string
		for _, raw := range strings.Split(string(out), "\n") {
			name := strings.TrimSpace(raw)
			if name == "" {
				continue
			}
			if first == "" {
				first = name
			}
			low := strings.ToLower(name)
			if strings.Contains(low, "nvidia") || strings.Contains(low, "rtx") || strings.Contains(low, "gtx") || strings.Contains(low, "radeon rx") || strings.Contains(low, "arc ") {
				best = name
				break
			}
		}
		if best != "" {
			s.gpuFallbackName = best
		} else {
			s.gpuFallbackName = first
		}
	})
	return s.gpuFallbackName
}

func (s *Sampler) sampleGPU(ctx context.Context) gpuReading {
	s.mu.Lock()
	if s.hasNvidiaSMI != nil && !*s.hasNvidiaSMI {
		cachedName := s.cachedGPU.name
		s.mu.Unlock()
		if cachedName == "" {
			cachedName = s.resolveFallbackGPUName(ctx)
		}
		return gpuReading{name: cachedName}
	}
	if time.Since(s.lastGPUAt) < 2*time.Second && s.cachedGPU.name != "" {
		g := s.cachedGPU
		s.mu.Unlock()
		return g
	}
	prev := s.cachedGPU
	s.mu.Unlock()

	tctx, cancel := context.WithTimeout(ctx, 1800*time.Millisecond)
	defer cancel()

	cmd := exec.CommandContext(
		tctx,
		"nvidia-smi",
		"--query-gpu=name,utilization.gpu,temperature.gpu,clocks.current.graphics,clocks.max.graphics,memory.used,memory.total",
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
		if prev.name == "" {
			prev.name = s.resolveFallbackGPUName(ctx)
		}
		return prev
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
	if g.name == "" {
		if prev.name != "" {
			g.name = prev.name
		} else {
			g.name = s.resolveFallbackGPUName(ctx)
		}
	}
	if len(parts) >= 5 {
		maxMhz, _ := strconv.ParseFloat(strings.TrimSpace(parts[4]), 64)
		g.maxFreqGHz = round2(maxMhz / 1000.0)
		if g.maxFreqGHz > 0 {
			// Formula requested: current GPU clock = max clock * GPU usage %
			g.freqGHz = round2(g.maxFreqGHz * (g.percent / 100.0))
		}
	}
	if len(parts) >= 7 {
		usedMiB, _ := strconv.ParseFloat(strings.TrimSpace(parts[5]), 64)
		totalMiB, _ := strconv.ParseFloat(strings.TrimSpace(parts[6]), 64)
		if totalMiB > 0 {
			g.vramUsedGB = round1(usedMiB / 1024.0)
			g.vramTotalGB = round1(totalMiB / 1024.0)
			g.vramPercent = round1((usedMiB / totalMiB) * 100.0)
		}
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
