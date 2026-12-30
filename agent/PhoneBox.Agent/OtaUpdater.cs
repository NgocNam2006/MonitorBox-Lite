using System.Diagnostics;
using System.Net;
using System.Text.Json;

namespace PhoneBox.Agent;

/// <summary>
/// Direct in-app GitHub Releases OTA updater for Windows PC (no browser redirect):
/// checks latest release on NgocNam2006/MonitorBox-Lite, returns Markdown release notes,
/// downloads the new .exe directly, and performs a clean self-replace & relaunch.
/// </summary>
public static class OtaUpdater
{
    private const string Repo = "NgocNam2006/MonitorBox-Lite";

    private static readonly HttpClient Http = new(new SocketsHttpHandler
    {
        AutomaticDecompression = DecompressionMethods.GZip | DecompressionMethods.Deflate,
        ConnectTimeout = TimeSpan.FromSeconds(10),
    })
    {
        Timeout = TimeSpan.FromSeconds(90),
    };

    static OtaUpdater()
    {
        Http.DefaultRequestHeaders.TryAddWithoutValidation("User-Agent", $"MonitorBox-Lite-Windows/{AppPaths.Version}");
        Http.DefaultRequestHeaders.TryAddWithoutValidation("Accept", "application/vnd.github+json");
    }

    public static async Task<object> CheckAsync(CancellationToken ct)
    {
        using var resp = await Http.GetAsync($"https://api.github.com/repos/{Repo}/releases/latest", ct);
        if (!resp.IsSuccessStatusCode)
            throw new Exception($"GitHub API HTTP {(int)resp.StatusCode}");

        using var doc = JsonDocument.Parse(await resp.Content.ReadAsStringAsync(ct));
        var root = doc.RootElement;
        var tag = root.TryGetProperty("tag_name", out var tEl) ? (tEl.GetString() ?? "").Trim() : "";
        var title = root.TryGetProperty("name", out var nEl) ? (nEl.GetString() ?? tag) : tag;
        var notes = root.TryGetProperty("body", out var bEl) ? (bEl.GetString() ?? "") : "";
        var publishedAt = root.TryGetProperty("published_at", out var pEl) ? (pEl.GetString() ?? "") : "";

        var exeUrl = "";
        if (root.TryGetProperty("assets", out var assets) && assets.ValueKind == JsonValueKind.Array)
        {
            foreach (var a in assets.EnumerateArray())
            {
                var name = a.TryGetProperty("name", out var an) ? (an.GetString() ?? "").ToLowerInvariant() : "";
                if (name.EndsWith(".exe"))
                {
                    exeUrl = a.TryGetProperty("browser_download_url", out var u) ? (u.GetString() ?? "") : "";
                    break;
                }
            }
        }

        var cur = AppPaths.Version.TrimStart('v', 'V');
        var latest = tag.TrimStart('v', 'V');
        var hasUpdate = !string.IsNullOrWhiteSpace(latest) && CompareSemver(latest, cur) > 0;

        return new
        {
            currentVersion = "v" + cur,
            latestVersion = string.IsNullOrWhiteSpace(latest) ? tag : "v" + latest,
            hasUpdate,
            title,
            notesMarkdown = notes,
            exeUrl,
            publishedAt,
        };
    }

    public static async Task<(bool ok, string message)> DownloadAndApplyAsync(string exeUrl, IHostApplicationLifetime life, CancellationToken ct)
    {
        if (!OperatingSystem.IsWindows())
            return (false, "Cập nhật tự động .exe chỉ hỗ trợ trên Windows.");
        if (string.IsNullOrWhiteSpace(exeUrl) || !exeUrl.StartsWith("https://github.com/", StringComparison.OrdinalIgnoreCase))
            return (false, "Đường dẫn tải cập nhật không hợp lệ.");

        var currentExe = Environment.ProcessPath;
        if (string.IsNullOrWhiteSpace(currentExe) || !File.Exists(currentExe))
            return (false, "Không xác định được đường dẫn file ứng dụng hiện tại.");

        var newExe = currentExe + ".new";
        using (var resp = await Http.GetAsync(exeUrl, HttpCompletionOption.ResponseHeadersRead, ct))
        {
            if (!resp.IsSuccessStatusCode)
                return (false, $"Tải bản cập nhật thất bại (HTTP {(int)resp.StatusCode}).");
            await using var src = await resp.Content.ReadAsStreamAsync(ct);
            await using var dst = File.Create(newExe);
            await src.CopyToAsync(dst, ct);
        }

        var batPath = Path.Combine(Path.GetTempPath(), "monitorbox-ota-swap.bat");
        var pid = Environment.ProcessId;
        var bat =
            "@echo off\r\n" +
            $"set PID={pid}\r\n" +
            ":wait\r\n" +
            "tasklist /FI \"PID eq %PID%\" 2>NUL | find /I \"%PID%\" >NUL\r\n" +
            "if not errorlevel 1 (\r\n" +
            "  timeout /t 1 /nobreak >NUL\r\n" +
            "  goto wait\r\n" +
            ")\r\n" +
            $"move /Y \"{newExe}\" \"{currentExe}\" >NUL 2>&1\r\n" +
            $"start \"\" \"{currentExe}\"\r\n" +
            "del \"%~f0\"\r\n";
        await File.WriteAllTextAsync(batPath, bat, ct);

        Process.Start(new ProcessStartInfo
        {
            FileName = "cmd.exe",
            Arguments = $"/C \"{batPath}\"",
            CreateNoWindow = true,
            UseShellExecute = false,
            WindowStyle = ProcessWindowStyle.Hidden,
        });

        _ = Task.Run(async () =>
        {
            await Task.Delay(600);
            life.StopApplication();
        });

        return (true, "Đã tải xong bản cập nhật! Ứng dụng đang tự thay thế và khởi động lại...");
    }

    private static int CompareSemver(string a, string b)
    {
        var pa = a.Split('.').Select(ParsePart).ToArray();
        var pb = b.Split('.').Select(ParsePart).ToArray();
        var n = Math.Max(pa.Length, pb.Length);
        for (int i = 0; i < n; i++)
        {
            var va = i < pa.Length ? pa[i] : 0;
            var vb = i < pb.Length ? pb[i] : 0;
            if (va != vb) return va.CompareTo(vb);
        }
        return 0;
    }

    private static int ParsePart(string s)
    {
        var digits = new string(s.TakeWhile(char.IsDigit).ToArray());
        return int.TryParse(digits, out var v) ? v : 0;
    }
}
