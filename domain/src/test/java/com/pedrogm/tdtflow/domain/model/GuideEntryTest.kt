package com.pedrogm.tdtflow.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GuideEntryTest {

    private fun channel(name: String, epgId: String, isRadio: Boolean = false) =
        Channel(name = name, url = "https://$name.m3u8", epgId = epgId, isRadio = isRadio)

    private fun program(title: String, start: Long, end: Long, epgId: String) =
        Program(title = title, startTime = start, endTime = end, channelId = epgId)

    private val la1 = listOf(
        program("Telediario", 0, 100, "la1"),
        program("Película", 100, 200, "la1"),
        program("Noticias", 200, 300, "la1"),
    )

    @Test
    fun `now and next come from the program airing at that moment`() {
        val guide = buildGuide(listOf(channel("La 1", "la1")), mapOf("la1" to la1), nowMs = 150)
        assertEquals("Película", guide.single().now?.title)
        assertEquals("Noticias", guide.single().next?.title)
        assertEquals(3, guide.single().schedule.size)
    }

    @Test
    fun `between programs there is no now and next is the coming one`() {
        val gap = listOf(program("Mañana", 0, 100, "x"), program("Tarde", 200, 300, "x"))
        val entry = buildGuide(listOf(channel("X", "x")), mapOf("x" to gap), nowMs = 150).single()
        assertNull(entry.now)
        assertEquals("Tarde", entry.next?.title)
    }

    @Test
    fun `radio, channels without guide and repeated guides are left out in order`() {
        val channels = listOf(
            channel("RNE", "rne", isRadio = true),
            channel("Sin guía", ""),
            channel("La 1", "la1"),
            channel("La 1 HD", "la1"),
            channel("Vacío", "vacio"),
        )
        val guide = buildGuide(channels, mapOf("la1" to la1, "rne" to la1), nowMs = 50)
        assertEquals(listOf("La 1"), guide.map { it.channel.name })
    }
}
