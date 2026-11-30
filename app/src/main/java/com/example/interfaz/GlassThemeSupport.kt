package com.example.interfaz

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.parseHexColor

private data class GlassPalette(
    val bgColors: List<Color>,
    val ribbon1Colors: List<Color>,
    val ribbon2Colors: List<Color>,
    val panelBottomTint: Color,
    val surfaceBarTop: Color,
    val surfaceBarBottom: Color,
    val dialogContainer: Color,
    val modalBg: Color,
    val fieldContainer: Color
)

private val DefaultGlassPalette = GlassPalette(
    bgColors = listOf(Color(0xFF141B29), Color(0xFF1E263B), Color(0xFF151C2B)),
    ribbon1Colors = listOf(
        Color(0xFFFFC78E).copy(alpha = 0.14f),
        Color(0xFFFFFFFF).copy(alpha = 0.10f),
        Color(0xFF9AC2FF).copy(alpha = 0.14f)
    ),
    ribbon2Colors = listOf(
        Color(0xFFFFB878).copy(alpha = 0.10f),
        Color(0xFFDDE9FF).copy(alpha = 0.08f),
        Color(0xFF7CA7E8).copy(alpha = 0.10f)
    ),
    panelBottomTint = Color(0xFFC5D5F0),
    surfaceBarTop = Color(0xFF28344E).copy(alpha = 0.44f),
    surfaceBarBottom = Color(0xFF1A2338).copy(alpha = 0.34f),
    dialogContainer = Color(0xFF1A2236).copy(alpha = 0.88f),
    modalBg = Color(0xFF161E30).copy(alpha = 0.92f),
    fieldContainer = Color(0xFF0E1422).copy(alpha = 0.72f)
)

private val BlueGlassPalette = GlassPalette(
    bgColors = listOf(Color(0xFF0A1630), Color(0xFF132C5C), Color(0xFF0B1A38)),
    ribbon1Colors = listOf(
        Color(0xFF60A5FA).copy(alpha = 0.16f),
        Color(0xFFFFFFFF).copy(alpha = 0.11f),
        Color(0xFF38BDF8).copy(alpha = 0.15f)
    ),
    ribbon2Colors = listOf(
        Color(0xFF3B82F6).copy(alpha = 0.12f),
        Color(0xFFBAE6FD).copy(alpha = 0.09f),
        Color(0xFF6366F1).copy(alpha = 0.11f)
    ),
    panelBottomTint = Color(0xFF93C5FD),
    surfaceBarTop = Color(0xFF1A3A70).copy(alpha = 0.46f),
    surfaceBarBottom = Color(0xFF0E2348).copy(alpha = 0.36f),
    dialogContainer = Color(0xFF102448).copy(alpha = 0.90f),
    modalBg = Color(0xFF0C1C3A).copy(alpha = 0.93f),
    fieldContainer = Color(0xFF071226).copy(alpha = 0.74f)
)

private val OrangeGlassPalette = GlassPalette(
    bgColors = listOf(Color(0xFF211108), Color(0xFF3A1D0D), Color(0xFF241209)),
    ribbon1Colors = listOf(
        Color(0xFFFB923C).copy(alpha = 0.16f),
        Color(0xFFFFF7ED).copy(alpha = 0.10f),
        Color(0xFFF59E0B).copy(alpha = 0.14f)
    ),
    ribbon2Colors = listOf(
        Color(0xFFEA580C).copy(alpha = 0.12f),
        Color(0xFFFED7AA).copy(alpha = 0.08f),
        Color(0xFFFBBF24).copy(alpha = 0.11f)
    ),
    panelBottomTint = Color(0xFFFDBA74),
    surfaceBarTop = Color(0xFF5A2A12).copy(alpha = 0.46f),
    surfaceBarBottom = Color(0xFF38190A).copy(alpha = 0.36f),
    dialogContainer = Color(0xFF33190B).copy(alpha = 0.90f),
    modalBg = Color(0xFF291409).copy(alpha = 0.93f),
    fieldContainer = Color(0xFF1A0C05).copy(alpha = 0.74f)
)

private fun glassPaletteFor(theme: AppThemeColors): GlassPalette {
    return when (theme.id) {
        "glass_blue" -> BlueGlassPalette
        "glass_orange" -> OrangeGlassPalette
        else -> DefaultGlassPalette
    }
}

fun glassPreviewTileBrush(theme: AppThemeColors): Brush {
    return when (theme.id) {
        "glass_blue" -> Brush.linearGradient(
            colors = listOf(Color(0xFF0A1630), Color(0xFF1B448A), Color(0xFF0F2550))
        )
        "glass_orange" -> Brush.linearGradient(
            colors = listOf(Color(0xFF241208), Color(0xFF8C3B10), Color(0xFF3A1C0C))
        )
        else -> Brush.linearGradient(
            colors = listOf(Color(0xFF141B29), Color(0xFF23304A), Color(0xFF182236))
        )
    }
}

