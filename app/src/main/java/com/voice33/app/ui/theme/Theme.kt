package com.voice33.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsControllerCompat

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryIndigo,
    onPrimary = TextPrimary,
    primaryContainer = PrimaryIndigoDark,
    onPrimaryContainer = PrimaryIndigoLight,
    secondary = PrimaryIndigoLight,
    onSecondary = TextPrimary,
    secondaryContainer = PrimaryIndigoDark,
    onSecondaryContainer = PrimaryIndigoLight,
    tertiary = AccentRed,
    onTertiary = TextPrimary,
    tertiaryContainer = Color(0xFFFF8A80),
    onTertiaryContainer = TextPrimary,
    error = AccentRed,
    onError = TextPrimary,
    errorContainer = Color(0xFFFF5252),
    onErrorContainer = TextPrimary,
    background = DarkBg1,
    onBackground = TextPrimary,
    surface = SurfaceDarkSecond,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceDark,
    onSurfaceVariant = TextSecondary,
    outline = BorderColor,
    outlineVariant = BorderColorLight,
    scrim = Color(0xFF000000)
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryIndigo,
    secondary = PrimaryIndigoLight,
    tertiary = AccentRed
)

@Composable
fun VoiceRoom33Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !darkTheme -> {
            val context = LocalContext.current
            dynamicLightColorScheme(context)
        }
        else -> DarkColorScheme
    }

    // Set icon system bars menjadi putih (light = false) karena semua halaman dark background
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowInsetsControllerCompat(window, view).apply {
                isAppearanceLightStatusBars = false      // ikon status bar putih
                isAppearanceLightNavigationBars = false  // ikon nav bar putih
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}