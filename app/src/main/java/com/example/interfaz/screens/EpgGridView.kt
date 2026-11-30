package com.example.interfaz.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.interfaz.AppThemeColors
import com.example.interfaz.ParentalControl
import com.example.interfaz.components.TV_BUTTON_SECONDARY_BG
import com.example.interfaz.components.TV_FOCUSED_TEXT
import com.example.interfaz.components.TvButton
import com.example.interfaz.components.rememberTvInitialFocusRequester
import com.example.interfaz.components.tvCardFocusable
import com.example.interfaz.glassBorderColor
import com.example.interfaz.glassDialogContainerColor
import com.example.interfaz.glassPanelOverlay
import com.example.motor.config.PlayerSettings
import com.example.motor.db.IptvItem
import com.example.motor.epg.EpgIndex
import com.example.motor.epg.EpgParserUtils
import com.example.motor.epg.EpgProgram
import com.example.parseHexColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class ChannelEpgRow(
    val channel: IptvItem,
    val programs: List<EpgProgram>,
    val liveProgram: EpgProgram?,
    val isLocked: Boolean
)

private sealed interface EpgGridEntry {
    val stableKey: String

    data class ChannelHeader(
        override val stableKey: String,
        val row: ChannelEpgRow
    ) : EpgGridEntry

    data class ProgramTile(
        override val stableKey: String,
        val channel: IptvItem,
        val program: EpgProgram,
        val isLocked: Boolean
    ) : EpgGridEntry

    data class EmptyChannelTile(
        override val stableKey: String,
        val channel: IptvItem,
        val isLocked: Boolean
    ) : EpgGridEntry
}

