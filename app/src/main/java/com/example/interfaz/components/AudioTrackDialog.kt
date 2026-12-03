package com.example.interfaz.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import com.example.interfaz.viewmodel.PlayerViewModel
import kotlinx.coroutines.delay

@Composable
fun AudioTrackDialog(
    visible: Boolean,
    playerViewModel: PlayerViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(visible) {
        if (visible) {
            playerViewModel.refreshTracks()
        }
    }

    val audioTracksState by playerViewModel.audioTracks.collectAsState()
    val audioTracks = remember(visible, audioTracksState) {
        if (!visible) {
            emptyList()
        } else {
            val direct = playerViewModel.getTrackOptions(C.TRACK_TYPE_AUDIO)
            if (direct.isNotEmpty()) direct else audioTracksState
        }
    }

    val listState = rememberLazyListState()
    val initialFocusRequester = remember { FocusRequester() }
    val selectedIndex = remember(audioTracks) {
        audioTracks.indexOfFirst { it.isSelected }.coerceAtLeast(0)
    }

    LaunchedEffect(visible, selectedIndex, audioTracks.size) {
        if (visible && audioTracks.isNotEmpty()) {
            listState.scrollToItem(selectedIndex)
            delay(120L)
            try {
                initialFocusRequester.requestFocus()
            } catch (_: Exception) {}
        }
    }

    val palette = rememberPlayerThemePalette()

    PlayerGlassSidePanel(
        visible = visible,
        badgeText = "AUDIO",
        title = "Idioma de Audio",
        onDismiss = onDismiss,
        panelWidth = 320.dp,
        testTag = "audio_track_overlay",
        modifier = modifier
    ) {
        Text(
            text = if (audioTracks.isEmpty()) {
                "Sin pistas adicionales"
            } else {
                "${audioTracks.size} pistas disponibles"
            },
            color = Color.LightGray.copy(alpha = 0.70f),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (audioTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.accent.copy(alpha = 0.08f))
                    .padding(14.dp)
            ) {
                Text(
                    text = "No hay otras pistas de audio disponibles",
                    color = Color.LightGray,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                itemsIndexed(
                    items = audioTracks,
                    key = { index, track -> "${track.id}_$index" }
                ) { index, track ->
                    var isItemFocused by remember { mutableStateOf(false) }
                    val itemBg = playerGlassItemBg(isFocused = isItemFocused, isSelected = track.isSelected)
                    val itemBorderColor = playerGlassItemBorder(isFocused = isItemFocused, isSelected = track.isSelected)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("audio_track_item_$index")
                            .then(
                                if (index == selectedIndex) {
                                    Modifier.focusRequester(initialFocusRequester)
                                } else {
                                    Modifier
                                }
                            )
                            .tvCardFocusable(
                                shape = RoundedCornerShape(10.dp),
                                scaleFocused = 1.02f,
                                elevationFocused = 4.dp,
                                unfocusedBorderColor = itemBorderColor,
                                onFocusChange = { isItemFocused = it },
                                onClick = {
                                    playerViewModel.selectAudioTrack(track)
                                    onDismiss()
                                }
                            )
                            .background(itemBg)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    tint = if (track.isSelected) palette.accentLight else Color.LightGray.copy(alpha = 0.7f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = track.name,
                                    color = if (isItemFocused) TV_FOCUSED_TEXT else if (track.isSelected) palette.highlightText else Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (track.isSelected || isItemFocused) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (track.isSelected) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(palette.accentLight)
                                        .testTag("audio_track_active_dot_$index")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
