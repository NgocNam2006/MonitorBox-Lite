package com.monitorbox.lite

import com.monitorbox.lite.data.agent.AgentClient
import com.monitorbox.lite.data.model.MediaInfo
import com.monitorbox.lite.data.model.MediaSourceMode
import com.monitorbox.lite.data.weather.WeatherRepository
import com.monitorbox.lite.ui.widgets.resolveActiveMedia
import org.junit.Assert.assertEquals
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
}
