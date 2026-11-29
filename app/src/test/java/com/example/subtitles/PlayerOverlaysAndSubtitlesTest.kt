package com.example.subtitles

import android.app.Application
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.test.core.app.ApplicationProvider
import com.example.interfaz.components.AudioTrackDialog
import com.example.interfaz.components.PlayerCastOverlay
import com.example.interfaz.components.PlayerDrmOverlay
import com.example.interfaz.components.SubtitlePickerDialog
import com.example.interfaz.viewmodel.PlayerViewModel
import com.example.motor.player.PlayerRepository
import com.example.motor.player.TrackOption
import com.example.motor.subtitles.ExternalSubtitle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w640dp-h360dp-land")
class PlayerOverlaysAndSubtitlesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @After
    fun tearDown() {
        PlayerRepository.release()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun subtitlePickerOverlay_showsEmbeddedAndExternalTracksInCompactLandscapeViewportBothFilterStates() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = PlayerViewModel(app)
        viewModel.setSubtitleDialogueOnly(true)
        viewModel.testTrackOptionsOverride = emptyList<TrackOption>() to listOf(
            TrackOption(
                id = "none",
                name = "Desactivar",
                type = C.TRACK_TYPE_TEXT,
                groupIndex = -1,
                trackIndex = -1,
                isSelected = true,
                isNone = true
            ),
            TrackOption(
                id = "embedded_es",
                name = "Español (Integrado)",
                type = C.TRACK_TYPE_TEXT,
                groupIndex = 0,
                trackIndex = 0,
                isSelected = false
            ),
            TrackOption(
                id = "embedded_en",
                name = "Inglés (Integrado)",
                type = C.TRACK_TYPE_TEXT,
                groupIndex = 0,
                trackIndex = 1,
                isSelected = false
            )
        )
        viewModel.addExternalSubtitle(
            ExternalSubtitle(
                id = "os_101",
                url = "/tmp/sub_en.srt",
                label = "English · OpenSubtitles",
                language = "en",
                source = "OpenSubtitles"
            )
        )
        viewModel.addExternalSubtitle(
            ExternalSubtitle(
                id = "os_102",
                url = "/tmp/sub_es.srt",
                label = "Español · OpenSubtitles",
                language = "es",
                source = "OpenSubtitles"
            )
        )

        var dismissed = false

        composeTestRule.setContent {
            Box(modifier = Modifier.size(width = 640.dp, height = 360.dp)) {
                SubtitlePickerDialog(
                    visible = true,
                    playerViewModel = viewModel,
                    title = "Test Movie",
                    mediaType = "custom",
                    seriesTitle = null,
                    season = null,
                    episode = null,
                    src = "http://example.com/movie.mkv",
                    langSetting = "es",
                    headers = emptyMap(),
                    onDismiss = { dismissed = true },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("subtitle_picker_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dialogue_only_subtitle_toggle").assertIsDisplayed()

        // Scroll to Desactivar, Embedded tracks, and Online tracks with Dialogue-only ON
        composeTestRule.onNodeWithTag("subtitle_picker_list")
            .performScrollToNode(hasTestTag("subtitle_option_none"))
        composeTestRule.onNodeWithTag("subtitle_option_none").assertIsDisplayed()

        composeTestRule.onNodeWithTag("subtitle_picker_list")
            .performScrollToNode(hasTestTag("subtitle_stream_track_0"))
        composeTestRule.onNodeWithTag("subtitle_stream_track_0").assertIsDisplayed()
        composeTestRule.onNodeWithText("Español (Integrado)").assertIsDisplayed()

        composeTestRule.onNodeWithTag("subtitle_picker_list")
            .performScrollToNode(hasTestTag("subtitle_stream_track_1"))
        composeTestRule.onNodeWithTag("subtitle_stream_track_1").assertIsDisplayed()

        composeTestRule.onNodeWithTag("subtitle_picker_list")
            .performScrollToNode(hasTestTag("subtitle_online_item_0"))
        composeTestRule.onNodeWithTag("subtitle_online_item_0").assertIsDisplayed()
        composeTestRule.onNodeWithText("English · OpenSubtitles").assertIsDisplayed()

        composeTestRule.onNodeWithTag("subtitle_picker_list")
            .performScrollToNode(hasTestTag("subtitle_online_item_1"))
        composeTestRule.onNodeWithTag("subtitle_online_item_1").assertIsDisplayed()

        // Toggle Dialogue-only OFF and verify all tracks remain visible & reachable
        composeTestRule.onNodeWithTag("subtitle_picker_list")
            .performScrollToNode(hasTestTag("dialogue_only_subtitle_toggle"))
        composeTestRule.onNodeWithTag("dialogue_only_subtitle_toggle").performClick()
        composeTestRule.waitForIdle()
        assertFalse(viewModel.subtitleDialogueOnly.value)

        composeTestRule.onNodeWithTag("subtitle_picker_list")
            .performScrollToNode(hasTestTag("subtitle_stream_track_0"))
        composeTestRule.onNodeWithTag("subtitle_stream_track_0").assertIsDisplayed()

        // Clicking a translatable English online subtitle opens inner action panel inside same glass overlay
        composeTestRule.onNodeWithTag("subtitle_picker_list")
            .performScrollToNode(hasTestTag("subtitle_online_item_0"))
        composeTestRule.onNodeWithTag("subtitle_online_item_0").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("subtitle_action_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("subtitle_action_translate_es").assertIsDisplayed()
        composeTestRule.onNodeWithTag("subtitle_action_back").performScrollTo()
        composeTestRule.onNodeWithTag("subtitle_action_back").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("dialogue_only_subtitle_toggle").assertIsDisplayed()
        assertFalse(dismissed)
    }

    @Test
    fun playerViewModel_applyEmbeddedCueGroup_preservesBitmapFlagAcrossEmptyCues() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = PlayerViewModel(app)

        // When a bitmap track (PGS/VobSub/DVB) is active and an empty CueGroup arrives between lines,
        // embeddedHasBitmapCues must remain true so native SubtitleView is NOT hidden.
        viewModel.applyEmbeddedCueGroup(CueGroup(emptyList(), 0L), isBitmapTrackSelected = true)
        assertTrue(viewModel.embeddedHasBitmapCues.value)
        assertNull(viewModel.embeddedSubtitleText.value)

        // When a text cue arrives on a text track, text is captured and bitmap flag is false
        val textCue = Cue.Builder().setText("Hola,\n[suspira] ¿todo bien?").build()
        viewModel.applyEmbeddedCueGroup(CueGroup(listOf(textCue), 0L), isBitmapTrackSelected = false)
        assertFalse(viewModel.embeddedHasBitmapCues.value)
        assertEquals("Hola,\n[suspira] ¿todo bien?", viewModel.embeddedSubtitleText.value)

        // When empty cue arrives on a non-bitmap track, text clears and bitmap remains false
        viewModel.applyEmbeddedCueGroup(CueGroup(emptyList(), 0L), isBitmapTrackSelected = false)
        assertFalse(viewModel.embeddedHasBitmapCues.value)
        assertNull(viewModel.embeddedSubtitleText.value)
    }

    @Test
    fun audioTrackOverlay_rendersTracksAndDismissesOnSelection() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = PlayerViewModel(app)
        viewModel.testTrackOptionsOverride = listOf(
            TrackOption(id = "a1", name = "Español (EAC3)", type = C.TRACK_TYPE_AUDIO, groupIndex = 0, trackIndex = 0, isSelected = true),
            TrackOption(id = "a2", name = "English (AAC)", type = C.TRACK_TYPE_AUDIO, groupIndex = 1, trackIndex = 0, isSelected = false)
        ) to emptyList()

        var dismissed = false
        composeTestRule.setContent {
            Box(modifier = Modifier.size(width = 640.dp, height = 360.dp)) {
                AudioTrackDialog(
                    visible = true,
                    playerViewModel = viewModel,
                    onDismiss = { dismissed = true },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("audio_track_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_track_item_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_track_item_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("English (AAC)").assertIsDisplayed()

        composeTestRule.onNodeWithTag("audio_track_item_1").performClick()
        composeTestRule.waitForIdle()
        assertTrue(dismissed)
    }

    @Test
    fun drmAndCastOverlays_renderTranslucentSidePanelsAndHandleActions() {
        var drmVisible by mutableStateOf(true)
        var castVisible by mutableStateOf(false)
        var appliedLicense: String? = null

        composeTestRule.setContent {
            Box(modifier = Modifier.size(width = 640.dp, height = 360.dp)) {
                PlayerDrmOverlay(
                    visible = drmVisible,
                    activeDrmLicenseUrl = "https://initial.example/drm",
                    onApplyLicenseUrl = { appliedLicense = it },
                    onDismiss = { drmVisible = false },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                )
                PlayerCastOverlay(
                    visible = castVisible,
                    src = "http://example.com/live.ts",
                    title = "Canal Test",
                    mediaType = "live",
                    langSetting = "es",
                    headers = emptyMap(),
                    onDismiss = { castVisible = false },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drm_config_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drm_license_url_input").performTextReplacement("https://updated.example/widevine")
        composeTestRule.onNodeWithTag("drm_apply_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("https://updated.example/widevine", appliedLicense)
        assertFalse(drmVisible)

        castVisible = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cast_devices_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cast_overlay_list")
            .performScrollToNode(hasTestTag("cast_manual_ip_input"))
        composeTestRule.onNodeWithTag("cast_manual_ip_input").assertIsDisplayed()
    }
}
