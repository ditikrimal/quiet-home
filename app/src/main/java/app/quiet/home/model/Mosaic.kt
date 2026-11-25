package app.quiet.home.model

/**
 * The approved "A · Full mosaic" page (spec 2026-11-19-home-mosaic-design.md): widgets, round 1x1s,
 * pills and the user's apps in between. The user moved it down one row: rows 0 and 8 stay free.
 */
object Mosaic {
    private const val TOP = 1
    private data class Cell(val kind: Kind, val x: Int, val y: Int, val w: Int = 1, val h: Int = 1, val pkg: String? = null)

    private val CELLS = listOf(
        Cell(Kind.DUAL, 0, 0, 2, 2), Cell(Kind.TORCH, 2, 0), Cell(Kind.DND, 2, 1), Cell(Kind.MATCH, 3, 0, 2, 2),
        Cell(Kind.WEATHER, 0, 2, 2, 1), Cell(Kind.TEMP, 2, 2),
        Cell(Kind.APP, 3, 2, pkg = "com.instagram.android"), Cell(Kind.APP, 4, 2, pkg = "com.whatsapp"),
        Cell(Kind.BATTERY, 0, 3, 2, 2), Cell(Kind.APP, 2, 3, pkg = "com.mobilefootie.wc2010"),
        Cell(Kind.APP, 2, 4, pkg = "jp.konami.pesam"), Cell(Kind.PHOTO, 3, 3, 2, 2),
        Cell(Kind.MUSIC, 0, 5, 5, 1),
        Cell(Kind.ALARM, 0, 6, 2, 1), Cell(Kind.RINGER, 2, 6),
        Cell(Kind.APP, 3, 6, pkg = "app.tune.music"), Cell(Kind.APP, 4, 6, pkg = "app.quiet.calc"),
    )

    /** the page's items; [resolve] maps a package to its launch component (null = not installed: cell left empty) */
    fun items(page: Int, resolve: (String) -> String?): List<Item> = CELLS.mapIndexedNotNull { i, c ->
        val target = c.pkg?.let { resolve(it) ?: return@mapIndexedNotNull null } ?: ""
        Item("mosaic-$i-${c.kind.name.lowercase()}", c.kind, page, c.x, c.y + TOP, c.w, c.h, target)
    }

    /** puts the mosaic on page 0; every existing page moves one to the right, nothing is deleted */
    fun apply(l: Layout, resolve: (String) -> String?): Layout = l.copy(
        pages = l.pages + 1,
        items = items(0, resolve) + l.items.map { it.copy(page = it.page + 1) },
    )
}
