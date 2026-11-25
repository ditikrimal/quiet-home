package app.quiet.home.data

import org.json.JSONObject

/**
 * Nothing's quick settings grid layout (Settings.Secure "nt_sysui_qs_tiles": spec -> cell, span, page).
 * Nothing builds its tiles from this layout, so a spec missing here has no tile at all.
 */
object QsTiles {
    const val KEY = "nt_sysui_qs_tiles"
    private const val COLS = 4
    private const val ROWS = 4

    /** [json] without [drop], every remaining tile moved up first-fit in reading order, spans kept, 4x4 pages */
    fun pack(json: String, drop: Set<String>): String {
        val src = JSONObject(json)
        val tiles = src.keys().asSequence().filter { it !in drop }.map { it to src.getJSONObject(it) }
            .sortedWith(compareBy({ it.second.optInt("screenId", 1) }, { it.second.optInt("cellY") }, { it.second.optInt("cellX") }))
            .toList()
        val used = HashMap<Int, MutableSet<Pair<Int, Int>>>()
        fun fits(p: Int, x: Int, y: Int, w: Int, h: Int): Boolean {
            if (x + w > COLS || y + h > ROWS) return false
            val g = used.getOrPut(p) { mutableSetOf() }
            for (i in 0 until w) for (j in 0 until h) if ((x + i) to (y + j) in g) return false
            return true
        }
        val out = JSONObject()
        for ((spec, t) in tiles) {
            val w = t.optInt("spanX", 1).coerceIn(1, COLS)
            val h = t.optInt("spanY", 1).coerceIn(1, ROWS)
            var page = 1
            place@ while (true) {
                for (y in 0 until ROWS) for (x in 0 until COLS) if (fits(page, x, y, w, h)) {
                    val g = used.getValue(page)
                    for (i in 0 until w) for (j in 0 until h) g += (x + i) to (y + j)
                    out.put(spec, JSONObject().put("cellX", x).put("cellY", y).put("spanX", w).put("spanY", h).put("screenId", page))
                    break@place
                }
                page++
            }
        }
        return out.toString()
    }
}
