package com.lexeler.zaryad.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lexeler.zaryad.ui.theme.GlowAlpha
import com.lexeler.zaryad.ui.theme.TrackAlpha
import kotlinx.coroutines.delay

data class RingSpec(val progress: Float, val color: Color)

/**
 * Концентрические кольца прогресса в стиле Apple Watch. rings[0] — внешнее.
 *
 * Заполнение — пружинное (живой отскок в конце). При первом пересечении половины
 * кольца идёт двухфазный «рывок» к 0.5 → микропауза → к цели. Полностью закрытое
 * кольцо получает свечение. [onRingMilestone] вызывается на 0.5 и 1.0 (для хаптика).
 */
@Composable
fun ActivityRings(
    rings: List<RingSpec>,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 14.dp,
    gap: Dp = 6.dp,
    trackColor: Color = Color.White.copy(alpha = TrackAlpha),
    onRingMilestone: ((ringIndex: Int, milestone: Float) -> Unit)? = null,
) {
    val animatables = remember(rings.size) { List(rings.size) { Animatable(0f) } }
    val prevTargets = remember(rings.size) { FloatArray(rings.size) }
    val milestone by rememberUpdatedState(onRingMilestone)

    rings.forEachIndexed { i, spec ->
        val target = spec.progress.coerceIn(0f, 1f)
        LaunchedEffect(target) {
            val from = animatables[i].value
            if (from < 0.5f && target >= 0.5f) {
                // Двухфазный рывок: до половины, щелчок, затем до цели.
                animatables[i].animateTo(
                    0.5f,
                    spring(Spring.DampingRatioHighBouncy, Spring.StiffnessMedium),
                )
                milestone?.invoke(i, 0.5f)
                delay(80)
                animatables[i].animateTo(
                    target,
                    spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow),
                )
            } else {
                animatables[i].animateTo(
                    target,
                    spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow),
                )
            }
            if (target >= 1f && prevTargets[i] < 1f) {
                milestone?.invoke(i, 1f)
            }
            prevTargets[i] = target
        }
    }

    Canvas(modifier = modifier) {
        val stroke = strokeWidth.toPx()
        val gapPx = gap.toPx()
        rings.forEachIndexed { index, ring ->
            val inset = stroke / 2f + index * (stroke + gapPx)
            val diameter = size.minDimension - inset * 2f
            if (diameter <= 0f) return@forEachIndexed
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            val progress = animatables[index].value

            drawArc(
                color = trackColor,
                startAngle = 0f, sweepAngle = 360f, useCenter = false,
                topLeft = topLeft, size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (progress > 0f) {
                // Свечение под полностью закрытым кольцом.
                if (progress >= 1f) {
                    drawArc(
                        color = ring.color.copy(alpha = GlowAlpha),
                        startAngle = -90f, sweepAngle = 360f, useCenter = false,
                        topLeft = topLeft, size = arcSize,
                        style = Stroke(width = stroke + 6.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                drawArc(
                    color = ring.color,
                    startAngle = -90f, sweepAngle = 360f * progress, useCenter = false,
                    topLeft = topLeft, size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
    }
}

data class DonutSlice(val label: String, val value: Float, val color: Color)

/** Пончик распределения (например, времени учёбы по предметам). По центру — слот. */
@Composable
fun StudyDonut(
    slices: List<DonutSlice>,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 22.dp,
    emptyColor: Color = Color.White.copy(alpha = 0.08f),
    center: @Composable () -> Unit = {},
) {
    val total = slices.sumOf { it.value.toDouble() }.toFloat()
    val anim by animateFloatAsState(
        targetValue = if (total > 0f) 1f else 0f,
        animationSpec = tween(800),
        label = "donut",
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val diameter = size.minDimension - inset * 2f
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            if (total <= 0f) {
                drawArc(
                    color = emptyColor, startAngle = 0f, sweepAngle = 360f, useCenter = false,
                    topLeft = topLeft, size = arcSize, style = Stroke(width = stroke),
                )
            } else {
                var start = -90f
                slices.forEach { s ->
                    val frac = s.value / total
                    drawArc(
                        color = s.color,
                        startAngle = start,
                        sweepAngle = 360f * frac * anim,
                        useCenter = false,
                        topLeft = topLeft, size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Butt),
                    )
                    start += 360f * frac
                }
            }
        }
        center()
    }
}

data class BarSpec(val label: String, val value: Float, val highlight: Boolean = false)

/** Столбчатый график (минуты учёбы по дням недели). */
@Composable
fun WeeklyBars(
    bars: List<BarSpec>,
    modifier: Modifier = Modifier,
    barColor: Color,
    trackColor: Color = Color.White.copy(alpha = 0.06f),
) {
    var play by remember { mutableStateOf(false) }
    LaunchedEffect(bars) { play = true }
    val anim by animateFloatAsState(targetValue = if (play) 1f else 0f, animationSpec = tween(700), label = "bars")
    val maxV = (bars.maxOfOrNull { it.value } ?: 0f).coerceAtLeast(1f)
    Canvas(modifier = modifier) {
        val n = bars.size
        if (n == 0) return@Canvas
        val slot = size.width / n
        val barW = slot * 0.5f
        val radius = CornerRadius(barW / 2f, barW / 2f)
        bars.forEachIndexed { i, b ->
            val cx = slot * i + slot / 2f
            val left = cx - barW / 2f
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(left, 0f),
                size = Size(barW, size.height),
                cornerRadius = radius,
            )
            val h = size.height * (b.value / maxV).coerceIn(0f, 1f) * anim
            val c = if (b.highlight) barColor else barColor.copy(alpha = 0.85f)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(c, c.copy(alpha = 0.45f)),
                    startY = size.height - h, endY = size.height,
                ),
                topLeft = Offset(left, size.height - h),
                size = Size(barW, h),
                cornerRadius = radius,
            )
        }
    }
}