/**
 * Applies the active theme's full-screen background.
 * For solid color themes, preserves the exact flat background color.
 * For Glass themes ("glass", "glass_blue", "glass_orange"), paints a smooth atmospheric gradient
 * with subtle flowing aurora light ribbons.
 */
fun Modifier.themeBackground(theme: AppThemeColors): Modifier {
    if (!theme.isGlass) {
        return this.background(parseHexColor(theme.bg))
    }
    val palette = glassPaletteFor(theme)
    return this.drawBehind {
        drawRect(
            brush = Brush.linearGradient(
                colors = palette.bgColors,
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        )

        val ribbon1 = Path().apply {
            moveTo(-size.width * 0.05f, size.height * 0.88f)
            cubicTo(
                size.width * 0.28f, size.height * 0.60f,
                size.width * 0.52f, size.height * 0.34f,
                size.width * 1.05f, size.height * 0.16f
            )
        }
        drawPath(
            path = ribbon1,
            brush = Brush.linearGradient(
                colors = palette.ribbon1Colors,
                start = Offset(0f, size.height),
                end = Offset(size.width, 0f)
            ),
            style = Stroke(width = size.minDimension * 0.045f, cap = StrokeCap.Round)
        )

        val ribbon2 = Path().apply {
            moveTo(size.width * 0.12f, size.height * 1.04f)
            cubicTo(
                size.width * 0.42f, size.height * 0.72f,
                size.width * 0.64f, size.height * 0.52f,
                size.width * 1.06f, size.height * 0.42f
            )
        }
        drawPath(
            path = ribbon2,
            brush = Brush.linearGradient(
                colors = palette.ribbon2Colors,
                start = Offset(0f, size.height),
                end = Offset(size.width, size.height * 0.4f)
            ),
            style = Stroke(width = size.minDimension * 0.032f, cap = StrokeCap.Round)
        )
    }
}

/**
 * Adds a frosted glass gradient sheen and thin specular white border when a Glass theme is active.
 * For non-glass themes, returns the modifier unchanged.
 */
fun Modifier.glassPanelOverlay(
    theme: AppThemeColors,
    shape: Shape,
    isFocused: Boolean = false,
    isSelected: Boolean = false,
    elevated: Boolean = false,
    borderWidth: Dp = 1.dp
): Modifier {
    if (!theme.isGlass) return this
    val palette = glassPaletteFor(theme)
    val topAlpha = when {
        isFocused -> 0.28f
        isSelected -> 0.24f
        elevated -> 0.22f
        else -> 0.16f
    }
    val bottomAlpha = when {
        isFocused -> 0.14f
        isSelected -> 0.11f
        elevated -> 0.09f
        else -> 0.06f
    }
    val borderBrush = if (isFocused) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.95f),
                palette.panelBottomTint.copy(alpha = 0.78f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.54f),
                Color.White.copy(alpha = 0.18f),
                Color.White.copy(alpha = 0.34f)
            )
        )
    }
    return this
        .background(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = topAlpha),
                    palette.panelBottomTint.copy(alpha = bottomAlpha)
                )
            ),
            shape = shape
        )
        .border(width = borderWidth, brush = borderBrush, shape = shape)
}

/**
 * Provides a frosted glass bar/panel background when Glass is active, or solid theme surface otherwise.
 */
fun Modifier.themeSurfaceBar(
    theme: AppThemeColors,
    shape: Shape,
    alpha: Float = 1f
): Modifier {
    if (!theme.isGlass) {
        return this.background(parseHexColor(theme.surface).copy(alpha = alpha), shape)
    }
    val palette = glassPaletteFor(theme)
    return this
        .background(
            brush = Brush.linearGradient(
                colors = listOf(
                    palette.surfaceBarTop,
                    palette.surfaceBarBottom
                )
            ),
            shape = shape
        )
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.14f)
                )
            ),
            shape = shape
        )
}

fun glassDialogContainerColor(theme: AppThemeColors): Color {
    return if (theme.isGlass) {
        glassPaletteFor(theme).dialogContainer
    } else {
        parseHexColor(theme.surface)
    }
}

fun glassModalBackgroundColor(theme: AppThemeColors): Color {
    return if (theme.isGlass) {
        glassPaletteFor(theme).modalBg
    } else {
        parseHexColor(theme.bg)
    }
}

fun glassFieldContainerColor(theme: AppThemeColors): Color {
    return if (theme.isGlass) {
        glassPaletteFor(theme).fieldContainer
    } else {
        parseHexColor(theme.bg)
    }
}

fun glassBorderColor(theme: AppThemeColors, fallback: Color): Color {
    return if (theme.isGlass) Color.White.copy(alpha = 0.42f) else fallback
}
