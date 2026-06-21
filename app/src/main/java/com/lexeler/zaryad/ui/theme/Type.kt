package com.lexeler.zaryad.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val ZaryadTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 56.sp, letterSpacing = (-1).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 27.sp, letterSpacing = (-0.6).sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.1.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.6.sp),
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
