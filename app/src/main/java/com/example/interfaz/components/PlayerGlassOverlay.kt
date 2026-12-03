package com.example.interfaz.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class PlayerThemePalette(
    val accent: Color,
    val accentLight: Color,
    val focusBorder: Color,
    val highlightText: Color,
    val darkAccent: Color,
    val panelBgTop: Color,
    val panelBgBottom: Color,
    val dropdownBgTop: Color,
    val dropdownBgBottom: Color,
    val fieldContainerFocused: Color,
    val fieldContainerUnfocused: Color
)

@Composable
fun rememberPlayerThemePalette(accentOverride: Color? = null): PlayerThemePalette {
    val accent = if (accentOverride != null && accentOverride != Color.Unspecified) {
        accentOverride
    } else {
        LocalTvFocusAccent.current
    }
    val rawAccentLight = LocalTvFocusAccentLight.current
    val accentLight = if (accentOverride != null && accentOverride != Color.Unspecified && accentOverride != LocalTvFocusAccent.current) {
        lerp(accentOverride, Color.White, 0.25f)
    } else {
        rawAccentLight
    }
    val themeBg = LocalTvThemeBg.current
    val darkBase = lerp(Color(0xFF0A0D16), themeBg, 0.40f)
    val darkerBase = lerp(Color(0xFF070910), themeBg, 0.30f)
    return remember(accent, accentLight, themeBg) {
        PlayerThemePalette(
            accent = accent,
            accentLight = accentLight,
            focusBorder = lerp(accentLight, Color.White, 0.35f),
            highlightText = lerp(accentLight, Color.White, 0.32f),
            darkAccent = lerp(accent, Color.Black, 0.45f),
            panelBgTop = darkBase.copy(alpha = 0.40f),
            panelBgBottom = darkerBase.copy(alpha = 0.45f),
            dropdownBgTop = darkBase.copy(alpha = 0.88f),
            dropdownBgBottom = darkerBase.copy(alpha = 0.92f),
            fieldContainerFocused = darkBase.copy(alpha = 0.35f),
            fieldContainerUnfocused = darkBase.copy(alpha = 0.22f)
        )
    }
}

/**
 * Shared translucent glass overlay container matching PlayerChannelsOverlay.
 */
@Composable
fun PlayerGlassSidePanel(
    visible: Boolean,
    badgeText: String,
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    panelWidth: Dp = 340.dp,
    centered: Boolean = true,
    testTag: String? = null,
    headerActions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = rememberPlayerThemePalette()

    AnimatedVisibility(
        visible = visible,
        enter = if (centered) fadeIn() + scaleIn(initialScale = 0.94f) else fadeIn() + slideInHorizontally { it },
        exit = if (centered) fadeOut() + scaleOut(targetScale = 0.94f) else fadeOut() + slideOutHorizontally { it },
        modifier = modifier
    ) {
        val sizeAndPaddingModifier = if (centered) {
            Modifier
                .widthIn(max = panelWidth)
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .fillMaxHeight(0.88f)
                .padding(16.dp)
        } else {
            Modifier
                .width(panelWidth)
                .fillMaxHeight()
                .padding(top = 16.dp, bottom = 16.dp, end = 16.dp)
        }

        Box(
            modifier = sizeAndPaddingModifier
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.panelBgTop,
                            palette.panelBgBottom
                        )
                    )
                )
                .border(
                    width = 0.8.dp,
                    color = palette.accentLight.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(14.dp)
                )
                .pointerInput(Unit) {
                    detectTapGestures {
                        // Prevent taps inside the translucent panel from dismissing it
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.accent.copy(alpha = 0.20f))
                                .border(0.8.dp, palette.accentLight.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = badgeText,
                                color = palette.accentLight,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        headerActions?.invoke(this)
                        if (headerActions != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(palette.accent.copy(alpha = 0.20f))
                                .border(0.8.dp, palette.accentLight.copy(alpha = 0.35f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = palette.accentLight,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                content()
            }
        }
    }
}

@Composable
fun playerGlassItemBg(
    isFocused: Boolean,
    isSelected: Boolean,
    palette: PlayerThemePalette = rememberPlayerThemePalette()
): Color {
    return when {
        isFocused -> palette.accent.copy(alpha = 0.40f)
        isSelected -> palette.accent.copy(alpha = 0.25f)
        else -> palette.accent.copy(alpha = 0.08f)
    }
}

@Composable
fun playerGlassItemBorder(
    isFocused: Boolean,
    isSelected: Boolean,
    palette: PlayerThemePalette = rememberPlayerThemePalette()
): Color {
    return when {
        isFocused -> palette.focusBorder
        isSelected -> palette.accentLight.copy(alpha = 0.65f)
        else -> palette.accentLight.copy(alpha = 0.18f)
    }
}

@Composable
fun playerGlassTextFieldColors(
    accentColor: Color? = null,
    palette: PlayerThemePalette = rememberPlayerThemePalette()
): TextFieldColors {
    val effectiveAccent = accentColor ?: palette.accentLight
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedContainerColor = palette.fieldContainerFocused,
        unfocusedContainerColor = palette.fieldContainerUnfocused,
        focusedBorderColor = effectiveAccent,
        unfocusedBorderColor = palette.accentLight.copy(alpha = 0.35f),
        focusedLabelColor = effectiveAccent,
        unfocusedLabelColor = Color.LightGray.copy(alpha = 0.75f),
        cursorColor = effectiveAccent
    )
}
