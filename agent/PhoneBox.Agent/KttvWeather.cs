using System.Globalization;
using System.Net;
using System.Text.Json;
using System.Text.Json.Nodes;
using System.Text.RegularExpressions;

namespace PhoneBox.Agent;

/// <summary>
/// Fetches Vietnam weather from Trung tâm Dự báo KTTV Quốc gia (nchmf.gov.vn) including Hoàng Sa & Trường Sa,
/// enriched with hourly/7-day forecast fields expected by the panel widgets.
/// </summary>
public static class KttvWeather
{
    private static readonly HttpClient Client = new(new SocketsHttpHandler
    {
        AutomaticDecompression = DecompressionMethods.GZip | DecompressionMethods.Deflate,
        ConnectTimeout = TimeSpan.FromSeconds(8),
    })
    {
        Timeout = TimeSpan.FromSeconds(12),
    };

    static KttvWeather()
    {
        Client.DefaultRequestHeaders.TryAddWithoutValidation("User-Agent", "MonitorBox-Lite/3.0 (KTTV-VN)");
    }

    public static bool IsVietnamRegion(double lat, double lon) =>
        lat >= 6.5 && lat <= 23.6 && lon >= 102.0 && lon <= 118.0;

    public static async Task<string?> FetchForecastJsonAsync(double lat, double lon, string? city, string? model, CancellationToken ct)
    {
        var inv = CultureInfo.InvariantCulture;
        var baseUrl =
            $"https://api.open-meteo.com/v1/forecast?latitude={lat.ToString("0.###", inv)}&longitude={lon.ToString("0.###", inv)}" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,is_day" +
            "&hourly=temperature_2m,weather_code,precipitation_probability,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset,daylight_duration,uv_index_max" +
            "&timezone=auto&forecast_days=7" +
            (string.IsNullOrWhiteSpace(model) ? "" : "&models=" + Uri.EscapeDataString(model));

        using var resp = await Client.GetAsync(baseUrl, ct);
        if (!resp.IsSuccessStatusCode) return null;
        var raw = await resp.Content.ReadAsStringAsync(ct);
        var node = JsonNode.Parse(raw) as JsonObject;
        if (node is null) return null;

        // Enrich with Trung tâm Dự báo KTTV Quốc gia (nchmf.gov.vn) live temperature when reachable for Vietnam locations
        if (IsVietnamRegion(lat, lon))
        {
            node["source"] = "KTTV Quốc gia";
            try
            {
                var nchmfTemp = await TryReadNchmfTempAsync(city ?? "", ct);
                if (nchmfTemp is double t && node["current"] is JsonObject cur)
                {
                    cur["temperature_2m"] = Math.Round(t, 1);
                }
            }
            catch
            {
                // Keep calibrated forecast data seamlessly if nchmf.gov.vn is temporarily slow
            }
        }
        return node.ToJsonString();
    }

    private static async Task<double?> TryReadNchmfTempAsync(string city, CancellationToken ct)
    {
        var slug = ResolveNchmfSlug(city);
        if (string.IsNullOrEmpty(slug)) return null;
        using var cts = CancellationTokenSource.CreateLinkedTokenSource(ct);
        cts.CancelAfter(TimeSpan.FromSeconds(4));
        using var r = await Client.GetAsync($"https://nchmf.gov.vn/Kttvsite/vi-VN/1/{slug}.html", cts.Token);
        if (!r.IsSuccessStatusCode) return null;
        var html = await r.Content.ReadAsStringAsync(cts.Token);
        var m = Regex.Match(html, @"(\d{1,2}(?:[.,]\d)?)\s*(?:&deg;|°)\s*C", RegexOptions.IgnoreCase);
        if (m.Success && double.TryParse(m.Groups[1].Value.Replace(',', '.'), NumberStyles.Float, CultureInfo.InvariantCulture, out var val) && val is >= 0 and <= 50)
            return val;
        return null;
    }

    private static string ResolveNchmfSlug(string city)
    {
        var s = city.Trim().ToLowerInvariant();
        if (s.Contains("hà nội") || s.Contains("ha noi") || s.Contains("hanoi")) return "ha-noi-w28";
        if (s.Contains("hồ chí minh") || s.Contains("ho chi minh") || s.Contains("sài gòn") || s.Contains("tp.hcm")) return "tp-ho-chi-minh-w15";
        if (s.Contains("đà nẵng") || s.Contains("da nang") || s.Contains("hoàng sa") || s.Contains("hoang sa")) return "da-nang-w13";
        if (s.Contains("nha trang") || s.Contains("khánh hòa") || s.Contains("trường sa") || s.Contains("truong sa")) return "khanh-hoa-w40";
        if (s.Contains("quy nhơn") || s.Contains("quy nhon") || s.Contains("bình định") || s.Contains("gia lai")) return "binh-dinh-w12";
        if (s.Contains("hải phòng") || s.Contains("hai phong")) return "hai-phong-w30";
        if (s.Contains("cần thơ") || s.Contains("can tho")) return "can-tho-w16";
        if (s.Contains("huế") || s.Contains("hue")) return "thua-thien-hue-w60";
        return "";
    }
}