@Composable
fun EpgGridView(
    channels: List<IptvItem>,
    categoryTitle: String,
    epgIndex: EpgIndex,
    isLoadingEpg: Boolean,
    epgError: String?,
    settings: PlayerSettings,
    isParentalUnlocked: Boolean,
    favoriteChannelKeys: Set<String>,
    theme: AppThemeColors,
    onRefreshEpg: () -> Unit,
    onPlayChannel: (IptvItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAllDay by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var selectedProgramDetail by remember { mutableStateOf<Pair<IptvItem, EpgProgram>?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val accentColor = parseHexColor(theme.accent)
    val accentLightColor = parseHexColor(theme.accentLight)
    val surfaceColor = parseHexColor(theme.surface)
    val cardColor = parseHexColor(theme.card)

    val gridEntries by produceState<List<EpgGridEntry>>(
        initialValue = emptyList(),
        channels,
        epgIndex,
        nowMillis,
        showAllDay,
        settings.parentalEnabled,
        isParentalUnlocked
    ) {
        value = withContext(Dispatchers.Default) {
            val rows = channels.mapIndexed { idx, channel ->
                val allToday = EpgParserUtils.findProgramsForChannel(channel, epgIndex)
                val visiblePrograms = if (showAllDay) {
                    allToday
                } else {
                    allToday.filter { it.isUpcomingOrLiveAt(nowMillis) }
                }
                val live = allToday.firstOrNull { it.isLiveAt(nowMillis) }
                val isLocked = settings.parentalEnabled &&
                    ParentalControl.isChannelRestricted(channel, settings) &&
                    !isParentalUnlocked
                val baseKey = "${idx}_${channel.name}_${channel.stalkerCmd ?: ""}_${channel.url ?: ""}"
                Triple(baseKey, ChannelEpgRow(channel, visiblePrograms, live, isLocked), visiblePrograms)
            }

            // Show channels with EPG programs first so user immediately sees rich schedules
            val sortedRows = if (!epgIndex.isEmpty()) {
                rows.sortedByDescending { it.third.isNotEmpty() }
            } else {
                rows
            }

            val entries = ArrayList<EpgGridEntry>(sortedRows.size * 4)
            for ((baseKey, row, visiblePrograms) in sortedRows) {
                entries.add(
                    EpgGridEntry.ChannelHeader(
                        stableKey = "hdr_$baseKey",
                        row = row
                    )
                )
                if (visiblePrograms.isNotEmpty()) {
                    visiblePrograms.forEachIndexed { pIdx, prog ->
                        entries.add(
                            EpgGridEntry.ProgramTile(
                                stableKey = "prg_${baseKey}_${pIdx}_${prog.startMillis}",
                                channel = row.channel,
                                program = prog,
                                isLocked = row.isLocked
                            )
                        )
                    }
                } else {
                    entries.add(
                        EpgGridEntry.EmptyChannelTile(
                            stableKey = "empty_$baseKey",
                            channel = row.channel,
                            isLocked = row.isLocked
                        )
                    )
                }
            }
            entries
        }
    }

    val dayHeader = remember(nowMillis) { EpgParserUtils.formatDayHeader(nowMillis) }
    val timeHeader = remember(nowMillis) { EpgParserUtils.formatTime(nowMillis) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 8.dp)
    ) {
        // EPG Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .then(
                    if (theme.isGlass) {
                        Modifier.glassPanelOverlay(
                            theme = theme,
                            shape = RoundedCornerShape(12.dp),
                            elevated = true
                        )
                    } else {
                        Modifier
                            .background(surfaceColor, RoundedCornerShape(12.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    }
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "Guía de programación EPG",
                        tint = accentLightColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Guía EPG · $categoryTitle",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$dayHeader · $timeHeader",
                        color = accentLightColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TvButton(
                    onClick = { showAllDay = !showAllDay },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("epg_filter_toggle_button"),
                    containerColor = if (showAllDay) accentColor.copy(alpha = 0.85f) else cardColor.copy(alpha = 0.65f),
                    focusedContainerColor = accentColor.copy(alpha = 0.40f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) { isFocused ->
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showAllDay) "Todo el día" else "Ahora y próximos",
                        color = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                TvButton(
                    onClick = onRefreshEpg,
                    enabled = !isLoadingEpg,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("epg_refresh_button"),
                    containerColor = cardColor.copy(alpha = 0.65f),
                    focusedContainerColor = accentColor.copy(alpha = 0.40f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) { isFocused ->
                    if (isLoadingEpg) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = if (isFocused) TV_FOCUSED_TEXT else accentLightColor,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Actualizar guía EPG",
                            tint = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isLoadingEpg) "Cargando..." else "Actualizar",
                        color = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (isLoadingEpg && epgIndex.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(surfaceColor.copy(alpha = if (theme.isGlass) 0.40f else 0.70f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = accentLightColor)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Descargando programación del día...",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Consultando horarios EPG del proveedor",
                        color = Color.LightGray,
                        fontSize = 12.sp
                    )
                }
            }
        } else if (channels.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(surfaceColor.copy(alpha = if (theme.isGlass) 0.40f else 0.70f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No hay canales en esta categoría",
                    color = Color.Gray,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            if (!epgError.isNullOrBlank() && epgIndex.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(1.dp, accentLightColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = accentLightColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = epgError,
                        color = Color.White,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 215.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("epg_grid"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(
                    items = gridEntries,
                    key = { it.stableKey },
                    span = { entry ->
                        when (entry) {
                            is EpgGridEntry.ChannelHeader,
                            is EpgGridEntry.EmptyChannelTile -> GridItemSpan(maxLineSpan)
                            is EpgGridEntry.ProgramTile -> GridItemSpan(1)
                        }
                    }
                ) { entry ->
                    when (entry) {
                        is EpgGridEntry.ChannelHeader -> {
                            val ch = entry.row.channel
                            val isFav = favoriteChannelKeys.contains(ch.name) ||
                                (ch.url != null && favoriteChannelKeys.contains(ch.url))
                            EpgChannelHeaderRow(
                                row = entry.row,
                                isFavorite = isFav,
                                nowMillis = nowMillis,
                                theme = theme,
                                onClick = { onPlayChannel(ch) }
                            )
                        }
                        is EpgGridEntry.ProgramTile -> {
                            EpgProgramCell(
                                channel = entry.channel,
                                program = entry.program,
                                isLocked = entry.isLocked,
                                nowMillis = nowMillis,
                                theme = theme,
                                onClick = {
                                    if (entry.isLocked) {
                                        onPlayChannel(entry.channel)
                                    } else {
                                        selectedProgramDetail = entry.channel to entry.program
                                    }
                                }
                            )
                        }
                        is EpgGridEntry.EmptyChannelTile -> {
                            EpgEmptyScheduleRow(
                                channel = entry.channel,
                                isLocked = entry.isLocked,
                                theme = theme,
                                onClick = { onPlayChannel(entry.channel) }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedProgramDetail?.let { (channel, program) ->
        EpgProgramDetailDialog(
            channel = channel,
            program = program,
            nowMillis = nowMillis,
            theme = theme,
            onPlayChannel = {
                selectedProgramDetail = null
                onPlayChannel(channel)
            },
            onDismiss = { selectedProgramDetail = null }
        )
    }
}

@Composable
private fun EpgChannelHeaderRow(
    row: ChannelEpgRow,
    isFavorite: Boolean,
    nowMillis: Long,
    theme: AppThemeColors,
    onClick: () -> Unit
) {
    val channel = row.channel
    val accentColor = parseHexColor(theme.accent)
    val accentLightColor = parseHexColor(theme.accentLight)
    val surfaceColor = parseHexColor(theme.surface)
    var isFocused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .padding(top = 4.dp)
            .testTag("epg_channel_header_${channel.name}")
            .tvCardFocusable(
                shape = RoundedCornerShape(10.dp),
                scaleFocused = 1.015f,
                unfocusedBackgroundColor = surfaceColor.copy(alpha = if (theme.isGlass) 0.55f else 0.90f),
                focusedBackgroundColor = accentColor.copy(alpha = 0.35f),
                unfocusedBorderColor = glassBorderColor(theme, Color.White.copy(alpha = 0.14f)),
                focusedBorderColor = accentColor,
                onFocusChange = { isFocused = it },
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            if (!channel.logo.isNullOrBlank()) {
                AsyncImage(
                    model = channel.logo,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Tv,
                    contentDescription = channel.name,
                    tint = Color.LightGray,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!channel.tvgChno.isNullOrBlank()) {
                    Text(
                        text = "${channel.tvgChno} · ",
                        color = accentLightColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = channel.name,
                    color = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isFavorite) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Canal favorito",
                        tint = Color(0xFFFFD700),
                        modifier = Modifier.size(13.dp)
                    )
                }
                if (row.isLocked) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Canal bloqueado",
                        tint = accentLightColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            val live = row.liveProgram
            if (live != null && !row.isLocked) {
                Text(
                    text = "Ahora (${live.formattedTimeRange()}): ${live.title}",
                    color = if (isFocused) TV_FOCUSED_TEXT else accentLightColor,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = channel.group.ifBlank { "General" },
                    color = if (isFocused) TV_FOCUSED_TEXT else Color.LightGray,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(accentColor.copy(alpha = if (isFocused) 0.90f else 0.28f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Ver ${channel.name}",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Ver",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun EpgProgramCell(
    channel: IptvItem,
    program: EpgProgram,
    isLocked: Boolean,
    nowMillis: Long,
    theme: AppThemeColors,
    onClick: () -> Unit
) {
    val accentColor = parseHexColor(theme.accent)
    val accentLightColor = parseHexColor(theme.accentLight)
    val cardColor = parseHexColor(theme.card)
    val isLive = program.isLiveAt(nowMillis)
    val isPast = program.endMillis <= nowMillis
    var isFocused by remember { mutableStateOf(false) }

    val unfocusedBg = when {
        isLive -> accentColor.copy(alpha = if (theme.isGlass) 0.28f else 0.24f)
        isPast -> cardColor.copy(alpha = 0.35f)
        else -> cardColor.copy(alpha = 0.60f)
    }
    val unfocusedBorder = when {
        isLive -> accentLightColor.copy(alpha = 0.85f)
        else -> glassBorderColor(theme, Color.White.copy(alpha = 0.12f))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(106.dp)
            .testTag("epg_program_card_${channel.name}_${program.startMillis}")
            .tvCardFocusable(
                shape = RoundedCornerShape(10.dp),
                scaleFocused = 1.03f,
                unfocusedBackgroundColor = unfocusedBg,
                focusedBackgroundColor = accentColor.copy(alpha = 0.38f),
                unfocusedBorderColor = unfocusedBorder,
                focusedBorderColor = accentColor,
                onFocusChange = { isFocused = it },
                onClick = onClick
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = program.formattedTimeRange(),
                color = if (isFocused) TV_FOCUSED_TEXT else if (isLive) accentLightColor else Color(0xFFD1D5DB),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )

            if (isLive) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "EN DIRECTO",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            } else if (!isPast) {
                val minsUntil = ((program.startMillis - nowMillis) / 60_000L).coerceAtLeast(1L)
                val label = if (minsUntil < 60L) {
                    "En ${minsUntil}m"
                } else {
                    "En ${minsUntil / 60L}h"
                }
                Text(
                    text = label,
                    color = if (isFocused) TV_FOCUSED_TEXT else Color.LightGray,
                    fontSize = 10.sp
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (isLocked) "Programa protegido" else program.title,
                color = if (isFocused) TV_FOCUSED_TEXT else if (isPast) Color.LightGray else Color.White,
                fontSize = 12.sp,
                fontWeight = if (isLive || isFocused) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 15.sp
            )
            val subtitle = when {
                isLocked -> "Pulsa para introducir PIN"
                program.description.isNotBlank() -> program.description
                !program.category.isNullOrBlank() -> program.category
                else -> ""
            }
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = if (isFocused) TV_FOCUSED_TEXT.copy(alpha = 0.85f) else Color(0xFF9CA3AF),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isLive) {
            val progress = program.progressAt(nowMillis)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(accentLightColor)
                )
            }
        } else {
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun EpgEmptyScheduleRow(
    channel: IptvItem,
    isLocked: Boolean,
    theme: AppThemeColors,
    onClick: () -> Unit
) {
    val cardColor = parseHexColor(theme.card)
    val accentColor = parseHexColor(theme.accent)
    var isFocused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .tvCardFocusable(
                shape = RoundedCornerShape(8.dp),
                scaleFocused = 1.01f,
                unfocusedBackgroundColor = cardColor.copy(alpha = 0.35f),
                focusedBackgroundColor = accentColor.copy(alpha = 0.25f),
                unfocusedBorderColor = glassBorderColor(theme, Color.White.copy(alpha = 0.08f)),
                focusedBorderColor = accentColor,
                onFocusChange = { isFocused = it },
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = if (isLocked) {
                "Canal protegido por Control Parental"
            } else {
                "Sin programación EPG publicada hoy para ${channel.name} · Pulsa para ver el canal"
            },
            color = if (isFocused) TV_FOCUSED_TEXT else Color(0xFF9CA3AF),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EpgProgramDetailDialog(
    channel: IptvItem,
    program: EpgProgram,
    nowMillis: Long,
    theme: AppThemeColors,
    onPlayChannel: () -> Unit,
    onDismiss: () -> Unit
) {
    val initialFocusRequester = rememberTvInitialFocusRequester(100L)
    val accentColor = parseHexColor(theme.accent)
    val accentLightColor = parseHexColor(theme.accentLight)
    val isLive = program.isLiveAt(nowMillis)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f)),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .widthIn(min = 420.dp, max = 560.dp)
                    .padding(24.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = glassDialogContainerColor(theme)
                ),
                border = BorderStroke(1.5.dp, glassBorderColor(theme, accentColor.copy(alpha = 0.5f)))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!channel.logo.isNullOrBlank()) {
                                AsyncImage(
                                    model = channel.logo,
                                    contentDescription = channel.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Tv,
                                    contentDescription = channel.name,
                                    tint = Color.LightGray
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = channel.name,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${program.formattedTimeRange()}${if (!program.category.isNullOrBlank()) " · ${program.category}" else ""}",
                                color = accentLightColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (isLive) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accentColor)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "EN DIRECTO",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = program.title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    if (isLive) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val progress = program.progressAt(nowMillis)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(accentLightColor)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp, max = 180.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = program.description.ifBlank {
                                "Sin descripción adicional disponible para este programa."
                            },
                            color = Color(0xFFD1D5DB),
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TvButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("epg_detail_close_button"),
                            containerColor = TV_BUTTON_SECONDARY_BG,
                            shape = RoundedCornerShape(10.dp)
                        ) { isFocused ->
                            Text(
                                text = "Cerrar",
                                color = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        TvButton(
                            onClick = onPlayChannel,
                            focusRequester = initialFocusRequester,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("epg_detail_play_button"),
                            containerColor = accentColor,
                            shape = RoundedCornerShape(10.dp)
                        ) { isFocused ->
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Ver canal",
                                color = if (isFocused) TV_FOCUSED_TEXT else Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
