package com.lexeler.zaryad.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Палитра «Заряд»: тёмный фон, неоновый акцент.
val Accent = Color(0xFFB5FF3A)
val AccentDim = Color(0xFF2A3318)
// Светлый и глубокий оттенки акцента — для градиентов и свечения (объём вместо плоской заливки).
val AccentBright = Color(0xFFD4FF7A)
val AccentDeep = Color(0xFF8FE01E)
val RingExercise = Color(0xFFB5FF3A)
val RingStudy = Color(0xFF36D6E7)
val RingTeeth = Color(0xFFFF4D8D)
val SportColor = Color(0xFFFFB23E)
val Sad = Color(0xFFFF5A5F)
val BgColor = Color(0xFF0B0E13)
// Глубина фона: тёплый верх → почти чёрный низ (мягкий градиент вместо плоской черноты).
val BgTop = Color(0xFF12161F)
val BgBottom = Color(0xFF080A0E)
val SurfaceColor = Color(0xFF151A21)
val SurfaceHigh = Color(0xFF1E2530)
// Верх карточки чуть светлее — лёгкий объём; тонкая граница даёт «стеклянную» чёткость.
val CardTop = Color(0xFF1C232E)
val CardStroke = Color(0x14FFFFFF)
val TextPrimary = Color(0xFFF2F5F7)
val TextSecondary = Color(0xFF9AA4B2)

// Альфа-токены для анимаций (см. DESIGN.md).
const val GlowAlpha = 0.18f   // свечение за полностью закрытым кольцом
const val TrackAlpha = 0.10f  // незаполненная дорожка кольца
const val PulseAlpha = 0.06f  // пульс активного таймера

/**
 * Акцентная тема. Меняет только три токена (primary / primaryContainer / акцент),
 * остальная тёмная база остаётся прежней.
 */
data class AccentTheme(
    val key: String,
    val name: String,
    val primary: Color,
    val dim: Color,
)

val AccentThemes: List<AccentTheme> = listOf(
    AccentTheme("lime", "Заряд", Color(0xFFB5FF3A), Color(0xFF2A3318)),
    AccentTheme("electric", "Электро", Color(0xFF38BEFF), Color(0xFF0A1E2A)),
    AccentTheme("plasma", "Плазма", Color(0xFFB448F7), Color(0xFF200A2E)),
    AccentTheme("solar", "Солнце", Color(0xFFFF8A20), Color(0xFF2A1500)),
    AccentTheme("pulse", "Пульс", Color(0xFFFF3A5E), Color(0xFF2A0012)),
)

val DefaultAccent: AccentTheme = AccentThemes[0]

/** Тема по ключу из настроек; неизвестный ключ → тема по умолчанию (Lime). */
fun accentForKey(key: String?): AccentTheme =
    AccentThemes.firstOrNull { it.key == key } ?: DefaultAccent

private fun colorSchemeFor(accent: AccentTheme) = darkColorScheme(
    primary = accent.primary,
    onPrimary = Color(0xFF071400),
    primaryContainer = accent.dim,
    onPrimaryContainer = accent.primary,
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
fun ZaryadTheme(
    accent: AccentTheme = DefaultAccent,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = colorSchemeFor(accent),
        typography = ZaryadTypography,
        content = content,
    )
}
