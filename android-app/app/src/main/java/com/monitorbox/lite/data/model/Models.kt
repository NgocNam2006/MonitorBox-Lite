package com.monitorbox.lite.data.model

import android.graphics.Bitmap

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

enum class MediaSourceMode(val label: String) {
    AUTO("Auto"),
    PC("PC"),
    PHONE("ĐT")
}

data class ProcInfo(
    val name: String,
    val cpu: Double,
    val memMb: Double
)

data class DeviceBattery(
    val id: String,
    val name: String,
    val level: Int,
    val kind: String,
    val charging: Boolean = false
)

data class BatterySnapshot(
    val hasLaptop: Boolean = false,
    val laptopLevel: Int = -1,
    val laptopCharging: Boolean = false,
    val laptopPlugged: Boolean = false,
    val devices: List<DeviceBattery> = emptyList()
)

data class DiskInfo(
    val mount: String,
    val usedGb: Double,
    val totalGb: Double,
    val freeGb: Double,
    val usedPercent: Double
)

data class NoteItem(
    val id: String,
    val text: String,
    val done: Boolean
)

data class PcMetrics(
    val cpuName: String = "",
    val cpuPercent: Double = 0.0,
    val cpuTempC: Double = 0.0,
    val cpuFreqGhz: Double = 0.0,
    val cpuMaxFreqGhz: Double = 0.0,
    val ramUsedGb: Double = 0.0,
    val ramTotalGb: Double = 0.0,
    val ramPercent: Double = 0.0,
    val gpuPercent: Double = 0.0,
    val gpuTempC: Double = 0.0,
    val gpuFreqGhz: Double = 0.0,
    val gpuMaxFreqGhz: Double = 0.0,
    val gpuVramUsedGb: Double = 0.0,
    val gpuVramTotalGb: Double = 0.0,
    val gpuVramPercent: Double = 0.0,
    val gpuName: String = "",
    val diskUsedPercent: Double = 0.0,
    val diskFreeGb: Double = 0.0,
    val netDownMbps: Double = 0.0,
    val netUpMbps: Double = 0.0,
    val pingMs: Double = -1.0,
    val pingGoogleMs: Double = -1.0,
    val lanIp: String = "",
    val tailscaleIp: String = "",
    val uptimeSec: Long = 0,
    val disks: List<DiskInfo> = emptyList(),
    val batteries: BatterySnapshot = BatterySnapshot(),
    val topProcs: List<ProcInfo> = emptyList()
)

data class MediaInfo(
    val title: String = "",
    val artist: String = "",
    val appName: String = "",
    val isPlaying: Boolean = false,
    val source: String = "pc", // "pc" or "phone"
    val artwork: Bitmap? = null,
    val volume: Int = -1,
    val muted: Boolean = false,
    val positionSec: Long = 0L,
    val durationSec: Long = 0L
) {
    val hasContent: Boolean get() = title.isNotBlank() || artist.isNotBlank()
}

data class AudioSpectrum(
    val bands: List<Float> = emptyList(),
    val bass: Float = 0f,
    val peak: Float = 0f,
    val volume: Int = -1,
    val muted: Boolean = false,
    val deviceName: String = "",
    val active: Boolean = false
)

data class DeckAction(
    val id: String,
    val label: String,
    val icon: String = "⚡",
    val color: String = "#2dd4bf"
)

data class WidgetItem(
    val id: String,
    val type: String,
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
    val options: Map<String, String> = emptyMap()
) {
    fun optString(key: String, default: String = ""): String = options[key]?.takeIf { it.isNotBlank() } ?: default
    fun optBool(key: String, default: Boolean = true): Boolean =
        options[key]?.let { it.equals("true", true) || it == "1" } ?: default
    fun optInt(key: String, default: Int = 3): Int = options[key]?.toDoubleOrNull()?.toInt() ?: default
}

data class PageLayout(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val isHome: Boolean = false,
    val widgets: List<WidgetItem> = emptyList()
)

