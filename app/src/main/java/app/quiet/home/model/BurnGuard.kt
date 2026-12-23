package app.quiet.home.model

/**
 * Keeps the home screen from burning into the display. Its tiles stand in the same place every day, so they drift by a
 * few dp, and when nobody touches the phone the screen dims and then goes black. It counts real touches itself: on
 * 2026-12-23 a key Android believed was held kept the screen on, whatever its timeout said.
 */
object BurnGuard {
    const val DIM_AFTER = 30_000L
    const val BLACK_AFTER = 120_000L
    /** How far things drift from their place, in dp. */
    const val REACH = 3

    /** [veil]: how much black lies over the home screen. */
    enum class Stage(val veil: Float) { CLEAR(0f), DIM(0.6f), BLACK(1f) }

    fun stage(idleMs: Long) = when {
        idleMs >= BLACK_AFTER -> Stage.BLACK
        idleMs >= DIM_AFTER -> Stage.DIM
        else -> Stage.CLEAR
    }

    private val path: List<Pair<Int, Int>> = buildList {
        // Row by row and back again, one dp at a time.
        for (y in -REACH..REACH) { val xs = (-REACH..REACH).toList(); (if ((y + REACH) % 2 == 0) xs else xs.reversed()).forEach { add(it to y) } }
    }.let { it + it.reversed().drop(1).dropLast(1) }

    /** Where things stand at [step] (one a minute), in dp from their place. */
    fun drift(step: Long): Pair<Int, Int> = path[Math.floorMod(step, path.size.toLong()).toInt()]
}
