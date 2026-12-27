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
    PHONE("Điện thoại")
}

data class PcMetrics(
    val cpuPercent: Double = 0.0,
    val ramUsedGb: Double = 0.0,
    val ramTotalGb: Double = 0.0,
    val ramPercent: Double = 0.0,
    val gpuPercent: Double = 0.0,
    val gpuTempC: Double = 0.0,
    val gpuName: String = "",
    val diskUsedPercent: Double = 0.0,
    val diskFreeGb: Double = 0.0,
    val netDownMbps: Double = 0.0,
    val netUpMbps: Double = 0.0
)

data class MediaInfo(
    val title: String = "",
    val artist: String = "",
    val appName: String = "",
    val isPlaying: Boolean = false,
    val source: String = "pc", // "pc" or "phone"
    val artwork: Bitmap? = null
) {
    val hasContent: Boolean get() = title.isNotBlank() || artist.isNotBlank()
}

data class DeckAction(
    val id: String,
    val label: String,
    val icon: String,
    val color: String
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
