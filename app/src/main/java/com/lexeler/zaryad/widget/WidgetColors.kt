package com.lexeler.zaryad.widget

import androidx.compose.ui.graphics.Color

/**
 * Цвета виджета. Glance не использует MaterialTheme, поэтому держим зеркало
 * нужных токенов из [com.lexeler.zaryad.ui.theme]. Акцент (primary) берётся
 * динамически из выбранной темы — см. [com.lexeler.zaryad.ui.theme.accentForKey].
 */
internal val BgWidget = Color(0xFF0B0E13)
internal val SurfaceHighWidget = Color(0xFF1E2530)
internal val TextMain = Color(0xFFF2F5F7)
internal val TextDim = Color(0xFF9AA4B2)

/** Кольцо учёбы — фиксированный циан, совпадает с RingStudy в приложении. */
internal val RingStudyArgb = 0xFF36D6E7.toInt()

/** Цвет «грустной» серии при разряженном маскоте. */
internal val SadWidget = Color(0xFFFF5A5F)
