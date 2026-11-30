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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
                            Color(0xFF160E28).copy(alpha = 0.40f),
                            Color(0xFF120A20).copy(alpha = 0.45f)
                        )
                    )
                )
                .border(
                    width = 0.8.dp,
                    color = Color(0xFFB07FEE).copy(alpha = 0.35f),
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
                                .background(Color(0xFF9B5FDE).copy(alpha = 0.20f))
                                .border(0.8.dp, Color(0xFFB07FEE).copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = badgeText,
                                color = Color(0xFFB07FEE),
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
                                .background(Color(0xFF9B5FDE).copy(alpha = 0.20f))
                                .border(0.8.dp, Color(0xFFB07FEE).copy(alpha = 0.35f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = Color(0xFFB07FEE),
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

fun playerGlassItemBg(isFocused: Boolean, isSelected: Boolean): Color {
    return when {
        isFocused -> Color(0xFF9B5FDE).copy(alpha = 0.40f)
        isSelected -> Color(0xFF9B5FDE).copy(alpha = 0.25f)
        else -> Color(0xFF9B5FDE).copy(alpha = 0.08f)
    }
}

fun playerGlassItemBorder(isFocused: Boolean, isSelected: Boolean): Color {
    return when {
        isFocused -> Color(0xFFD4B2FF)
        isSelected -> Color(0xFFB07FEE).copy(alpha = 0.65f)
        else -> Color(0xFFB07FEE).copy(alpha = 0.18f)
    }
}

@Composable
fun playerGlassTextFieldColors(
    accentColor: Color = Color(0xFFB07FEE)
): TextFieldColors {
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedContainerColor = Color(0xFF160E28).copy(alpha = 0.35f),
        unfocusedContainerColor = Color(0xFF160E28).copy(alpha = 0.22f),
        focusedBorderColor = accentColor,
        unfocusedBorderColor = Color(0xFFB07FEE).copy(alpha = 0.35f),
        focusedLabelColor = accentColor,
        unfocusedLabelColor = Color.LightGray.copy(alpha = 0.75f),
        cursorColor = accentColor
    )
}
