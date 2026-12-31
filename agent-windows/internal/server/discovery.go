package server

import (
	"context"
	"encoding/json"
	"fmt"
	"net"
	"net/http"
	"strings"
	"time"
)

const udpDiscoverMagic = "MONITORBOX_DISCOVER"

type DiscoveryInfo struct {
	OK        bool     `json:"ok"`
	App       string   `json:"app"`
	MachineID string   `json:"machineId"`
	Hostname  string   `json:"hostname"`
	Version   string   `json:"version"`
	Port      string   `json:"port"`
	URLs      []string `json:"urls"`
	PairReady bool     `json:"pairReady"`
}

func (s *Server) buildDiscoveryInfo() DiscoveryInfo {
	s.cfgMu.RLock()
	port := extractPort(s.cfg.Listen)
	machID := s.cfg.MachineID
	s.cfgMu.RUnlock()

	urls := s.collectCandidateURLs(port)
	return DiscoveryInfo{
		OK:        true,
		App:       "MonitorBox Lite",
		MachineID: machID,
		Hostname:  s.hostname,
		Version:   s.version,
		Port:      port,
		URLs:      urls,
		PairReady: s.isAutoPairAllowed(),
	}
}

func (s *Server) collectCandidateURLs(port string) []string {
	seen := make(map[string]bool)
	out := make([]string, 0, 4)
	add := func(ip string) {
		if ip == "" {
			return
		}
		u := fmt.Sprintf("http://%s:%s", ip, port)
		if !seen[u] {
			seen[u] = true
			out = append(out, u)
		}
	}
	// Put LAN IPs first for ultra-fast local Wi-Fi connection, followed by Tailscale IP for anywhere failover
	for _, ip := range DetectAllLanIPs() {
		add(ip)
	}
	add(DetectTailscaleIP())
	return out
}

// StartUDPDiscovery listens for UDP broadcast probes from Android phones on the same Wi-Fi network.
// Uses a dedicated UDP port (TCP port + 1, e.g. 5354, plus 53535) so it never conflicts with Windows mDNS UDP 5353!
func (s *Server) StartUDPDiscovery(ctx context.Context) {
	s.cfgMu.RLock()
	port := extractPort(s.cfg.Listen)
	s.cfgMu.RUnlock()

	udpPorts := []string{"53535"}
	if port != "5353" && port != "53535" {
		udpPorts = append(udpPorts, port)
	}

	for _, up := range udpPorts {
		go s.serveUDPPort(ctx, up)
	}
}

func (s *Server) serveUDPPort(ctx context.Context, udpPort string) {
	addr, err := net.ResolveUDPAddr("udp4", ":"+udpPort)
	if err != nil {
		return
	}
	conn, err := net.ListenUDP("udp4", addr)
	if err != nil {
		return
	}
	go func() {
		<-ctx.Done()
		_ = conn.Close()
	}()

	buf := make([]byte, 512)
	for {
		n, remote, err := conn.ReadFromUDP(buf)
		if err != nil {
			return
		}
		msg := strings.TrimSpace(string(buf[:n]))
		if !strings.HasPrefix(msg, udpDiscoverMagic) {
			continue
		}
		resp, err := json.Marshal(s.buildDiscoveryInfo())
		if err == nil {
			_ = conn.SetWriteDeadline(time.Now().Add(1 * time.Second))
			_, _ = conn.WriteToUDP(resp, remote)
		}
	}
}

func (s *Server) handleDiscover(w http.ResponseWriter, _ *http.Request) {
	writeJSON(w, http.StatusOK, s.buildDiscoveryInfo())
}

// handlePairClaim allows 1-tap Wi-Fi / Tailscale pairing from a private LAN or Tailscale IP when auto-pair is active.
func (s *Server) handlePairClaim(w http.ResponseWriter, r *http.Request) {
	if !isPrivateOrTailscaleRemote(r.RemoteAddr) {
		writeJSON(w, http.StatusForbidden, map[string]string{"error": "pairing only allowed over local Wi-Fi or Tailscale"})
		return
	}
	if !s.isAutoPairAllowed() {
		writeJSON(w, http.StatusForbidden, map[string]string{"error": "Ghép nối nhanh đang tắt trên PC — hãy mở ứng dụng MonitorBox Lite trên Windows"})
		return
	}

	s.cfgMu.RLock()
	token := s.cfg.APIToken
	port := extractPort(s.cfg.Listen)
	machID := s.cfg.MachineID
	s.cfgMu.RUnlock()

	writeJSON(w, http.StatusOK, map[string]any{
		"ok":        true,
		"machineId": machID,
		"hostname":  s.hostname,
		"version":   s.version,
		"token":     token,
		"urls":      s.collectCandidateURLs(port),
	})
}

func isPrivateOrTailscaleRemote(remoteAddr string) bool {
	host, _, err := net.SplitHostPort(remoteAddr)
	if err != nil {
		host = remoteAddr
	}
	ip := net.ParseIP(strings.Trim(host, "[]"))
	if ip == nil {
		return false
	}
	if ip.IsLoopback() || ip.IsPrivate() {
		return true
	}
	_, tsNet, _ := net.ParseCIDR("100.64.0.0/10")
	if ip4 := ip.To4(); ip4 != nil && tsNet.Contains(ip4) {
		return true
	}
	return false
}

func DetectAllLanIPs() []string {
	_, tsNet, _ := net.ParseCIDR("100.64.0.0/10")
	ifaces, err := net.Interfaces()
	if err != nil {
		return nil
	}
	var out []string
	seen := make(map[string]bool)
	for _, iface := range ifaces {
		if iface.Flags&net.FlagUp == 0 || iface.Flags&net.FlagLoopback != 0 {
			continue
		}
		lower := strings.ToLower(iface.Name)
		// Skip virtual Hyper-V / WSL / Docker switches so real Wi-Fi/Ethernet comes first
		if strings.Contains(lower, "vethernet") || strings.Contains(lower, "wsl") || strings.Contains(lower, "docker") {
			continue
		}
		addrs, err := iface.Addrs()
		if err != nil {
			continue
		}
		for _, a := range addrs {
			ip := extractIPv4(a)
			if ip != nil && !ip.IsLoopback() && !tsNet.Contains(ip) && ip.IsPrivate() {
				s := ip.String()
				if !seen[s] {
					seen[s] = true
					out = append(out, s)
				}
			}
		}
	}
	return out
}
