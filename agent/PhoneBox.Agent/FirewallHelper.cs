using System.Diagnostics;
using System.Text;

namespace PhoneBox.Agent;

/// <summary>
/// Windows Firewall helper modeled directly after v2.5.1:
/// - Checks rule presence via fast native <c>netsh advfirewall firewall show rule</c> (cached 6s).
/// - Removes any Windows auto-created Block rules for MonitorBox/PhoneBox executables and adds
///   clean Inbound Allow rules via <c>netsh advfirewall</c> for App, TCP local/LAN ports, and UDP 53535
///   across all network profiles (Private, Public, Domain).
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

        var tempScript = Path.Combine(Path.GetTempPath(), $"monitorbox-fw-{Guid.NewGuid():N}.ps1");
        try
        {
            var exe = Environment.ProcessPath ?? "";
            var exePs = exe.Replace("'", "''");
            var exeNetsh = exe.Replace("\"", "");

            var sb = new StringBuilder();
            sb.AppendLine("$ErrorActionPreference = 'SilentlyContinue'");
            // Remove any Windows auto-created Block rules (which override port allow rules!)
            sb.AppendLine("Get-NetFirewallApplicationFilter | Where-Object { $_.Program -like '*MonitorBox*' -or $_.Program -like '*PhoneBox*' } | Get-NetFirewallRule | Where-Object { $_.Action -eq 'Block' } | Remove-NetFirewallRule");
            if (!string.IsNullOrWhiteSpace(exePs))
            {
                sb.AppendLine($"Get-NetFirewallApplicationFilter -Program '{exePs}' | Get-NetFirewallRule | Where-Object {{ $_.Action -eq 'Block' }} | Remove-NetFirewallRule");
            }
            sb.AppendLine("Get-NetFirewallRule | Where-Object { ($_.DisplayName -like '*MonitorBox*' -or $_.DisplayName -like '*PhoneBox*') -and $_.Action -eq 'Block' } | Remove-NetFirewallRule");

            // Delete old rules before re-creating cleanly (exact v2.5.1 netsh mechanism)
            sb.AppendLine("netsh advfirewall firewall delete rule name=\"MonitorBox Lite Allow App\" | Out-Null");
            sb.AppendLine($"netsh advfirewall firewall delete rule name=\"MonitorBox Lite Allow TCP {localPort}\" | Out-Null");
            sb.AppendLine($"netsh advfirewall firewall delete rule name=\"MonitorBox Lite Allow TCP {lanPort}\" | Out-Null");
            sb.AppendLine($"netsh advfirewall firewall delete rule name=\"MonitorBox Lite Allow UDP {lanPort}\" | Out-Null");
            sb.AppendLine("netsh advfirewall firewall delete rule name=\"MonitorBox Lite Allow UDP 53535\" | Out-Null");

            // Add clean Inbound Allow rules across all profiles (Private, Public, Domain / Tailscale)
            if (!string.IsNullOrWhiteSpace(exeNetsh))
            {
                sb.AppendLine($"netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow App\" dir=in action=allow program=\"{exeNetsh}\" enable=yes profile=any | Out-Null");
            }
            sb.AppendLine($"netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow TCP {localPort}\" dir=in action=allow protocol=TCP localport={localPort} enable=yes profile=any | Out-Null");
            sb.AppendLine($"netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow TCP {lanPort}\" dir=in action=allow protocol=TCP localport={lanPort} enable=yes profile=any | Out-Null");
            sb.AppendLine($"netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow UDP {lanPort}\" dir=in action=allow protocol=UDP localport={lanPort} enable=yes profile=any | Out-Null");
            sb.AppendLine("netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow UDP 53535\" dir=in action=allow protocol=UDP localport=53535 enable=yes profile=any | Out-Null");
            sb.AppendLine("exit 0");

            File.WriteAllText(tempScript, sb.ToString(), new UTF8Encoding(false));

            var psi = new ProcessStartInfo
            {
                FileName = "powershell.exe",
                Arguments = $"-NoProfile -NonInteractive -ExecutionPolicy Bypass -WindowStyle Hidden -File \"{tempScript}\"",
                UseShellExecute = true,
                Verb = "runas",
                WindowStyle = ProcessWindowStyle.Hidden,
            };
            using var proc = Process.Start(psi);
            if (proc is null)
                return (false, IsFirewallAllowed(lanPort), "Không khởi chạy được tiến trình cấp quyền Windows (UAC).");

            proc.WaitForExit(25_000);
            lock (CacheLock) { _cachedAt = DateTime.MinValue; }
            var allowed = IsFirewallAllowed(lanPort);
            var ok = proc.ExitCode == 0 && allowed;
            return ok
                ? (true, true, $"Đã xóa rule chặn và mở thông Windows Firewall (TCP {localPort}/{lanPort}, UDP 53535) cho Wi-Fi & Tailscale!")
                : (false, allowed, "Không mở được Firewall (bạn có thể đã bấm Cancel ở hộp thoại UAC).");
        }
        catch (Exception ex)
        {
            return (false, IsFirewallAllowed(lanPort), "Lỗi mở Firewall: " + ex.Message);
        }
        finally
        {
            try { if (File.Exists(tempScript)) File.Delete(tempScript); } catch { }
        }
    }
}
