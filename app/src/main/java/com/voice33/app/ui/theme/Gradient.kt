package com.voice33.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Professional dark gradient background modifier
 * Creates a smooth gradient from dark blue to darker shades
 */
@Composable
fun Modifier.professionalDarkGradient(): Modifier {
    val gradient = Brush.verticalGradient(
        colors = listOf(
            DarkBg1,      // Top: #0F0F1E
            DarkBg2,      // Middle: #1A1A2E
            DarkBg3       // Bottom: #16213E
        )
    )
    return this.background(gradient)
}

/**
 * Alternative diagonal gradient for more modern look
 */
@Composable
fun Modifier.diagonalGradient(): Modifier {
    val gradient = Brush.linearGradient(
        colors = listOf(
            DarkBg1,
            DarkBg3,
            DarkBg2
        )
    )
    return this.background(gradient)
}

/**
 * Premium gradient with accent color
 */
@Composable
fun Modifier.premiumGradient(): Modifier {
    val gradient = Brush.linearGradient(
        colors = listOf(
            DarkBg1,
            DarkBg2,
            Color(0xFF161628)
        )
    )
    return this.background(gradient)
}

