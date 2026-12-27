package com.monitorbox.lite.data.weather

import com.monitorbox.lite.data.model.WeatherCity
import com.monitorbox.lite.data.model.WeatherInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class WeatherRepository {
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun searchCities(query: String): List<WeatherCity> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()

        val encoded = URLEncoder.encode(q, "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=8&language=vi&format=json"
        val req = Request.Builder().url(url).get().build()

        runCatching {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string() ?: return@use emptyList()
                val results = JSONObject(body).optJSONArray("results") ?: return@use emptyList()
                (0 until results.length()).mapNotNull { i ->
                    val o = results.optJSONObject(i) ?: return@mapNotNull null
                    WeatherCity(
                        name = o.optString("name"),
                        admin1 = o.optString("admin1"),
                        country = o.optString("country"),
                        latitude = o.optDouble("latitude"),
                        longitude = o.optDouble("longitude")
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchWeather(city: WeatherCity): WeatherInfo? = withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${city.latitude}&longitude=${city.longitude}" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
            "&daily=temperature_2m_max,temperature_2m_min" +
            "&timezone=auto&forecast_days=1"
        val req = Request.Builder().url(url).get().build()

        runCatching {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                val root = JSONObject(body)
                val current = root.optJSONObject("current") ?: return@use null
                val daily = root.optJSONObject("daily")
                val code = current.optInt("weather_code", 0)
                val maxArr = daily?.optJSONArray("temperature_2m_max")
                val minArr = daily?.optJSONArray("temperature_2m_min")

                WeatherInfo(
                    city = city,
                    tempC = current.optDouble("temperature_2m", 0.0),
                    feelsLikeC = current.optDouble("apparent_temperature", 0.0),
                    humidity = current.optInt("relative_humidity_2m", 0),
                    windKmh = current.optDouble("wind_speed_10m", 0.0),
                    weatherCode = code,
                    description = describeWmoCode(code),
                    tempMaxC = maxArr?.optDouble(0, 0.0) ?: 0.0,
                    tempMinC = minArr?.optDouble(0, 0.0) ?: 0.0
                )
            }
        }.getOrNull()
    }

    companion object {
        fun describeWmoCode(code: Int): String = when (code) {
            0 -> "Trời quang"
            1 -> "Ít mây"
            2 -> "Có mây"
            3 -> "Nhiều mây"
            45, 48 -> "Sương mù"
            51, 53, 55 -> "Mưa phùn"
            61, 63, 65 -> "Mưa"
            66, 67 -> "Mưa lạnh"
            71, 73, 75, 77 -> "Tuyết rơi"
            80, 81, 82 -> "Mưa rào"
            95, 96, 99 -> "Giông bão"
            else -> "Thời tiết"
        }
    }
}
