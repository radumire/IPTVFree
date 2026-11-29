package com.example.subtitles

import com.example.motor.config.JsonUtils
import com.example.motor.config.PlayerSettings
import com.example.motor.subtitles.ExternalSubtitle
import com.example.motor.subtitles.OpenSubtitlesProvider
import com.example.motor.subtitles.SubtitleMatcher
import com.example.motor.subtitles.SubtitleSearchRequest
import com.example.motor.subtitles.SubtitleSyncUtils
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SubtitleDialogueFilterTest {

    @Test
    fun filterDialogueOnlyText_removesPureEnvironmentAndSoundCues() {
        assertNull(SubtitleSyncUtils.filterDialogueOnlyText("[pájaros cantando]"))
        assertNull(SubtitleSyncUtils.filterDialogueOnlyText("(sopla el viento fuertemente)"))
        assertNull(SubtitleSyncUtils.filterDialogueOnlyText("[música dramática]\n(puerta cerrándose)"))
        assertNull(SubtitleSyncUtils.filterDialogueOnlyText("(\npájaros cantando\nde fondo\n)"))
        assertNull(SubtitleSyncUtils.filterDialogueOnlyText("【风声呼啸】"))
        assertNull(SubtitleSyncUtils.filterDialogueOnlyText("〈鸟鸣声〉"))
    }

    @Test
    fun filterDialogueOnlyText_removesMusicLyricsLines() {
        assertNull(SubtitleSyncUtils.filterDialogueOnlyText("♪ Somewhere over the rainbow ♪"))
        assertNull(SubtitleSyncUtils.filterDialogueOnlyText("♫ Música alegre ♫"))
        assertNull(SubtitleSyncUtils.filterDialogueOnlyText("# Feliz cumpleaños a ti #"))
    }

    @Test
    fun filterDialogueOnlyText_preservesDialogueInMixedAndInlineCues() {
        assertEquals(
            "- ¿Cómo estás?",
            SubtitleSyncUtils.filterDialogueOnlyText("- [ríe suavemente]\n- ¿Cómo estás?")
        )
        assertEquals(
            "Hola, ¿vienes mañana?",
            SubtitleSyncUtils.filterDialogueOnlyText("Hola, [tose] ¿vienes mañana?")
        )
        assertEquals(
            "¿Qué fue eso?",
            SubtitleSyncUtils.filterDialogueOnlyText("(trueno lejano) ¿Qué fue eso?")
        )
    }

    @Test
    fun filterDialogueOnlyText_stripsSdhSpeakerLabelsWhileKeepingNormalColonsAndTimes() {
        assertEquals(
            "Buenos días a todos.",
            SubtitleSyncUtils.filterDialogueOnlyText("JUAN: Buenos días a todos.")
        )
        assertEquals(
            "- ¡No puede ser!",
            SubtitleSyncUtils.filterDialogueOnlyText("- MARÍA: ¡No puede ser!")
        )
        assertEquals(
            "Son las 10:30 de la mañana.",
            SubtitleSyncUtils.filterDialogueOnlyText("Son las 10:30 de la mañana.")
        )
        assertEquals(
            "Nota: mañana salimos temprano.",
            SubtitleSyncUtils.filterDialogueOnlyText("Nota: mañana salimos temprano.")
        )
    }

    @Test
    fun containsSdhMarker_detectsSdhTagsWithoutFalsePositives() {
        assertTrue(SubtitleMatcher.containsSdhMarker("Big.Girls.2024.1080p.SDH.srt"))
        assertTrue(SubtitleMatcher.containsSdhMarker("Movie.2024.hearing_impaired.es.srt"))
        assertTrue(SubtitleMatcher.containsSdhMarker("Pelicula.2024.sordos.srt"))
        assertTrue(SubtitleMatcher.containsSdhMarker("Movie.2024.HI.srt"))
        assertTrue(SubtitleMatcher.containsSdhMarker("Movie.2024.[hi].srt"))
        assertTrue(SubtitleMatcher.containsSdhMarker("Movie.2024.(CC).srt"))

        assertFalse(SubtitleMatcher.containsSdhMarker("Hi.Mom.2021.1080p.WEB-DL.srt"))
        assertFalse(SubtitleMatcher.containsSdhMarker("El.Cid.S01E01.1080p.srt"))
        assertFalse(SubtitleMatcher.containsSdhMarker("Inception.2010.Spanish.srt"))
    }

    @Test
    fun calculateScore_prefersNonSdhWithinSameLanguageAndRespectsPreferredLanguage() {
        val request = SubtitleSearchRequest(
            title = "Inception",
            isSeries = false,
            year = 2010,
            preferredLanguage = "es"
        )
        val cleanEs = ExternalSubtitle(
            id = "os_1",
            url = "https://example.com/1",
            label = "Español · OpenSubtitles",
            language = "es",
            source = "OpenSubtitles",
            displayTitle = "Inception",
            year = 2010,
            isHearingImpaired = false
        )
        val sdhEs = cleanEs.copy(
            id = "os_2",
            label = "Español · OpenSubtitles (SDH)",
            isHearingImpaired = true
        )
        val cleanEn = cleanEs.copy(
            id = "os_3",
            label = "Inglés · OpenSubtitles",
            language = "en",
            isHearingImpaired = false
        )

        val cleanEsScore = SubtitleMatcher.calculateScore(cleanEs, request)
        val sdhEsScore = SubtitleMatcher.calculateScore(sdhEs, request)
        val cleanEnScore = SubtitleMatcher.calculateScore(cleanEn, request)

        assertTrue(
            "Non-SDH ($cleanEsScore) must rank higher than SDH ($sdhEsScore) in the same language",
            cleanEsScore > sdhEsScore
        )
        assertTrue(
            "Preferred language SDH ($sdhEsScore) must still beat non-preferred language clean ($cleanEnScore)",
            sdhEsScore > cleanEnScore
        )
    }

    @Test
    fun openSubtitlesProvider_flagsHearingImpairedEntries() {
        val json = """
            {
              "data": [
                {
                  "id": "101",
                  "attributes": {
                    "language": "es",
                    "hearing_impaired": true,
                    "release": "Inception.2010.1080p.BluRay.SDH",
                    "feature_details": {
                      "title": "Inception",
                      "year": 2010
                    },
                    "files": [
                      { "file_id": 1001, "file_name": "Inception.2010.es.SDH.srt" }
                    ]
                  }
                },
                {
                  "id": "102",
                  "attributes": {
                    "language": "es",
                    "hearing_impaired": false,
                    "release": "Inception.2010.1080p.BluRay",
                    "feature_details": {
                      "title": "Inception",
                      "year": 2010
                    },
                    "files": [
                      { "file_id": 1002, "file_name": "Inception.2010.es.srt" }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val provider = OpenSubtitlesProvider(apiKeyProvider = { "dummy" })
        val request = SubtitleSearchRequest(title = "Inception", year = 2010, preferredLanguage = "es")
        val results = provider.parseSearchResponse(json, request, "dummy", isHashMatch = false)

        assertEquals(2, results.size)
        val sdhItem = results.first { it.fileId == 1001L }
        val cleanItem = results.first { it.fileId == 1002L }

        assertTrue(sdhItem.isHearingImpaired)
        assertTrue(sdhItem.label.contains("(SDH)"))
        assertFalse(cleanItem.isHearingImpaired)
        assertFalse(cleanItem.label.contains("(SDH)"))
    }

    @Test
    fun playerSettings_defaultsSubtitleDialogueOnlyTrueOnUpgrade() {
        val legacySettings = JsonUtils.settingsFromJson("""{"lang":"es","subtitles":true}""")
        assertTrue(legacySettings.subtitleDialogueOnly)

        val disabledJson = JsonUtils.settingsToJson(PlayerSettings(subtitleDialogueOnly = false))
        val parsedDisabled = JsonUtils.settingsFromJson(disabledJson)
        assertFalse(parsedDisabled.subtitleDialogueOnly)
    }
}
