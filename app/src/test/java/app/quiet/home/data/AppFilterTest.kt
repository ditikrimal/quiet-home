package app.quiet.home.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppFilterTest {
    @Test fun parseAppFilter_readsItems() {
        val xml = """<?xml version="1.0" encoding="utf-8"?>
<resources>
  <item component="ComponentInfo{com.whatsapp/.Main}" drawable="q_com_whatsapp"/>
  <item component="ComponentInfo{com.android.chrome/com.google.android.apps.chrome.Main}" drawable="q_com_android_chrome"/>
  <item component=":BROKEN" drawable="x"/>
</resources>"""
        val m = parseAppFilter(xml)
        assertEquals("q_com_whatsapp", m["com.whatsapp/com.whatsapp.Main"])
        assertEquals("q_com_android_chrome", m["com.android.chrome/com.google.android.apps.chrome.Main"])
        assertEquals(2, m.size)
    }
}
