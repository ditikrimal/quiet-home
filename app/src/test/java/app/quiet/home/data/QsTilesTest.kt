package app.quiet.home.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class QsTilesTest {
    private fun tile(x: Int, y: Int, w: Int = 1, h: Int = 1, page: Int = 1) =
        """{"cellX":$x,"cellY":$y,"spanX":$w,"spanY":$h,"screenId":$page}"""

    // the user's real first page: wifi 1x1, cell, bt 2x2, dnd, airplane, ringer 2x1, flashlight, hotspot
    private val layout = """{"wifi":${tile(0, 0)},"cell":${tile(1, 0)},"bt":${tile(2, 0, 2, 2)},"dnd":${tile(0, 1)},
        "airplane":${tile(1, 1)},"ringer":${tile(0, 2, 2, 1)},"flashlight":${tile(2, 2)},"hotspot":${tile(3, 2)}}"""

    private fun pos(json: String, spec: String): List<Int> =
        JSONObject(json).getJSONObject(spec).let { listOf(it.getInt("screenId"), it.getInt("cellX"), it.getInt("cellY")) }

    @Test fun pack_dropsWifiAndBt() {
        val out = JSONObject(QsTiles.pack(layout, setOf("wifi", "bt")))
        assertFalse(out.has("wifi")); assertFalse(out.has("bt"))
        assertEquals(6, out.length())
    }

    @Test fun pack_movesTilesUpInReadingOrder() {
        val out = QsTiles.pack(layout, setOf("wifi", "bt"))
        assertEquals(listOf(1, 0, 0), pos(out, "cell"))
        assertEquals(listOf(1, 1, 0), pos(out, "dnd"))
        assertEquals(listOf(1, 2, 0), pos(out, "airplane"))
        assertEquals(listOf(1, 0, 1), pos(out, "ringer"))      // 2x1 keeps its span
        assertEquals(listOf(1, 3, 0), pos(out, "flashlight"))   // first free cell that fits
        assertEquals(listOf(1, 2, 1), pos(out, "hotspot"))
    }

    @Test fun pack_overflowsToNextPage() {
        val many = (0 until 17).joinToString(",", "{", "}") { i -> "\"t$i\":${tile(i % 4, i / 4 % 4, page = 1 + i / 16)}" }
        assertEquals(listOf(2, 0, 0), pos(QsTiles.pack(many, emptySet()), "t16"))
    }

    @Test fun pack_keepsSpanSizes() {
        val out = JSONObject(QsTiles.pack(layout, setOf("wifi"))).getJSONObject("bt")
        assertEquals(2, out.getInt("spanX")); assertEquals(2, out.getInt("spanY"))
    }
}
