package app.quiet.home.model

/** Pure placement rules for the home grid. Every edit returns a new Layout, or null when rejected. */
object Grid {
    private fun overlaps(a: Item, b: Item) =
        a.page == b.page && a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h

    fun fits(l: Layout, it: Item, ignoreId: String? = null): Boolean {
        if (it.x < 0 || it.y < 0 || it.w < 1 || it.h < 1) return false
        if (it.x + it.w > l.cols || it.y + it.h > l.rows || it.page !in 0 until l.pages) return false
        return l.items.none { o -> o.id != it.id && o.id != ignoreId && overlaps(o, it) }
    }

    fun firstFree(l: Layout, w: Int, h: Int, page: Int): Pair<Int, Int>? {
        for (y in 0..l.rows - h) for (x in 0..l.cols - w)
            if (fits(l, Item("\u0000probe", Kind.APP, page, x, y, w, h))) return x to y
        return null
    }

    fun move(l: Layout, id: String, x: Int, y: Int, page: Int): Layout? {
        val it = l.items.find { it.id == id } ?: return null
        val moved = it.copy(x = x, y = y, page = page)
        return if (fits(l, moved)) l.copy(items = l.items.map { o -> if (o.id == id) moved else o }) else null
    }

    /** biggest size an app or folder can take (n x n) */
    const val MAX_ICON_SPAN = 4

    /**
     * New span for [it] after dragging its resize handle by [dCols] x [dRows] cells, kept inside a
     * [cols] x [rows] grid. Apps and folders stay square (the larger drag wins), widgets are free.
     */
    fun span(it: Item, dCols: Int, dRows: Int, cols: Int, rows: Int): Pair<Int, Int> {
        if (it.kind == Kind.APP || it.kind == Kind.FOLDER) {
            val room = minOf(cols - it.x, rows - it.y, MAX_ICON_SPAN)
            val n = (maxOf(it.w + dCols, it.h + dRows)).coerceIn(1, maxOf(1, room))
            return n to n
        }
        return (it.w + dCols).coerceIn(it.kind.minW, cols - it.x) to (it.h + dRows).coerceIn(it.kind.minH, rows - it.y)
    }

    fun resize(l: Layout, id: String, w: Int, h: Int): Layout? {
        val it = l.items.find { it.id == id } ?: return null
        if (w < it.kind.minW || h < it.kind.minH) return null
        val sized = it.copy(w = w, h = h)
        return if (fits(l, sized)) l.copy(items = l.items.map { o -> if (o.id == id) sized else o }) else null
    }

    /** Deletes [page] and everything on it; later pages move one step left. The last page stays. */
    fun removePage(l: Layout, page: Int): Layout {
        if (l.pages < 2 || page !in 0 until l.pages) return l
        return l.copy(
            pages = l.pages - 1,
            items = l.items.filter { it.page != page }.map { if (it.page > page) it.copy(page = it.page - 1) else it },
        )
    }

    fun removeMissingApps(l: Layout, installed: Set<String>): Layout = l.copy(
        items = l.items.mapNotNull { when (it.kind) {
            Kind.APP -> it.takeIf { _ -> it.target in installed }
            Kind.FOLDER -> withApps(it, Folder.apps(it.target).filter { c -> c in installed })
            else -> it
        } },
        dock = l.dock.filter { it in installed },
    )

    /** A folder with [apps]: 2+ stays a folder, 1 becomes that app, 0 disappears. */
    private fun withApps(f: Item, apps: List<String>): Item? = when (apps.size) {
        0 -> null
        1 -> f.copy(kind = Kind.APP, target = apps[0])
        else -> f.copy(target = Folder.encode(Folder.name(f.target), apps))
    }

    /** Item covering cell (x, y) on [page], if any. */
    fun itemAt(l: Layout, page: Int, x: Int, y: Int, ignoreId: String? = null): Item? =
        l.items.firstOrNull { it.id != ignoreId && it.page == page && x in it.x until it.x + it.w && y in it.y until it.y + it.h }

    /** Drop app [dragId] onto app or folder [targetId]: app+app makes a folder in the target's place. */
    fun merge(l: Layout, dragId: String, targetId: String): Layout? {
        if (dragId == targetId) return null
        val d = l.items.find { it.id == dragId }?.takeIf { it.kind == Kind.APP } ?: return null
        val t = l.items.find { it.id == targetId } ?: return null
        val merged = when (t.kind) {
            Kind.APP -> t.copy(kind = Kind.FOLDER, target = Folder.encode("Folder", listOf(t.target, d.target).distinct()))
            Kind.FOLDER -> t.copy(target = Folder.encode(Folder.name(t.target), (Folder.apps(t.target) + d.target).distinct()))
            else -> return null
        }
        return l.copy(items = l.items.filter { it.id != dragId }.map { if (it.id == targetId) merged else it })
    }

    /** Take [component] out of folder [folderId] and put it on the first free cell (same page first, else a new page). */
    fun removeFromFolder(l: Layout, folderId: String, component: String): Layout {
        val f = l.items.find { it.id == folderId && it.kind == Kind.FOLDER } ?: return l
        val rest = withApps(f, Folder.apps(f.target) - component)
        var out = l.copy(items = l.items.mapNotNull { if (it.id == folderId) rest else it })
        val page = (listOf(f.page) + (0 until out.pages)).distinct().firstOrNull { firstFree(out, 1, 1, it) != null }
            ?: out.pages.also { out = out.copy(pages = out.pages + 1) }
        val (x, y) = firstFree(out, 1, 1, page)!!
        return out.copy(items = out.items + Item("app-" + System.nanoTime(), Kind.APP, page, x, y, 1, 1, component))
    }

    /** Rename folder [folderId]. */
    fun renameFolder(l: Layout, folderId: String, name: String): Layout =
        l.copy(items = l.items.map { if (it.id == folderId && it.kind == Kind.FOLDER) it.copy(target = Folder.encode(name, Folder.apps(it.target))) else it })
}
