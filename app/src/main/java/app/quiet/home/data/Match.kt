package app.quiet.home.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

/** FC Bayern's next / live / just-finished match, from FotMob's public (undocumented) team data. */
sealed interface MatchInfo {
    val competition: String
    val opponent: String
    val home: Boolean
}

data class Upcoming(override val competition: String, override val opponent: String, override val home: Boolean,
                    val kickoffUtcMs: Long) : MatchInfo

data class Live(override val competition: String, override val opponent: String, override val home: Boolean,
                val us: Int, val them: Int, val minute: String) : MatchInfo

data class Finished(override val competition: String, override val opponent: String, override val home: Boolean,
                    val us: Int, val them: Int, val endedUtcMs: Long) : MatchInfo

object MatchParser {
    private const val MATCH_MS = 2 * 3_600_000L          // a match is over ~2 h after kickoff
    private const val SHOW_RESULT_MS = 12 * 3_600_000L    // keep showing a result this long

    /** null when anything needed is missing (FotMob changed its data, or not JSON at all) */
    fun parse(json: String, teamId: Int = 9823, nowMs: Long): MatchInfo? = runCatching {
        val o = JSONObject(json).getJSONObject("overview")
        val next = o.optJSONObject("nextMatch")
        val last = o.optJSONObject("lastMatch")
        if (o.optBoolean("hasOngoingMatch") && next != null) {
            val (home, us, them) = side(next, teamId)
            return Live(comp(next), next.getJSONObject("opponent").getString("name"), home, us, them,
                next.getJSONObject("liveTime").getString("short").replace("‎", ""))
        }
        if (last != null && last.getJSONObject("status").optBoolean("finished")) {
            val ended = kickoff(last) + MATCH_MS
            if (nowMs - ended in 0 until SHOW_RESULT_MS) {
                val (home, us, them) = side(last, teamId)
                return Finished(comp(last), last.getJSONObject("opponent").getString("name"), home, us, them, ended)
            }
        }
        if (next == null) return null
        Upcoming(comp(next), next.getJSONObject("opponent").getString("name"), side(next, teamId).first, kickoff(next))
    }.getOrNull()

    private fun comp(m: JSONObject) = m.getJSONObject("tournament").getString("name")
    private fun kickoff(m: JSONObject) = Instant.parse(m.getJSONObject("status").getString("utcTime")).toEpochMilli()

    /** (are we home, our goals, their goals) */
    private fun side(m: JSONObject, teamId: Int): Triple<Boolean, Int, Int> {
        val h = m.getJSONObject("home"); val a = m.getJSONObject("away")
        val home = h.getInt("id") == teamId
        return if (home) Triple(true, h.optInt("score"), a.optInt("score")) else Triple(false, a.optInt("score"), h.optInt("score"))
    }
}

object MatchText {
    /** "IN 2D 6H", "IN 5H 10M", "IN 9M", or "NOW" once kickoff has passed */
    fun countdown(kickoffMs: Long, nowMs: Long): String {
        val left = kickoffMs - nowMs
        if (left <= 0) return "NOW"
        val m = left / 60_000; val h = m / 60; val d = h / 24
        return when {
            d > 0 -> "IN ${d}D ${h % 24}H"
            h > 0 -> "IN ${h}H ${m % 60}M"
            else -> "IN ${m}M"
        }
    }
}

/** Keeps the latest match card data; caches the last good response so the card never goes blank. */
object Match {
    private const val URL_TEAM = "https://www.fotmob.com/api/data/teams?id=9823"
    private val _state = MutableStateFlow<Pair<MatchInfo?, Long>>(null to 0L)
    /** (match, when it was last fetched successfully; 0 = never) */
    val state: StateFlow<Pair<MatchInfo?, Long>> = _state
    @Volatile private var started = false

    fun start(c: Context) {
        val p = c.getSharedPreferences("match", 0)
        p.getString("json", null)?.let { j -> _state.value = MatchParser.parse(j, nowMs = System.currentTimeMillis()) to p.getLong("at", 0) }
        if (started) return
        started = true
        Thread {
            while (true) {
                refreshNow(c)
                Thread.sleep(nextDelayMs(_state.value.first, System.currentTimeMillis()))
            }
        }.apply { isDaemon = true; name = "match" }.start()
    }

    fun refresh(c: Context) { Thread { refreshNow(c) }.start() }

    /** every minute while a match is on (or kickoff is within 10 min), else every 30 min */
    fun nextDelayMs(m: MatchInfo?, now: Long): Long = when {
        m is Live -> 60_000L
        m is Upcoming && m.kickoffUtcMs - now < 10 * 60_000L -> 60_000L
        else -> 30 * 60_000L
    }

    private fun refreshNow(c: Context) {
        val json = runCatching {
            (URL(URL_TEAM).openConnection() as HttpURLConnection).run {
                connectTimeout = 10_000; readTimeout = 15_000
                setRequestProperty("User-Agent", "Mozilla/5.0")
                inputStream.bufferedReader().use { it.readText() }.also { disconnect() }
            }
        }.getOrNull() ?: return
        val now = System.currentTimeMillis()
        val m = MatchParser.parse(json, nowMs = now) ?: return         // keep the cached card on bad data
        c.getSharedPreferences("match", 0).edit().putString("json", json).putLong("at", now).apply()
        _state.value = m to now
    }
}
