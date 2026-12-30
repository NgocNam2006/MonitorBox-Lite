using System.Diagnostics;
using System.Text;

namespace PhoneBox.Agent;

/// <summary>
/// Windows Firewall helper modeled after v2.5.1 using pure CMD (<c>cmd.exe</c> + <c>netsh advfirewall</c>),
/// so it works reliably on ALL Windows machines — even systems without PowerShell or with PowerShell restricted.
/// </summary>
public static class FirewallHelper
{
    private static readonly object CacheLock = new();
    private static int _cachedPort;
    private static bool _cachedAllowed;
    private static DateTime _cachedAt = DateTime.MinValue;

    public static bool IsFirewallAllowed(int lanPort)
    {
        if (!OperatingSystem.IsWindows()) return true;
        lock (CacheLock)
        {
            if (lanPort == _cachedPort && (DateTime.UtcNow - _cachedAt).TotalSeconds < 6)
                return _cachedAllowed;
        }

        var ruleName = $"MonitorBox Lite Allow TCP {lanPort}";
        var ok = false;
        try
        {
            var psi = new ProcessStartInfo
            {
                FileName = "netsh",
                Arguments = $"advfirewall firewall show rule name=\"{ruleName}\"",
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true,
            };
            using var proc = Process.Start(psi);
            if (proc is not null)
            {
                proc.WaitForExit(4000);
                ok = proc.ExitCode == 0;
            }
        }
        catch
        {
            ok = false;
        }

        lock (CacheLock)
        {
            _cachedPort = lanPort;
            _cachedAllowed = ok;
            _cachedAt = DateTime.UtcNow;
        }
        return ok;
    }

    public static (bool ok, bool firewallAllowed, string message) FixWindowsFirewall(int localPort, int lanPort)
    {
        if (!OperatingSystem.IsWindows())
            return (true, true, "Chỉ cần mở Windows Firewall trên Windows.");

        var tempBat = Path.Combine(Path.GetTempPath(), $"monitorbox-fw-{Guid.NewGuid():N}.bat");
        try
        {
            var exe = (Environment.ProcessPath ?? "").Replace("\"", "");
            // Escape '%' for batch files so paths containing '%' are preserved literally
            var exeBat = exe.Replace("%", "%%");

            var sb = new StringBuilder();
            sb.AppendLine("@echo off");
            sb.AppendLine("chcp 65001 >nul 2>&1");

            // Remove any existing Windows auto-created Block/old rules for this exact executable (pure netsh, no PowerShell needed)
            if (!string.IsNullOrWhiteSpace(exeBat))
            {
                sb.AppendLine($"netsh advfirewall firewall delete rule name=all program=\"{exeBat}\" >nul 2>&1");
            }

            // Delete previous MonitorBox Lite rules cleanly before re-adding
            sb.AppendLine("netsh advfirewall firewall delete rule name=\"MonitorBox Lite Allow App\" >nul 2>&1");
            sb.AppendLine($"netsh advfirewall firewall delete rule name=\"MonitorBox Lite Allow TCP {localPort}\" >nul 2>&1");
            sb.AppendLine($"netsh advfirewall firewall delete rule name=\"MonitorBox Lite Allow TCP {lanPort}\" >nul 2>&1");
            sb.AppendLine($"netsh advfirewall firewall delete rule name=\"MonitorBox Lite Allow UDP {lanPort}\" >nul 2>&1");
            sb.AppendLine("netsh advfirewall firewall delete rule name=\"MonitorBox Lite Allow UDP 53535\" >nul 2>&1");

            // Add full Inbound Allow rules across all network profiles (Private, Public, Domain / Tailscale)
            if (!string.IsNullOrWhiteSpace(exeBat))
            {
                sb.AppendLine($"netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow App\" dir=in action=allow program=\"{exeBat}\" enable=yes profile=any >nul 2>&1");
            }
            sb.AppendLine($"netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow TCP {localPort}\" dir=in action=allow protocol=TCP localport={localPort} enable=yes profile=any >nul 2>&1");
            sb.AppendLine($"netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow TCP {lanPort}\" dir=in action=allow protocol=TCP localport={lanPort} enable=yes profile=any >nul 2>&1");
            sb.AppendLine($"netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow UDP {lanPort}\" dir=in action=allow protocol=UDP localport={lanPort} enable=yes profile=any >nul 2>&1");
            sb.AppendLine("netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow UDP 53535\" dir=in action=allow protocol=UDP localport=53535 enable=yes profile=any >nul 2>&1");
            sb.AppendLine("exit /b 0");

            File.WriteAllText(tempBat, sb.ToString(), new UTF8Encoding(false));

            var psi = new ProcessStartInfo
            {
                FileName = "cmd.exe",
                Arguments = $"/c \"\"{tempBat}\"\"",
                UseShellExecute = true,
                Verb = "runas",
                WindowStyle = ProcessWindowStyle.Hidden,
            };
            using var proc = Process.Start(psi);
            if (proc is null)
                return (false, IsFirewallAllowed(lanPort), "Không khởi chạy được CMD cấp quyền Windows (UAC).");

            proc.WaitForExit(20_000);
            lock (CacheLock) { _cachedAt = DateTime.MinValue; }
            var allowed = IsFirewallAllowed(lanPort);
            var ok = proc.ExitCode == 0 && allowed;
            return ok
                ? (true, true, $"Đã mở thông Windows Firewall qua CMD (TCP {localPort}/{lanPort}, UDP 53535) cho Wi-Fi & Tailscale!")
                : (false, allowed, "Không mở được Firewall (bạn có thể đã bấm Cancel ở hộp thoại UAC).");
        }
        catch (Exception ex)
        {
            return (false, IsFirewallAllowed(lanPort), "Lỗi mở Firewall qua CMD: " + ex.Message);
        }
        finally
        {
            try { if (File.Exists(tempBat)) File.Delete(tempBat); } catch { }
        }
    }
}
