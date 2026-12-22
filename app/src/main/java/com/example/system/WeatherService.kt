package com.example.system

import android.util.Log
import com.example.data.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private const val TAG = "WeatherService"

class WeatherService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun fetchWeatherForCity(cityQuery: String): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        val cleanCity = cityQuery.trim()
        if (cleanCity.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a city name to fetch live weather."))
        }
        return@withContext try {
            val encoded = URLEncoder.encode(cleanCity, "UTF-8")
            val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
            val geoReq = Request.Builder().url(geoUrl).build()
            val geoBody = client.newCall(geoReq).execute().use { res ->
                if (!res.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Weather lookup failed (HTTP ${res.code})."))
                }
                res.body?.string().orEmpty()
            }
            val geoJson = JSONObject(geoBody)
            val results = geoJson.optJSONArray("results")
            if (results == null || results.length() == 0) {
                return@withContext Result.failure(IllegalArgumentException("City \"$cleanCity\" not found."))
            }
            val place = results.getJSONObject(0)
            val lat = place.getDouble("latitude")
            val lon = place.getDouble("longitude")
            val name = place.optString("name", cleanCity)
            val country = place.optString("country", "")
            val displayLocation = if (country.isNotBlank()) "$name, $country" else name

            val forecastUrl = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                "&daily=temperature_2m_max,temperature_2m_min" +
                "&timezone=auto&forecast_days=1"
            val weatherReq = Request.Builder().url(forecastUrl).build()
            val weatherBody = client.newCall(weatherReq).execute().use { res ->
                if (!res.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Forecast unavailable (HTTP ${res.code})."))
                }
                res.body?.string().orEmpty()
            }
            val weatherJson = JSONObject(weatherBody)
            val current = weatherJson.getJSONObject("current")
            val daily = weatherJson.optJSONObject("daily")
            val tempC = current.getDouble("temperature_2m").roundToInt()
            val feelsC = current.optDouble("apparent_temperature", tempC.toDouble()).roundToInt()
            val humidity = current.optInt("relative_humidity_2m", 0)
            val windKmh = current.optDouble("wind_speed_10m", 0.0).roundToInt()
            val code = current.optInt("weather_code", 0)
            val maxArr = daily?.optJSONArray("temperature_2m_max")
            val minArr = daily?.optJSONArray("temperature_2m_min")
            val highC = maxArr?.optDouble(0, tempC.toDouble())?.roundToInt() ?: tempC
            val lowC = minArr?.optDouble(0, tempC.toDouble())?.roundToInt() ?: tempC

            val (condEn, condHi) = describeWmoCode(code)
            Result.success(
                WeatherSnapshot(
                    city = displayLocation,
                    temperatureC = tempC,
                    feelsLikeC = feelsC,
                    highC = highC,
                    lowC = lowC,
                    humidityPercent = humidity,
                    windKmh = windKmh,
                    condition = condEn,
                    conditionHi = condHi,
                    fetchedAtMs = System.currentTimeMillis()
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch live weather for $cleanCity", e)
            Result.failure(e)
        }
    }

    private fun describeWmoCode(code: Int): Pair<String, String> = when (code) {
        0 -> "Clear sky" to "साफ़ आसमान"
        1 -> "Mainly clear" to "ज़्यादातर साफ़"
        2 -> "Partly cloudy" to "आंशिक बादल"
        3 -> "Overcast" to "घने बादल"
        45, 48 -> "Foggy" to "कोहरा"
        51, 53, 55, 56, 57 -> "Light drizzle" to "हल्की बूंदाबांदी"
        61, 63, 65, 66, 67 -> "Rain" to "बारिश"
        71, 73, 75, 77 -> "Snow" to "बर्फ़बारी"
        80, 81, 82 -> "Rain showers" to "तेज़ बौछारें"
        85, 86 -> "Snow showers" to "बर्फ़ की बौछारें"
        95, 96, 99 -> "Thunderstorm" to "आँधी-तूफ़ान"
        else -> "Variable" to "बदलता मौसम"
    }
}
