package dev.tessera.launcher.weather

import android.content.Context
import dev.tessera.launcher.data.LauncherJson
import dev.tessera.launcher.data.Place
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DayForecast(val date: String, val code: Int, val high: Double, val low: Double, val rain: Int? = null)

@Serializable
data class HourForecast(val time: Long, val code: Int, val temperature: Double)

@Serializable
data class Forecast(val place: Place, val fetchedAt: Long, val temperature: Double, val code: Int, val days: List<DayForecast>, val feelsLike: Double? = null, val humidity: Int? = null, val wind: Double? = null, val hours: List<HourForecast> = emptyList())

fun Forecast.nextHours(now: Long, count: Int): List<HourForecast> = hours.filter { it.time > now }.take(count)

@Serializable
private data class ForecastResponse(@SerialName("utc_offset_seconds") val offset: Long = 0, val current: Current, val daily: Daily, val hourly: Hourly = Hourly()) {
    @Serializable
    data class Hourly(
        val time: List<Long> = emptyList(),
        @SerialName("temperature_2m") val temperature: List<Double?> = emptyList(),
        @SerialName("weather_code") val code: List<Int?> = emptyList(),
    )

    @Serializable
    data class Current(
        @SerialName("temperature_2m") val temperature: Double,
        @SerialName("weather_code") val code: Int,
        @SerialName("apparent_temperature") val feelsLike: Double? = null,
        @SerialName("relative_humidity_2m") val humidity: Int? = null,
        @SerialName("wind_speed_10m") val wind: Double? = null,
    )

    @Serializable
    data class Daily(
        val time: List<Long>,
        @SerialName("weather_code") val code: List<Int?>,
        @SerialName("temperature_2m_max") val high: List<Double?>,
        @SerialName("temperature_2m_min") val low: List<Double?>,
        @SerialName("precipitation_probability_max") val rain: List<Int?> = emptyList(),
    )
}

@Serializable
private data class PlacesResponse(val results: List<Result> = emptyList()) {
    @Serializable
    data class Result(val name: String, val latitude: Double, val longitude: Double, val country: String? = null, val admin1: String? = null)
}

class WeatherRepository(context: Context) {
    private val cache = File(context.cacheDir, "weather.json")
    private val lock = Mutex()
    private val mutable = MutableStateFlow<Forecast?>(null)

    val forecast: StateFlow<Forecast?> = mutable

    suspend fun refresh(place: Place, tolerance: Double = 0.0): Boolean = lock.withLock {
        withContext(Dispatchers.IO) {
            if (mutable.value == null) {
                mutable.value = runCatching { LauncherJson.decodeFromString(Forecast.serializer(), cache.readText()) }.getOrNull()
            }
            val shown = mutable.value?.place
            val same = shown == place || shown != null && abs(shown.latitude - place.latitude) < tolerance && abs(shown.longitude - place.longitude) < tolerance
            if (!same) mutable.value = null
            val age = System.currentTimeMillis() - (mutable.value?.fetchedAt ?: 0)
            if (age in 0 until REFRESH_AFTER) return@withContext true
            runCatching {
                val url = "https://api.open-meteo.com/v1/forecast?latitude=${coordinate(place.latitude)}&longitude=${coordinate(place.longitude)}" +
                    "&current=temperature_2m,weather_code,apparent_temperature,relative_humidity_2m,wind_speed_10m&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&hourly=temperature_2m,weather_code&timeformat=unixtime&timezone=auto&forecast_days=5"
                val response = LauncherJson.decodeFromString(ForecastResponse.serializer(), get(url))
                val days = response.daily.time.mapIndexedNotNull { i, start ->
                    val date = LocalDate.ofEpochDay(Math.floorDiv(start + response.offset, 86_400L)).toString()
                    val high = response.daily.high.getOrNull(i) ?: return@mapIndexedNotNull null
                    val low = response.daily.low.getOrNull(i) ?: return@mapIndexedNotNull null
                    DayForecast(date, response.daily.code.getOrNull(i) ?: 0, high, low, response.daily.rain.getOrNull(i))
                }
                val hours = response.hourly.time.mapIndexedNotNull { i, start ->
                    response.hourly.temperature.getOrNull(i)?.let { HourForecast(start * 1_000, response.hourly.code.getOrNull(i) ?: 0, it) }
                }.take(48)
                val next = Forecast(place, System.currentTimeMillis(), response.current.temperature, response.current.code, days, response.current.feelsLike, response.current.humidity, response.current.wind, hours)
                mutable.value = next
                cache.writeText(LauncherJson.encodeToString(Forecast.serializer(), next))
            }.isSuccess
        }
    }

    suspend fun search(query: String): List<Place>? = withContext(Dispatchers.IO) {
        runCatching {
            val name = URLEncoder.encode(query.trim(), "UTF-8")
            val text = get("https://geocoding-api.open-meteo.com/v1/search?name=$name&count=6&language=${Locale.getDefault().language}")
            LauncherJson.decodeFromString(PlacesResponse.serializer(), text).results.map {
                Place(listOfNotNull(it.name, it.admin1, it.country).distinct().joinToString(", "), it.latitude, it.longitude)
            }
        }.getOrNull()
    }

    private fun coordinate(value: Double) = String.format(Locale.ROOT, "%.2f", value)

    private fun get(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        return try {
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            connection.inputStream.use { it.readBytes().decodeToString() }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val REFRESH_AFTER = 30 * 60_000L
    }
}

fun formatDegrees(celsius: Double, fahrenheit: Boolean) = "${(if (fahrenheit) celsius * 9 / 5 + 32 else celsius).roundToInt()}°"

fun describeWeather(code: Int): String = when (code) {
    0 -> "Clear"
    1, 2 -> "Partly cloudy"
    3 -> "Overcast"
    45, 48 -> "Fog"
    51, 53, 55, 56, 57 -> "Drizzle"
    61, 63, 65, 66, 67 -> "Rain"
    71, 73, 75, 77 -> "Snow"
    80, 81, 82 -> "Showers"
    85, 86 -> "Snow showers"
    95, 96, 99 -> "Thunderstorm"
    else -> "Unknown"
}
