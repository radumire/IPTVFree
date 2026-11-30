package com.example

import com.example.motor.db.IptvItem
import com.example.motor.epg.EpgParserUtils
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class EpgRepositoryAndParserTest {

    @Test
    fun parseXmltvStreamFiltersToTodayWindowAndCollectsAliases() {
        val utc = TimeZone.getTimeZone("UTC")
        // Reference day: 2026-11-29 UTC
        val refMillis = EpgParserUtils.parseTimestamp("20261129120000 +0000", utc)!!
        val (startOfDay, endOfDay) = EpgParserUtils.dayBoundsMillis(refMillis, utc)

        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv>
              <channel id="la1.es">
                <display-name>La 1</display-name>
                <display-name>TVE 1</display-name>
              </channel>
              <programme start="20261128220000 +0000" stop="20261128233000 +0000" channel="la1.es">
                <title>Programa de Ayer</title>
              </programme>
              <programme start="20261129140000 +0000" stop="20261129153000 +0000" channel="la1.es">
                <title>Telediario</title>
                <desc>Informativo de mediodía</desc>
                <category>Noticias</category>
              </programme>
              <programme start="20261129210000 +0000" stop="20261129230000 +0000" channel="la1.es">
                <title>La Película de la Semana</title>
                <desc>Estreno de cine</desc>
                <category>Cine</category>
              </programme>
              <programme start="20261130080000 +0000" stop="20261130090000 +0000" channel="la1.es">
                <title>Programa de Mañana</title>
              </programme>
            </tv>
        """.trimIndent()

        val parsed = EpgParserUtils.parseXmltvStream(
            inputStream = ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)),
            startOfDayMillis = startOfDay,
            endOfDayMillis = endOfDay,
            defaultTimeZone = utc
        )

        val la1Programs = parsed.programsByChannelId["la1.es"].orEmpty()
        assertEquals(2, la1Programs.size)
        assertEquals("Telediario", la1Programs[0].title)
        assertEquals("Informativo de mediodía", la1Programs[0].description)
        assertEquals("Noticias", la1Programs[0].category)
        assertEquals("La Película de la Semana", la1Programs[1].title)
        assertEquals(listOf("La 1", "TVE 1"), parsed.channelDisplayNames["la1.es"])

        val index = EpgParserUtils.buildEpgIndex(
            dayKey = "20261129",
            programsByChannelId = parsed.programsByChannelId,
            channelDisplayNames = parsed.channelDisplayNames,
            fetchedAtMillis = refMillis
        )

        // Match by exact tvgId
        val byTvgId = IptvItem(name = "TVE La 1 HD", group = "ES | TDT", tvgId = "la1.es")
        assertEquals(2, EpgParserUtils.findProgramsForChannel(byTvgId, index).size)

        // Match by normalized channel name without tvgId
        val byName = IptvItem(name = "ES | La 1 FHD", group = "España", tvgId = null)
        assertEquals(2, EpgParserUtils.findProgramsForChannel(byName, index).size)
    }

    @Test
    fun extractM3uTvgUrlsSupportsMultipleFormats() {
        val header = """#EXTM3U url-tvg="https://epg.example.com/guide.xml.gz,https://backup.example.com/epg.xml" x-tvg-url='http://alt.example.com/tv.xml'"""
        val urls = EpgParserUtils.extractM3uTvgUrls(header)
        assertEquals(
            listOf(
                "https://epg.example.com/guide.xml.gz",
                "https://backup.example.com/epg.xml",
                "http://alt.example.com/tv.xml"
            ),
            urls
        )
    }

    @Test
    fun decodeBase64IfNeededDecodesValidBase64AndKeepsPlainText() {
        // "Telediario 2" -> "VGVsZWRpYXJpbyAy"
        assertEquals("Telediario 2", EpgParserUtils.decodeBase64IfNeeded("VGVsZWRpYXJpbyAy"))
        assertEquals("Noticias de la noche", EpgParserUtils.decodeBase64IfNeeded("Noticias de la noche"))
    }

    @Test
    fun parseTimestampHandlesXmltvIsoAndEpoch() {
        val utc = TimeZone.getTimeZone("UTC")
        val xmlMs = EpgParserUtils.parseTimestamp("20261129213000 +0000", utc)
        val isoMs = EpgParserUtils.parseTimestamp("2026-11-29 21:30:00", utc)
        val epochMs = EpgParserUtils.parseTimestamp("1795987800", utc)

        assertNotNull(xmlMs)
        assertEquals(xmlMs, isoMs)
        assertEquals(1795987800L * 1000L, epochMs)
    }
}
