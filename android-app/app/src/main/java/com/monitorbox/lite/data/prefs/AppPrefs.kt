package com.monitorbox.lite.data.prefs

import android.content.Context
import com.monitorbox.lite.data.model.MediaSourceMode
import com.monitorbox.lite.data.model.WeatherCity

class AppPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("monitorbox_lite_prefs", Context.MODE_PRIVATE)

    var agentUrl: String
        get() = prefs.getString("agent_url", "") ?: ""
        set(value) {
            val clean = value.trim().trimEnd('/')
            prefs.edit().putString("agent_url", clean).apply()
        }

    var agentUrls: List<String>
        get() {
            val raw = prefs.getString("agent_urls", "") ?: ""
            val list = raw.split('\n').map { it.trim().trimEnd('/') }.filter { it.isNotBlank() }.distinct()
            if (list.isNotEmpty()) return list
            val single = agentUrl
            return if (single.isNotBlank()) listOf(single) else emptyList()
        }
        set(values) {
            val cleaned = values.map { it.trim().trimEnd('/') }.filter { it.isNotBlank() }.distinct()
            prefs.edit()
                .putString("agent_urls", cleaned.joinToString("\n"))
                .putString("agent_url", cleaned.firstOrNull() ?: "")
                .apply()
        }

    var apiToken: String
        get() = prefs.getString("api_token", "") ?: ""
        set(value) = prefs.edit().putString("api_token", value.trim()).apply()

    var machineId: String
        get() = prefs.getString("machine_id", "") ?: ""
        set(value) = prefs.edit().putString("machine_id", value.trim()).apply()

    var mediaSourceMode: MediaSourceMode
        get() {
            val raw = prefs.getString("media_source_mode", MediaSourceMode.AUTO.name)
            return runCatching { MediaSourceMode.valueOf(raw ?: MediaSourceMode.AUTO.name) }
                .getOrDefault(MediaSourceMode.AUTO)
        }
        set(value) = prefs.edit().putString("media_source_mode", value.name).apply()

    var weatherCity: WeatherCity
        get() = WeatherCity(
            name = prefs.getString("weather_city_name", "Hà Nội") ?: "Hà Nội",
            admin1 = prefs.getString("weather_city_admin1", "") ?: "",
            country = prefs.getString("weather_city_country", "Việt Nam") ?: "Việt Nam",
            latitude = java.lang.Double.longBitsToDouble(
                prefs.getLong("weather_city_lat", java.lang.Double.doubleToRawLongBits(21.0285))
            ),
            longitude = java.lang.Double.longBitsToDouble(
                prefs.getLong("weather_city_lon", java.lang.Double.doubleToRawLongBits(105.8542))
            )
        )
        set(city) {
            prefs.edit()
                .putString("weather_city_name", city.name)
                .putString("weather_city_admin1", city.admin1)
                .putString("weather_city_country", city.country)
                .putLong("weather_city_lat", java.lang.Double.doubleToRawLongBits(city.latitude))
                .putLong("weather_city_lon", java.lang.Double.doubleToRawLongBits(city.longitude))
                .apply()
        }
}
