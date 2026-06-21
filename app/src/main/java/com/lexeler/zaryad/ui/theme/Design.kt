package com.lexeler.zaryad.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Единый язык поверхностей и акцентов «Заряд»: глубина через градиенты,
// мягкое свечение под акцентом, тонкие границы вместо плоских заливок.

/** Фон экрана: тёплая глубина сверху, почти чёрный снизу. */
val ScreenBackground: Brush = Brush.verticalGradient(
    0f to BgTop,
    0.45f to BgColor,
    1f to BgBottom,
)

/** Градиент карточки: верх чуть светлее — лёгкий объём. */
val CardBrush: Brush = Brush.verticalGradient(listOf(CardTop, SurfaceColor))

// --- «Жидкое стекло» ---

/** Полупрозрачная заливка стеклянной карточки (сквозь неё проступает свет фона). */
val GlassFill: Color = Color(0xD11B232E)

/** Блик-кромка стекла: ярче сверху, гаснет книзу. */
val GlassBorder: Brush = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.02f)),
)

/** Верхний «глянец» стекла — тонкая засветка по верхнему краю. */
val GlassSheen: Brush = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.07f),
    0.45f to Color.Transparent,
)

/**
 * Фон экрана со «светом»: тёмный градиент + два мягких цветных ореола (акцент сверху-справа,
 * холодный снизу-слева). За полупрозрачным стеклом карточек это даёт ощущение преломления.
 */
fun Modifier.screenBackground(accent: Color): Modifier = this.drawBehind {
    drawRect(
        Brush.verticalGradient(0f to BgTop, 0.45f to BgColor, 1f to BgBottom),
    )
    val r1 = size.width * 1.0f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(accent.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(size.width * 0.82f, size.height * 0.06f),
            radius = r1,
        ),
        radius = r1,
        center = Offset(size.width * 0.82f, size.height * 0.06f),
    )
    val r2 = size.width * 0.95f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(RingStudy.copy(alpha = 0.06f), Color.Transparent),
            center = Offset(size.width * 0.12f, size.height * 0.92f),
            radius = r2,
        ),
        radius = r2,
        center = Offset(size.width * 0.12f, size.height * 0.92f),
    )
}

/** Диагональный градиент акцента: светлее сверху-слева → глубже снизу-справа. */
fun accentGradient(primary: Color): Brush = Brush.linearGradient(
    listOf(lerp(primary, Color.White, 0.16f), lerp(primary, Color.Black, 0.10f)),
)

/** Полупрозрачный градиент акцента — для подсветок и «активных» поверхностей. */
fun accentSoftGradient(primary: Color): Brush = Brush.verticalGradient(
    listOf(primary.copy(alpha = 0.22f), primary.copy(alpha = 0.08f)),
)

/** Мягкое цветное свечение под элементом (на API 28+ — цветная тень). */
fun Modifier.softGlow(color: Color, radius: Dp = 22.dp, shape: RoundedCornerShape = RoundedCornerShape(22.dp)): Modifier =
    this.shadow(elevation = radius, shape = shape, clip = false, ambientColor = color, spotColor = color)

/**
 * Главная кнопка: градиент акцента + свечение + лёгкий «scale-pop» при нажатии.
 * В неактивном виде — приглушённая поверхность.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
) {
    val primary = MaterialTheme.colorScheme.primary
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessMediumLow),
        label = "btnScale",
    )
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(if (enabled) Modifier.softGlow(primary.copy(alpha = 0.55f), 18.dp, shape) else Modifier)
            .clip(shape)
            .background(if (enabled) accentGradient(primary) else SolidColor(MaterialTheme.colorScheme.surface))
            .then(if (enabled) Modifier else Modifier.border(BorderStroke(1.dp, CardStroke), shape))
            .clickable(interactionSource = interaction, indication = null, enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .padding(vertical = 17.dp, horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Второстепенная кнопка: тёмная поверхность с границей.
 * [borderColor] = акцент → «контурная» кнопка действия (например, «+ добавить»).
 */
@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    borderColor: Color = CardStroke,
    fill: Boolean = false,
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (fill && borderColor != CardStroke) Modifier.background(accentSoftGradient(borderColor))
                else Modifier.background(MaterialTheme.colorScheme.surface),
            )
            .border(BorderStroke(if (borderColor == CardStroke) 1.dp else 1.5.dp, borderColor), shape)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(vertical = 16.dp, horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = accent, textAlign = TextAlign.Center)
    }
}
