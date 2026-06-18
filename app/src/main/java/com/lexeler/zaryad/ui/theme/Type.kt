package com.lexeler.zaryad.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val ZaryadTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 56.sp, letterSpacing = (-1).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.5.sp),
)

// Крупные моноширинные стили для цифр. tnum — цифры не «дёргаются» при анимации.
// Material3 Typography не даёт свободных слотов, поэтому держим их отдельными константами.
val DisplayTimer = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 64.sp,
    letterSpacing = (-2).sp,
    fontFeatureSettings = "tnum",
)
val NumberXL = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 44.sp,
    letterSpacing = (-1).sp,
    fontFeatureSettings = "tnum",
)
