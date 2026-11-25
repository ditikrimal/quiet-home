package app.quiet.home.model

import java.io.File

/**
 * Saves the layout as plain lines:
 *   meta|cols|rows|pages
 *   item|id|KIND|page|x|y|w|h|target
 *   dock|component
 * A missing or unreadable file falls back to the default, which is written back.
 * A single bad item line is skipped instead of throwing the whole layout away.
 * Never throws: this runs at launcher start, and a crash there would loop.
 */
class LayoutStore(private val file: File) {
    fun load(default: () -> Layout): Layout {
        val parsed = runCatching { parse(file.readLines()) }.getOrNull()
        if (parsed != null) return parsed
        return default().also { save(it) }
    }

    fun save(l: Layout) {
        runCatching {
            val tmp = File(file.path + ".tmp")
            tmp.writeText(buildString {
                appendLine("meta|${l.cols}|${l.rows}|${l.pages}")
                for (i in l.items) appendLine("item|${i.id}|${i.kind.name}|${i.page}|${i.x}|${i.y}|${i.w}|${i.h}|${i.target}")
                for (d in l.dock) appendLine("dock|$d")
            })
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        }
    }

    private fun parse(lines: List<String>): Layout {
        var meta: List<String>? = null
        val items = mutableListOf<Item>()
        val dock = mutableListOf<String>()
        for (line in lines) {
            if (line.isBlank()) continue
            val p = line.split('|')
            when (p[0]) {
                "meta" -> meta = p
                "item" -> runCatching {
                    Item(p[1], Kind.valueOf(p[2]), p[3].toInt(), p[4].toInt(), p[5].toInt(), p[6].toInt(), p[7].toInt(), p.getOrElse(8) { "" })
                }.getOrNull()?.let { items += it }
                "dock" -> dock += p[1]
                else -> error("bad line")
            }
        }
        val m = meta ?: error("no meta")
        val cols = m[1].toInt()
        val rows = m[2].toInt()
        val pages = m[3].toInt()
        require(cols in 1..12 && rows in 1..20 && pages in 1..20)
        val inside = items.filter { it.w >= 1 && it.h >= 1 && it.x >= 0 && it.y >= 0 && it.x + it.w <= cols && it.y + it.h <= rows && it.page in 0 until pages }
        return Layout(cols, rows, pages, inside, dock)
    }
}
