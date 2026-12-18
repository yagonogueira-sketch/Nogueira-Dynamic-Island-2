package com.seupacote.dynamicisland.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Tipo de tempo para escolher o ícone. */
enum class Sky { CLEAR, CLOUDY, RAIN }

data class HourForecast(val time: Long, val temp: Int, val sky: Sky, val isDay: Boolean, val rainProb: Int)
data class DayForecast(val date: Long, val sky: Sky, val max: Int, val min: Int, val rainProb: Int)

data class WeatherInfo(
    val temp: Int,
    val feels: Int,
    val sky: Sky,
    val isDay: Boolean,
    val humidity: Int,
    val wind: Int,
    val place: String,
    val hourly: List<HourForecast>,
    val daily: List<DayForecast>,
    val updatedAt: Long,
) {
    val description: String
        get() = when (sky) {
            Sky.CLEAR -> if (isDay) (if (temp >= 28) "Ensolarado e quente" else "Céu limpo") else "Noite limpa"
            Sky.CLOUDY -> "Nublado"
            Sky.RAIN -> "Chuva"
        }
}

/**
 * Clima pelo Open-Meteo (gratuito, sem chave). Usa a localização do celular
 * (se permitida) ou a cidade escolhida nas configurações.
 */
object WeatherState {
    private val _info = MutableStateFlow<WeatherInfo?>(null)
    val info: StateFlow<WeatherInfo?> = _info.asStateFlow()

    /** Mostrar o clima na ilha por alguns segundos (ao desbloquear). */
    private val _flash = MutableStateFlow(false)
    val flash: StateFlow<Boolean> = _flash.asStateFlow()
    fun setFlash(on: Boolean) { _flash.value = on }

    private val lock = Mutex()

    fun skyOf(code: Int): Sky = when (code) {
        0, 1 -> Sky.CLEAR
        2, 3, 45, 48 -> Sky.CLOUDY
        else -> if (code in 71..77 || code in 85..86) Sky.CLOUDY else Sky.RAIN
    }

    fun hasLocationPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun lastLocation(context: Context): Location? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return listOf("fused", LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .maxByOrNull { it.time }
    }

    /** Atualiza se estiver velho (ou [force]). Roda fora da thread principal. */
    suspend fun refresh(context: Context, force: Boolean = false) = withContext(Dispatchers.IO) {
        lock.withLock {
            val s = Graph.settings.state.value
            if (!s.weatherEnabled) return@withLock
            val cur = _info.value
            if (!force && cur != null && System.currentTimeMillis() - cur.updatedAt < 30 * 60_000L) return@withLock
            runCatching {
                var lat: Double
                var lon: Double
                var place = ""
                val loc = lastLocation(context)
                if (loc != null) {
                    lat = loc.latitude; lon = loc.longitude
                } else {
                    val city = s.weatherCity.trim()
                    if (city.isEmpty()) return@withLock
                    val g = JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=pt&name=" + URLEncoder.encode(city, "UTF-8")))
                    val r = g.optJSONArray("results")?.optJSONObject(0) ?: return@withLock
                    lat = r.getDouble("latitude"); lon = r.getDouble("longitude"); place = r.optString("name")
                }
                val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,is_day,wind_speed_10m" +
                    "&hourly=temperature_2m,weather_code,is_day,precipitation_probability" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                    "&timezone=auto&forecast_days=6&timeformat=unixtime"
                val j = JSONObject(get(url))
                val c = j.getJSONObject("current")
                val h = j.getJSONObject("hourly")
                val now = System.currentTimeMillis() / 1000
                val ht = h.getJSONArray("time")
                val hourly = buildList {
                    for (i in 0 until ht.length()) {
                        val t = ht.getLong(i)
                        if (t < now - 3600) continue
                        add(
                            HourForecast(
                                t * 1000, h.getJSONArray("temperature_2m").getDouble(i).toInt(),
                                skyOf(h.getJSONArray("weather_code").getInt(i)), h.getJSONArray("is_day").getInt(i) == 1,
                                h.getJSONArray("precipitation_probability").optInt(i, 0)
                            )
                        )
                        if (size >= 12) break
                    }
                }
                val d = j.getJSONObject("daily")
                val dt = d.getJSONArray("time")
                val daily = List(dt.length()) { i ->
                    DayForecast(
                        dt.getLong(i) * 1000, skyOf(d.getJSONArray("weather_code").getInt(i)),
                        d.getJSONArray("temperature_2m_max").getDouble(i).toInt(),
                        d.getJSONArray("temperature_2m_min").getDouble(i).toInt(),
                        d.getJSONArray("precipitation_probability_max").optInt(i, 0)
                    )
                }
                _info.value = WeatherInfo(
                    temp = c.getDouble("temperature_2m").toInt(),
                    feels = c.getDouble("apparent_temperature").toInt(),
                    sky = skyOf(c.getInt("weather_code")),
                    isDay = c.getInt("is_day") == 1,
                    humidity = c.optInt("relative_humidity_2m"),
                    wind = c.optDouble("wind_speed_10m").toInt(),
                    place = place,
                    hourly = hourly,
                    daily = daily,
                    updatedAt = System.currentTimeMillis(),
                )
            }
        }
    }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8_000
        conn.readTimeout = 8_000
        conn.setRequestProperty("User-Agent", "IlhaDinamica/2.5 (Android)")
        return conn.inputStream.bufferedReader().use { it.readText() }.also { conn.disconnect() }
    }
}
