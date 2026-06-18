package com.lexeler.zaryad.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Палитра «Заряд»: тёмный фон, неоновый акцент.
val Accent = Color(0xFFB5FF3A)
val AccentDim = Color(0xFF2A3318)
val RingExercise = Color(0xFFB5FF3A)
val RingStudy = Color(0xFF36D6E7)
val RingTeeth = Color(0xFFFF4D8D)
val SportColor = Color(0xFFFFB23E)
val Sad = Color(0xFFFF5A5F)
val BgColor = Color(0xFF0B0E13)
val SurfaceColor = Color(0xFF151A21)
val SurfaceHigh = Color(0xFF1E2530)
val TextPrimary = Color(0xFFF2F5F7)
val TextSecondary = Color(0xFF9AA4B2)

private val ZaryadColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF071400),
    primaryContainer = AccentDim,
    onPrimaryContainer = Accent,
    secondary = RingStudy,
    onSecondary = Color(0xFF00211A),
    tertiary = RingTeeth,
    background = BgColor,
    onBackground = TextPrimary,
    surface = SurfaceColor,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = SurfaceColor,
    surfaceContainerHigh = SurfaceHigh,
    outline = Color(0xFF2C3440),
    outlineVariant = Color(0xFF222A34),
    error = Sad,
    onError = Color(0xFF1A0000),
)

@Composable
fun ZaryadTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ZaryadColors,
        typography = ZaryadTypography,
        content = content,
    )
}
