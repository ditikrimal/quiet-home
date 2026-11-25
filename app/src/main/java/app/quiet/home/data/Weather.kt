package app.quiet.home.data

import android.content.Context
import android.location.Location
import android.location.LocationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class WeatherInfo(val temp: Int, val code: Int, val hi: Int, val lo: Int, val label: String, val at: Long)

/** Open-Meteo (no key). Last result is kept so the widget is never empty. */
object Weather {
    private val _state = MutableStateFlow<WeatherInfo?>(null)
    val state: StateFlow<WeatherInfo?> = _state

    fun label(code: Int) = when {
        code == 0 -> "Clear"
        code <= 2 -> "Partly cloudy"
        code == 3 -> "Overcast"
        code <= 48 -> "Fog"
        code <= 57 -> "Drizzle"
        code <= 67 -> "Rain"
        code <= 77 -> "Snow"
        code <= 82 -> "Showers"
        code <= 86 -> "Snow showers"
        else -> "Thunderstorm"
    }

    fun load(c: Context) {
        if (_state.value != null) return
        val p = c.getSharedPreferences("weather", 0)
        if (p.contains("temp")) _state.value = WeatherInfo(p.getInt("temp", 0), p.getInt("code", 0), p.getInt("hi", 0), p.getInt("lo", 0),
            label(p.getInt("code", 0)), p.getLong("at", 0))
    }

    /** refresh if older than 30 minutes */
    suspend fun refresh(c: Context, force: Boolean = false) {
        load(c)
        val cur = _state.value
        if (!force && cur != null && System.currentTimeMillis() - cur.at < 30 * 60_000) return
        withContext(Dispatchers.IO) {
            val p = c.getSharedPreferences("weather", 0)
            var lat = p.getFloat("lat", 27.7172f).toDouble()
            var lon = p.getFloat("lon", 85.3240f).toDouble()   // Kathmandu until a location is known
            runCatching {
                val lm = c.getSystemService(LocationManager::class.java)
                var best: Location? = null
                for (prov in listOf("fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)) {
                    val l = runCatching { lm.getLastKnownLocation(prov) }.getOrNull() ?: continue
                    if (best == null || l.time > best.time) best = l
                }
                best?.let { lat = it.latitude; lon = it.longitude }
            }
            runCatching {
                // two decimals (~1 km) is plenty for weather and keeps the exact position private
                val u = String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f" +
                    "&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto", lat, lon)
                val con = URL(u).openConnection() as HttpURLConnection
                con.connectTimeout = 8000; con.readTimeout = 8000
                val j = JSONObject(con.inputStream.bufferedReader().use { it.readText() })
                val now = j.getJSONObject("current"); val d = j.getJSONObject("daily")
                val w = WeatherInfo(Math.round(now.getDouble("temperature_2m")).toInt(), now.getInt("weather_code"),
                    Math.round(d.getJSONArray("temperature_2m_max").getDouble(0)).toInt(),
                    Math.round(d.getJSONArray("temperature_2m_min").getDouble(0)).toInt(), label(now.getInt("weather_code")),
                    System.currentTimeMillis())
                p.edit().putFloat("lat", lat.toFloat()).putFloat("lon", lon.toFloat()).putInt("temp", w.temp).putInt("code", w.code)
                    .putInt("hi", w.hi).putInt("lo", w.lo).putLong("at", w.at).apply()
                _state.value = w
            }
        }
    }
}
