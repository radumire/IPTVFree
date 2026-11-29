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

/**
 * Applies the active theme's full-screen background.
 * For solid color themes, preserves the exact flat background color.
 * For the Glass theme ("glass"), paints a smooth pre-blurred ambient bokeh & aurora backdrop
 * with warm amber, cool violet-slate, steel-blue glows, and subtle flowing light ribbons.
 */
fun Modifier.themeBackground(theme: AppThemeColors): Modifier {
    if (!theme.isGlass) {
        return this.background(parseHexColor(theme.bg))
    }
    return this.drawBehind {
        // Deep slate-navy atmospheric base (matching dark outer glass backdrop)
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF141B29),
                    Color(0xFF1E263B),
                    Color(0xFF151C2B)
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        )

        // Subtle sweeping luminous aurora light ribbons behind glass panels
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
                colors = listOf(
                    Color(0xFFFFC78E).copy(alpha = 0.14f),
                    Color(0xFFFFFFFF).copy(alpha = 0.10f),
                    Color(0xFF9AC2FF).copy(alpha = 0.14f)
                ),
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
                colors = listOf(
                    Color(0xFFFFB878).copy(alpha = 0.10f),
                    Color(0xFFDDE9FF).copy(alpha = 0.08f),
                    Color(0xFF7CA7E8).copy(alpha = 0.10f)
                ),
                start = Offset(0f, size.height),
                end = Offset(size.width, size.height * 0.4f)
            ),
            style = Stroke(width = size.minDimension * 0.032f, cap = StrokeCap.Round)
        )
    }
}

/**
 * Adds a frosted glass gradient sheen and thin specular white border when the Glass theme is active.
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
                Color(0xFFD6E6FF).copy(alpha = 0.75f)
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
                    Color(0xFFC5D5F0).copy(alpha = bottomAlpha)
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
    return this
        .background(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF28344E).copy(alpha = 0.44f),
                    Color(0xFF1A2338).copy(alpha = 0.34f)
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
        Color(0xFF1A2236).copy(alpha = 0.88f)
    } else {
        parseHexColor(theme.surface)
    }
}

fun glassModalBackgroundColor(theme: AppThemeColors): Color {
    return if (theme.isGlass) {
        Color(0xFF161E30).copy(alpha = 0.92f)
    } else {
        parseHexColor(theme.bg)
    }
}

fun glassFieldContainerColor(theme: AppThemeColors): Color {
    return if (theme.isGlass) {
        Color(0xFF0E1422).copy(alpha = 0.72f)
    } else {
        parseHexColor(theme.bg)
    }
}

fun glassBorderColor(theme: AppThemeColors, fallback: Color): Color {
    return if (theme.isGlass) Color.White.copy(alpha = 0.42f) else fallback
}