data class AppearanceConfig(
    val theme: String = "oled",
    val accentColor: String = "#2dd4bf",
    val cornerRadius: Int = 20,
    val widgetSpacing: Int = 10,
    val bgOpacity: Int = 85,
    val visualizerEnabled: Boolean = true,
    val visualizerColorMode: String = "rgb", // rgb | custom
    val visualizerColor: String = "#2dd4bf",
    val widgetEffects: Boolean = true,
    val wallpaperUrl: String = "",
    val wallpaperDim: Int = 45,
    val pageTransition: String = "slide", // slide | fade | zoom
    val alertGlow: Boolean = true
)

data class DeviceConfig(
    val nightMode: Boolean = false,
    val autoNightSchedule: Boolean = false,
    val nightStart: String = "23:00",
    val nightEnd: String = "06:30",
    val nightDimPercent: Int = 55,
    val oledProtection: Boolean = false,
    val autoRotatePages: Boolean = false,
    val rotateEverySec: Int = 15,
    val backHomeSec: Int = 0
)

data class AppAudioSession(
    val pid: Int,
    val name: String,
    val volume: Int,
    val muted: Boolean = false
)

data class MarketSnapshot(
    val btcUsd: Double = 0.0,
    val btcChange: Double = 0.0,
    val ethUsd: Double = 0.0,
    val ethChange: Double = 0.0,
    val usdVnd: Double = 0.0,
    val goldUsdOz: Double = 0.0,
    val goldVndLuong: Double = 0.0,
    val updatedAt: String = ""
)

data class ExtDisplayConfig(
    val enabled: Boolean = false,
    val monitorIndex: Int = -1,
    val fps: Int = 60,
    val quality: Int = 72,
    val maxWidth: Int = 1280,
    val touchEnabled: Boolean = true
)

data class WebhookNotification(
    val id: String,
    val title: String,
    val message: String,
    val level: String = "info",
    val durationSec: Int = 8,
    val createdAt: Long = System.currentTimeMillis()
)

data class PushValue(
    val key: String,
    val label: String,
    val value: String,
    val color: String = "#38bdf8",
    val updatedAt: Long = System.currentTimeMillis()
)

data class WeatherCity(
    val name: String,
    val admin1: String = "",
    val country: String = "",
    val latitude: Double,
    val longitude: Double
) {
    val displayName: String
        get() = listOf(name, admin1, country)
            .filter { it.isNotBlank() }
            .distinct()
            .take(2)
            .joinToString(", ")
}

data class WeatherInfo(
    val city: WeatherCity,
    val tempC: Double,
    val feelsLikeC: Double,
    val humidity: Int,
    val windKmh: Double,
    val weatherCode: Int,
    val description: String,
    val tempMaxC: Double,
    val tempMinC: Double,
    val updatedAt: Long = System.currentTimeMillis()
)

fun minimalDefaultPage(): PageLayout = PageLayout(
    id = "home",
    name = "Home",
    enabled = true,
    isHome = true,
    widgets = listOf(
        WidgetItem("w-clock", "clock", 0, 0, 6, 4, mapOf("showSeconds" to "true", "showDate" to "true", "showWeather" to "true")),
        WidgetItem("w-media", "media", 6, 0, 6, 4, mapOf("source" to "auto", "showVolume" to "true")),
        WidgetItem("w-cpu", "stat", 0, 4, 3, 2, mapOf("metric" to "cpu", "label" to "CPU", "color" to "#2dd4bf")),
        WidgetItem("w-gpu", "stat", 3, 4, 3, 2, mapOf("metric" to "gpu", "label" to "GPU", "color" to "#84cc16")),
        WidgetItem("w-ram", "stat", 6, 4, 3, 2, mapOf("metric" to "ram", "label" to "RAM", "color" to "#a78bfa")),
        WidgetItem("w-net", "stat", 9, 4, 3, 2, mapOf("metric" to "net", "label" to "Mạng", "color" to "#f59e0b"))
    )
)
