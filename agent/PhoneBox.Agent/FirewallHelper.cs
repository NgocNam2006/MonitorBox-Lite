using System.ComponentModel;
using System.Diagnostics;
using System.Text;

namespace PhoneBox.Agent;

/// <summary>
/// Windows Firewall helper using pure CMD (<c>.bat</c> + <c>netsh advfirewall</c>),
/// with zero PowerShell dependency and native Windows <c>ShellExecuteEx</c> UAC elevation.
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

    public static string ManualCmdCommand(int localPort, int lanPort) =>
        $"netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow TCP {localPort}\" dir=in action=allow protocol=TCP localport={localPort} enable=yes profile=any && " +
        $"netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow TCP {lanPort}\" dir=in action=allow protocol=TCP localport={lanPort} enable=yes profile=any && " +
        $"netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow UDP {lanPort}\" dir=in action=allow protocol=UDP localport={lanPort} enable=yes profile=any && " +
        $"netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow UDP 53535\" dir=in action=allow protocol=UDP localport=53535 enable=yes profile=any";

    public static (bool ok, bool firewallAllowed, string message) FixWindowsFirewall(int localPort, int lanPort)
    {
        if (!OperatingSystem.IsWindows())
            return (true, true, "Chỉ cần mở Windows Firewall trên Windows.");

        var id = Guid.NewGuid().ToString("N");
        var tempBat = Path.Combine(Path.GetTempPath(), $"monitorbox-fw-{id}.bat");
        var tempLog = Path.Combine(Path.GetTempPath(), $"monitorbox-fw-{id}.log");
        try
        {
            var exe = (Environment.ProcessPath ?? "").Replace("\"", "");
            var exeBat = exe.Replace("%", "%%");
            var logBat = tempLog.Replace("%", "%%");

            var sb = new StringBuilder();
            sb.AppendLine("@echo off");
            sb.AppendLine("chcp 65001 >nul 2>&1");
            sb.AppendLine($"(\r\n  echo === MonitorBox Lite Firewall Setup ===");

            if (!string.IsNullOrWhiteSpace(exeBat))
            {
                sb.AppendLine($"  netsh advfirewall firewall delete rule name=all program=\"{exeBat}\"");
            }
            sb.AppendLine("  netsh advfirewall firewall delete rule name=\"MonitorBox Lite Allow App\"");
            sb.AppendLine($"  netsh advfirewall firewall delete rule name=\"MonitorBox Lite Allow TCP {localPort}\"");
            sb.AppendLine($"  netsh advfirewall firewall delete rule name=\"MonitorBox Lite Allow TCP {lanPort}\"");
            sb.AppendLine($"  netsh advfirewall firewall delete rule name=\"MonitorBox Lite Allow UDP {lanPort}\"");
            sb.AppendLine("  netsh advfirewall firewall delete rule name=\"MonitorBox Lite Allow UDP 53535\"");

            if (!string.IsNullOrWhiteSpace(exeBat))
            {
                sb.AppendLine($"  netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow App\" dir=in action=allow program=\"{exeBat}\" enable=yes profile=any");
            }
            sb.AppendLine($"  netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow TCP {localPort}\" dir=in action=allow protocol=TCP localport={localPort} enable=yes profile=any");
            sb.AppendLine($"  netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow TCP {lanPort}\" dir=in action=allow protocol=TCP localport={lanPort} enable=yes profile=any");
            sb.AppendLine($"  netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow UDP {lanPort}\" dir=in action=allow protocol=UDP localport={lanPort} enable=yes profile=any");
            sb.AppendLine("  netsh advfirewall firewall add rule name=\"MonitorBox Lite Allow UDP 53535\" dir=in action=allow protocol=UDP localport=53535 enable=yes profile=any");
            sb.AppendLine($") > \"{logBat}\" 2>&1");
            sb.AppendLine("exit /b 0");

            File.WriteAllText(tempBat, sb.ToString(), new UTF8Encoding(false));

            // Launch the .bat directly via ShellExecuteEx ("runas") so Windows handles quoting cleanly for all paths!
            var psi = new ProcessStartInfo
            {
                FileName = tempBat,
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
            if (allowed)
            {
                return (true, true, $"Đã mở thông Windows Firewall qua CMD (TCP {localPort}/{lanPort}, UDP 53535) cho Wi-Fi & Tailscale!");
            }

            var detail = "";
            if (File.Exists(tempLog))
            {
                var lines = File.ReadAllLines(tempLog)
                    .Select(l => l.Trim())
                    .Where(l => l.Length > 0 && !l.StartsWith("===") && !l.Equals("Ok.", StringComparison.OrdinalIgnoreCase))
                    .ToArray();
                if (lines.Length > 0) detail = " (" + lines[^1] + ")";
            }
            return (false, false, $"Mở Firewall chưa xác nhận được rule (mã thoát {proc.ExitCode}){detail}. Bạn có thể bấm 'Copy lệnh CMD' và dán vào Command Prompt (Admin).");
        }
        catch (Win32Exception wex) when (wex.NativeErrorCode == 1223)
        {
            return (false, IsFirewallAllowed(lanPort), "Bạn đã bấm Cancel (Không) ở hộp thoại cấp quyền Windows (UAC).");
        }
        catch (Exception ex)
        {
            return (false, IsFirewallAllowed(lanPort), "Lỗi mở Firewall qua CMD: " + ex.Message);
        }
        finally
        {
            try { if (File.Exists(tempBat)) File.Delete(tempBat); } catch { }
            try { if (File.Exists(tempLog)) File.Delete(tempLog); } catch { }
        }
    }
}
