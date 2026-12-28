package com.monitorbox.lite

import com.monitorbox.lite.data.agent.AgentClient
import com.monitorbox.lite.data.model.MediaInfo
import com.monitorbox.lite.data.model.MediaSourceMode
import com.monitorbox.lite.data.model.minimalDefaultPage
import com.monitorbox.lite.data.weather.WeatherRepository
import com.monitorbox.lite.ui.dialogs.parsePairingQr
import com.monitorbox.lite.ui.widgets.resolveActiveMedia
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoreLogicTest {
    @Test
    fun toWsUrl_convertsHttpAndHttpsProperly() {
        assertEquals(
            "ws://100.64.0.10:5353/api/ws?token=abc",
            AgentClient.toWsUrl("http://100.64.0.10:5353/", "abc")
        )
        assertEquals(
            "wss://my-pc.ts.net/api/ws?token=xyz",
            AgentClient.toWsUrl("https://my-pc.ts.net", "xyz")
        )
    }

    @Test
    fun resolveActiveMedia_prefersPlayingPhoneInAutoMode() {
        val pc = MediaInfo(title = "PC Song", isPlaying = false, source = "pc")
        val phone = MediaInfo(title = "Phone Song", isPlaying = true, source = "phone")

        val chosen = resolveActiveMedia(pc, phone, MediaSourceMode.AUTO)
        assertEquals("phone", chosen.source)
        assertEquals("Phone Song", chosen.title)
    }

    @Test
    fun weatherDescription_returnsVietnamese() {
        assertEquals("Trời quang", WeatherRepository.describeWmoCode(0))
        assertEquals("Mưa", WeatherRepository.describeWmoCode(61))
    }

    @Test
    fun parsePairingQr_extractsUrlAndToken() {
        val parsed = parsePairingQr("""{"url":"http://100.64.0.9:5353","token":"tok123"}""")
        assertEquals("http://100.64.0.9:5353" to "tok123", parsed)
        assertNull(parsePairingQr("not-json"))
        assertNull(parsePairingQr("""{"url":""}"""))
    }

    @Test
    fun minimalDefaultPage_andParsePages_preserve12x6Grid() {
        val def = minimalDefaultPage()
        assertEquals(6, def.widgets.size)
        assertEquals("clock", def.widgets[0].type)

        val raw = JSONArray(
            """[{"id":"home","name":"Home","enabled":true,"isHome":true,"widgets":[{"id":"w1","type":"stat","x":3,"y":4,"w":3,"h":2,"options":{"metric":"gpu"}}]}]"""
        )
        val parsed = AgentClient.parsePages(raw)
        assertEquals(1, parsed.size)
        assertEquals("gpu", parsed[0].widgets[0].optString("metric"))
        assertEquals(3, parsed[0].widgets[0].x)
        assertEquals(4, parsed[0].widgets[0].y)
    }
}
