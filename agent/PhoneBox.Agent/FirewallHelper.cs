using System.Diagnostics;

namespace PhoneBox.Agent;

public static class FirewallHelper
{
    public static (bool ok, string message) FixWindowsFirewall(int localPort, int lanPort)
    {
        if (!OperatingSystem.IsWindows())
            return (true, "Chỉ cần mở Windows Firewall trên Windows.");

        try
        {
            var exe = Environment.ProcessPath ?? "";
            var safeExe = exe.Replace("'", "''");
            var ps =
                $"$ErrorActionPreference='SilentlyContinue';" +
                $"Get-NetFirewallRule | Where-Object {{ $_.DisplayName -match 'MonitorBox|PhoneBox' -and $_.Action -eq 'Block' }} | Remove-NetFirewallRule;" +
                $"if ('{safeExe}' -ne '') {{ Get-NetFirewallApplicationFilter -Program '{safeExe}' | Get-NetFirewallRule | Where-Object {{ $_.Action -eq 'Block' }} | Remove-NetFirewallRule }};" +
                $"Remove-NetFirewallRule -DisplayName 'MonitorBox Lite Local ({localPort})';" +
                $"Remove-NetFirewallRule -DisplayName 'MonitorBox Lite WiFi/Tailscale ({lanPort})';" +
                $"New-NetFirewallRule -DisplayName 'MonitorBox Lite Local ({localPort})' -Direction Inbound -Protocol TCP -LocalPort {localPort} -Profile Any -Action Allow | Out-Null;" +
                $"New-NetFirewallRule -DisplayName 'MonitorBox Lite WiFi/Tailscale ({lanPort})' -Direction Inbound -Protocol TCP -LocalPort {lanPort} -Profile Any -Action Allow | Out-Null;" +
                $"Remove-NetFirewallRule -DisplayName 'MonitorBox Lite WiFi Discovery (53535)';" +
                $"New-NetFirewallRule -DisplayName 'MonitorBox Lite WiFi Discovery (53535)' -Direction Inbound -Protocol UDP -LocalPort 53535 -Profile Any -Action Allow | Out-Null;" +
                $"if ('{safeExe}' -ne '') {{ New-NetFirewallRule -DisplayName 'MonitorBox Lite App' -Direction Inbound -Program '{safeExe}' -Profile Any -Action Allow | Out-Null }}";

            var psi = new ProcessStartInfo
            {
                FileName = "powershell.exe",
                Arguments = $"-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -Command \"{ps.Replace("\"", "\\\"")}\"",
                UseShellExecute = true,
                Verb = "runas",
                WindowStyle = ProcessWindowStyle.Hidden,
            };
            using var proc = Process.Start(psi);
            proc?.WaitForExit(15000);
            var ok = proc is not null && proc.ExitCode == 0;
            return ok
                ? (true, $"Đã xóa rule chặn và mở thông Windows Firewall cho cổng {localPort} & {lanPort} (Wi-Fi + Tailscale)!")
                : (false, "Không mở được Firewall (bạn có thể đã bấm Cancel ở hộp thoại UAC).");
        }
        catch (Exception ex)
        {
            return (false, "Lỗi mở Firewall: " + ex.Message);
        }
    }
}
