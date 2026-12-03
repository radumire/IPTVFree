package com.example.interfaz.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SubtitlesOff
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import com.example.interfaz.viewmodel.PlayerViewModel
import com.example.motor.player.TrackOption
import com.example.motor.subtitles.ExternalSubtitle
import com.example.motor.tmdb.TmdbService
import kotlinx.coroutines.delay

@Composable
fun SubtitlePickerDialog(
    visible: Boolean,
    playerViewModel: PlayerViewModel,
    title: String,
    mediaType: String,
    seriesTitle: String?,
    season: Int?,
    episode: Int?,
    src: String,
    langSetting: String,
    headers: Map<String, String>,
    onDismiss: () -> Unit,
    onCloseControls: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var subForActionDialog by remember { mutableStateOf<ExternalSubtitle?>(null) }

    LaunchedEffect(visible) {
        if (visible) {
            playerViewModel.refreshTracks()
            if (mediaType == "movie" || mediaType == "series") {
                val isSeries = (mediaType == "series")
                val effectiveSeason = if (isSeries) (season ?: TmdbService.extractSeasonEpisode(title)?.season ?: 1) else null
                val effectiveEpisode = if (isSeries) (episode ?: TmdbService.extractSeasonEpisode(title)?.episode ?: 1) else null
                val effectiveTitle: String = if (isSeries) {
                    val base = if (!seriesTitle.isNullOrBlank()) seriesTitle else title
                    val cleanSeries = TmdbService.cleanSeriesName(base)
                    if (cleanSeries.isNotBlank()) cleanSeries else base
                } else {
                    val cleanMovie = TmdbService.cleanTitleAndExtractYear(title).title
                    if (cleanMovie.isNotBlank()) cleanMovie else title
                }
                playerViewModel.autoSearchSubtitlesIfNeeded(
                    title = effectiveTitle,
                    isSeries = isSeries,
                    season = effectiveSeason,
                    episode = effectiveEpisode,
                    videoUrl = src,
                    preferredLanguage = langSetting,
                    headers = headers,
                    mediaType = mediaType
                )
            }
        } else {
            subForActionDialog = null
        }
    }

    BackHandler(enabled = visible && subForActionDialog != null) {
        subForActionDialog = null
    }

    val subtitleTracks by playerViewModel.subtitleTracks.collectAsState()
    val externalSubtitles by playerViewModel.externalSubtitles.collectAsState()
    val selectedExternalSubtitle by playerViewModel.selectedExternalSubtitle.collectAsState()
    val downloadingSubtitleId by playerViewModel.downloadingSubtitleId.collectAsState()
    val isSearchingSubtitles by playerViewModel.isSearchingSubtitles.collectAsState()
    val subtitleSearchError by playerViewModel.subtitleSearchError.collectAsState()
    val subtitleDialogueOnly by playerViewModel.subtitleDialogueOnly.collectAsState()
    val subOffsetMs by playerViewModel.subtitleOffsetMs.collectAsState()

    val initialSearchQuery: String = remember(title, mediaType, seriesTitle) {
        if (mediaType == "series") {
            val base = if (!seriesTitle.isNullOrBlank()) seriesTitle else title
            val cleanSeries = TmdbService.cleanSeriesName(base)
            if (cleanSeries.isNotBlank()) cleanSeries else base
        } else {
            val cleanMovie = TmdbService.cleanTitleAndExtractYear(title).title
            if (cleanMovie.isNotBlank()) cleanMovie else title
        }
    }
    var searchQuery by remember(initialSearchQuery) { mutableStateOf(initialSearchQuery) }

    val triggerManualSearch: () -> Unit = {
        if (searchQuery.isNotBlank()) {
            val isSeries = mediaType == "series"
            val queryToUse = searchQuery.trim().ifBlank { initialSearchQuery }
            val effectiveSeason = if (isSeries) (season ?: TmdbService.extractSeasonEpisode(title)?.season ?: 1) else null
            val effectiveEpisode = if (isSeries) (episode ?: TmdbService.extractSeasonEpisode(title)?.episode ?: 1) else null
            playerViewModel.searchSubtitles(
                title = queryToUse,
                isSeries = isSeries,
                season = effectiveSeason,
                episode = effectiveEpisode,
                videoUrl = src,
                preferredLanguage = langSetting,
                headers = headers,
                mediaType = mediaType
            )
        }
    }

    val palette = rememberPlayerThemePalette()

    PlayerGlassSidePanel(
        visible = visible,
        badgeText = "SUBTÍTULOS",
        title = if (subForActionDialog != null) "Opciones de subtítulo" else "Subtítulos",
        onDismiss = {
            subForActionDialog = null
            onDismiss()
        },
        panelWidth = 360.dp,
        testTag = "subtitle_picker_overlay",
        modifier = modifier
    ) {
        val targetSub = subForActionDialog
        if (targetSub != null) {
            val focusRequesterFirstBtn = remember(targetSub.id) { FocusRequester() }

            LaunchedEffect(targetSub.id) {
                delay(120L)
                try {
                    focusRequesterFirstBtn.requestFocus()
                } catch (_: Exception) {}
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .testTag("subtitle_action_panel"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accent.copy(alpha = 0.14f))
                        .border(0.8.dp, palette.accentLight.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column {
                        Text(
                            text = targetSub.label,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Fuente: ${targetSub.source.uppercase()} · Idioma: ${targetSub.language.uppercase()}",
                            color = palette.highlightText,
                            fontSize = 11.sp
                        )
                    }
                }

                TvButton(
                    onClick = {
                        subForActionDialog = null
                        onDismiss()
                        onCloseControls()
                        playerViewModel.translateSubtitle(targetSub, "es")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("subtitle_action_translate_es"),
                    containerColor = Color(0xFF2E7D32).copy(alpha = 0.50f),
                    focusedContainerColor = Color(0xFF2E7D32).copy(alpha = 0.85f),
                    focusedBorderColor = Color(0xFF81C784),
                    unfocusedBorderColor = Color(0xFF81C784).copy(alpha = 0.40f),
                    shape = RoundedCornerShape(10.dp),
                    focusRequester = focusRequesterFirstBtn
                ) { isFocused ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "🇪🇸", fontSize = 16.sp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Traducir a Español",
                            color = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.SemiBold
                        )
                    }
                }

                TvButton(
                    onClick = {
                        subForActionDialog = null
                        onDismiss()
                        onCloseControls()
                        playerViewModel.translateSubtitle(targetSub, "ro")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("subtitle_action_translate_ro"),
                    containerColor = Color(0xFF0288D1).copy(alpha = 0.50f),
                    focusedContainerColor = Color(0xFF0288D1).copy(alpha = 0.85f),
                    focusedBorderColor = Color(0xFF4FC3F7),
                    unfocusedBorderColor = Color(0xFF4FC3F7).copy(alpha = 0.40f),
                    shape = RoundedCornerShape(10.dp)
                ) { isFocused ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "🇷🇴", fontSize = 16.sp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Traducir a Rumano",
                            color = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.SemiBold
                        )
                    }
                }

                TvButton(
                    onClick = {
                        subForActionDialog = null
                        onDismiss()
                        playerViewModel.selectExternalSubtitle(targetSub)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("subtitle_action_download_original"),
                    containerColor = palette.accent.copy(alpha = 0.18f),
                    unfocusedBorderColor = palette.accentLight.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(10.dp)
                ) { isFocused ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = null,
                            tint = if (isFocused) TV_FOCUSED_TEXT else palette.highlightText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Descargar Original (${targetSub.language.uppercase()})",
                            color = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                            fontSize = 13.sp,
                            fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.Medium
                        )
                    }
                }

                TvButton(
                    onClick = { subForActionDialog = null },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("subtitle_action_back"),
                    containerColor = TV_BUTTON_SECONDARY_BG,
                    shape = RoundedCornerShape(10.dp)
                ) { isFocused ->
                    Text(
                        text = "Volver",
                        color = if (isFocused) TV_FOCUSED_TEXT else Color.LightGray,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            val listState = rememberLazyListState()
            val toggleFocusRequester = remember { FocusRequester() }

            LaunchedEffect(visible) {
                if (visible) {
                    delay(120L)
                    try {
                        toggleFocusRequester.requestFocus()
                    } catch (_: Exception) {}
                }
            }
            val noneTrack = subtitleTracks.find { it.isNone } ?: TrackOption(
                id = "none",
                name = "Desactivar",
                type = C.TRACK_TYPE_TEXT,
                groupIndex = -1,
                trackIndex = -1,
                isSelected = subtitleTracks.all { !it.isSelected } && selectedExternalSubtitle == null,
                isNone = true
            )

            val isNoneSelected = (selectedExternalSubtitle == null) &&
                (subtitleTracks.find { it.isNone }?.isSelected == true || subtitleTracks.filter { !it.isNone }.all { !it.isSelected })

            val streamTracks = subtitleTracks.filter {
                !it.isNone &&
                    !it.id.startsWith("os_") && !it.id.startsWith("assrt_") && !it.id.startsWith("subcat_")
            }

            val onlineSubs = externalSubtitles

            val offsetText = when {
                subOffsetMs == 0L -> "0.0s (Sincronizado)"
                subOffsetMs > 0L -> "+${subOffsetMs / 1000.0}s"
                else -> "${subOffsetMs / 1000.0}s"
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("subtitle_picker_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                // 1. Search bar
                item(key = "subtitle_search_bar") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Buscar en Internet", fontSize = 11.5.sp) },
                            colors = playerGlassTextFieldColors(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { triggerManualSearch() }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("subtitle_search_input")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TvIconButton(
                            onClick = { if (!isSearchingSubtitles) triggerManualSearch() },
                            enabled = !isSearchingSubtitles,
                            containerColor = palette.accent.copy(alpha = 0.65f),
                            focusedContainerColor = palette.accentLight,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("subtitle_search_button")
                        ) {
                            if (isSearchingSubtitles) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Buscar subtítulos",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Search status / error
                if (subtitleSearchError != null) {
                    item(key = "subtitle_search_error") {
                        Text(
                            text = subtitleSearchError ?: "",
                            color = Color(0xFFFF8A80),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }

                if (isSearchingSubtitles) {
                    item(key = "subtitle_search_loading") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            CircularProgressIndicator(
                                color = palette.accentLight,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Buscando subtítulos automáticos...",
                                color = Color.LightGray,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }

                // 2. Dialogue-only / SDH filter toggle (initial TV focus lands here)
                item(key = "dialogue_only_toggle") {
                    var isToggleFocused by remember { mutableStateOf(false) }
                    val toggleBg = playerGlassItemBg(isFocused = isToggleFocused, isSelected = subtitleDialogueOnly)
                    val toggleBorder = playerGlassItemBorder(isFocused = isToggleFocused, isSelected = subtitleDialogueOnly)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("dialogue_only_subtitle_toggle")
                            .focusRequester(toggleFocusRequester)
                            .tvCardFocusable(
                                shape = RoundedCornerShape(10.dp),
                                scaleFocused = 1.02f,
                                elevationFocused = 4.dp,
                                unfocusedBorderColor = toggleBorder,
                                onFocusChange = { isToggleFocused = it },
                                onClick = { playerViewModel.toggleSubtitleDialogueOnlyPersistent() }
                            )
                            .background(toggleBg)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Solo diálogos (sin sonidos / SDH)",
                                    color = if (isToggleFocused) TV_FOCUSED_TEXT else Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Oculta [pájaros], (viento), música y efectos",
                                    color = Color.LightGray.copy(alpha = 0.72f),
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = subtitleDialogueOnly,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.accentLight,
                                    checkedTrackColor = palette.accentLight.copy(alpha = 0.45f),
                                    uncheckedThumbColor = Color.LightGray,
                                    uncheckedTrackColor = Color.White.copy(alpha = 0.15f)
                                )
                            )
                        }
                    }
                }

                // 3. Subtitle synchronization bar
                item(key = "subtitle_sync_bar") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accent.copy(alpha = 0.08f))
                            .border(0.8.dp, palette.accentLight.copy(alpha = 0.20f), RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Sincronización",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = offsetText,
                                color = if (subOffsetMs != 0L) palette.highlightText else Color.LightGray,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                -1000L to "-1s",
                                -500L to "-0.5s",
                                0L to "0s",
                                500L to "+0.5s",
                                1000L to "+1s"
                            ).forEach { (delta, label) ->
                                val isReset = delta == 0L
                                TvButton(
                                    onClick = {
                                        if (isReset) {
                                            playerViewModel.resetSubtitleOffset()
                                        } else {
                                            playerViewModel.adjustSubtitleOffset(delta)
                                        }
                                    },
                                    containerColor = if (isReset && subOffsetMs != 0L) {
                                        palette.accentLight.copy(alpha = 0.35f)
                                    } else {
                                        palette.accent.copy(alpha = 0.14f)
                                    },
                                    unfocusedBorderColor = palette.accentLight.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 36.dp)
                                        .let {
                                            if (isReset) it.testTag("subtitle_sync_reset_button") else it
                                        }
                                ) { isFocused ->
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = if (isReset || isFocused) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. None / Desactivar
                item(key = "subtitle_none_option") {
                    var isFocused by remember { mutableStateOf(false) }
                    val itemBg = playerGlassItemBg(isFocused = isFocused, isSelected = isNoneSelected)
                    val itemBorder = playerGlassItemBorder(isFocused = isFocused, isSelected = isNoneSelected)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("subtitle_option_none")
                            .tvCardFocusable(
                                shape = RoundedCornerShape(10.dp),
                                scaleFocused = 1.02f,
                                elevationFocused = 4.dp,
                                unfocusedBorderColor = itemBorder,
                                onFocusChange = { isFocused = it },
                                onClick = {
                                    playerViewModel.clearSelectedExternalSubtitle()
                                    playerViewModel.selectSubtitleTrack(noneTrack)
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.SubtitlesOff,
                                    contentDescription = null,
                                    tint = if (isNoneSelected) palette.accentLight else Color.LightGray.copy(alpha = 0.7f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Desactivar",
                                    color = if (isFocused) TV_FOCUSED_TEXT else if (isNoneSelected) palette.highlightText else Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (isNoneSelected || isFocused) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                            if (isNoneSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(palette.accentLight)
                                )
                            }
                        }
                    }
                }

                // 5. Embedded / Stream tracks
                if (streamTracks.isNotEmpty()) {
                    item(key = "header_stream_tracks") {
                        Text(
                            text = "Subtítulos del vídeo (${streamTracks.size})",
                            color = palette.accentLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                        )
                    }
                    itemsIndexed(
                        items = streamTracks,
                        key = { index, track -> "stream_${track.id}_$index" }
                    ) { index, track ->
                        val isStreamSelected = selectedExternalSubtitle == null && track.isSelected
                        var isFocused by remember { mutableStateOf(false) }
                        val itemBg = playerGlassItemBg(isFocused = isFocused, isSelected = isStreamSelected)
                        val itemBorder = playerGlassItemBorder(isFocused = isFocused, isSelected = isStreamSelected)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("subtitle_stream_track_$index")
                                .tvCardFocusable(
                                    shape = RoundedCornerShape(10.dp),
                                    scaleFocused = 1.02f,
                                    elevationFocused = 4.dp,
                                    unfocusedBorderColor = itemBorder,
                                    onFocusChange = { isFocused = it },
                                    onClick = {
                                        playerViewModel.clearSelectedExternalSubtitle()
                                        playerViewModel.selectSubtitleTrack(track)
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
                                        imageVector = Icons.Default.Subtitles,
                                        contentDescription = null,
                                        tint = if (isStreamSelected) palette.accentLight else Color.LightGray.copy(alpha = 0.7f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = track.name,
                                        color = if (isFocused) TV_FOCUSED_TEXT else if (isStreamSelected) palette.highlightText else Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = if (isStreamSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isStreamSelected) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(palette.accentLight)
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. Online subtitles found
                if (onlineSubs.isNotEmpty()) {
                    item(key = "header_online_subs") {
                        Text(
                            text = "Subtítulos encontrados (${onlineSubs.size})",
                            color = palette.accentLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                        )
                    }
                    itemsIndexed(
                        items = onlineSubs,
                        key = { index, sub -> "online_${sub.id}_$index" }
                    ) { index, sub ->
                        val isSubSelected = selectedExternalSubtitle?.id == sub.id
                        val isDownloading = downloadingSubtitleId == sub.id
                        val canTranslate = !sub.label.contains("Traducido") &&
                            !sub.language.lowercase().startsWith(if (langSetting.lowercase().startsWith("ro")) "ro" else "es")
                        var isFocused by remember { mutableStateOf(false) }
                        val itemBg = playerGlassItemBg(isFocused = isFocused, isSelected = isSubSelected)
                        val itemBorder = playerGlassItemBorder(isFocused = isFocused, isSelected = isSubSelected)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("subtitle_online_item_$index")
                                .tvCardFocusable(
                                    shape = RoundedCornerShape(10.dp),
                                    scaleFocused = 1.02f,
                                    elevationFocused = 4.dp,
                                    unfocusedBorderColor = itemBorder,
                                    onFocusChange = { isFocused = it },
                                    onClick = {
                                        if (!isDownloading) {
                                            if (canTranslate) {
                                                subForActionDialog = sub
                                            } else {
                                                playerViewModel.selectExternalSubtitle(sub)
                                                onDismiss()
                                            }
                                        }
                                    }
                                )
                                .background(itemBg)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isDownloading) {
                                    CircularProgressIndicator(
                                        color = palette.accentLight,
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.CloudDownload,
                                        contentDescription = null,
                                        tint = if (isSubSelected) palette.accentLight else Color.LightGray.copy(alpha = 0.7f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = sub.label,
                                        color = if (isFocused) TV_FOCUSED_TEXT else if (isSubSelected) palette.highlightText else Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = if (isSubSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Fuente: ${sub.source.uppercase()}${if (sub.isTranslated) " · Traducido" else ""}${if (sub.isHearingImpaired) if (subtitleDialogueOnly) " · SDH (filtrado)" else " · SDH" else ""}",
                                        color = Color.LightGray.copy(alpha = 0.65f),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (canTranslate) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = palette.accent.copy(alpha = 0.22f),
                                        border = BorderStroke(0.8.dp, palette.accentLight.copy(alpha = 0.5f)),
                                        modifier = Modifier.padding(start = 6.dp)
                                    ) {
                                        Text(
                                            text = "🌐 Traducir",
                                            color = palette.highlightText,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                } else if (isSubSelected) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(palette.accentLight)
                                    )
                                }
                            }
                        }
                    }
                }

                if (streamTracks.isEmpty() && onlineSubs.isEmpty()) {
                    item(key = "subtitle_empty_state") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.accent.copy(alpha = 0.08f))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "No hay otros subtítulos disponibles. ¡Busca arriba!",
                                color = Color.LightGray,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
