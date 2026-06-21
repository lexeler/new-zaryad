package com.lexeler.zaryad.ui.components

import androidx.compose.animation.animateColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lexeler.zaryad.domain.MascotMood
import com.lexeler.zaryad.ui.theme.CardStroke
import com.lexeler.zaryad.ui.theme.TextSecondary
import kotlinx.coroutines.delay

/**
 * Силуэт молнии: бодрый, со скруглёнными углами (скругление даёт толстый round-join
 * обвод того же цвета поверх заливки). Нормализованные координаты w×h.
 */
fun lightningBoltPath(w: Float, h: Float): Path = Path().apply {
    moveTo(w * 0.60f, h * 0.06f)
    lineTo(w * 0.22f, h * 0.52f)
    lineTo(w * 0.45f, h * 0.50f)
    lineTo(w * 0.40f, h * 0.94f)
    lineTo(w * 0.80f, h * 0.44f)
    lineTo(w * 0.55f, h * 0.46f)
    close()
}

private val SlipColor = Color(0xFF7C8696)
private val DrainColor = Color(0xFF5A6472)
private val EyeDark = Color(0xFF0B0E13)
private val EyeTired = Color(0xFFE6EAF0)
private val EyeShine = Color(0xFFFFFFFF)

/**
 * Маскот «Заряд» — молния с лицом. Настроение задаёт цвет, мимику и движение.
 * Тело — градиент (объём), под телом — мягкое свечение. Непрерывные анимации идут
 * через graphicsLayer/Canvas — без рекомпозиции на кадр.
 */
@Composable
fun MascotView(
    mood: MascotMood,
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val transition = updateTransition(targetState = mood, label = "mascot")
    val bodyColor by transition.animateColor(
        transitionSpec = { tween(450) }, label = "body",
    ) { m ->
        when (m) {
            MascotMood.CHARGED, MascotMood.CELEBRATING, MascotMood.GOOD -> accent
            MascotMood.IDLE -> lerp(accent, Color(0xFFCBD5E1), 0.16f)
            MascotMood.SLIPPING -> SlipColor
            MascotMood.DRAINED -> DrainColor
        }
    }
    val bounceY by transition.animateFloat(
        transitionSpec = { spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium) },
        label = "bounce",
    ) { if (it == MascotMood.CELEBRATING) -18f else 0f }

    val energetic = mood == MascotMood.CHARGED || mood == MascotMood.CELEBRATING
    val tired = mood == MascotMood.DRAINED || mood == MascotMood.SLIPPING

    // Одно мягкое «дыхание» — спокойное и плавное, без дёрганья. Заряженный дышит чуть заметнее.
    val infinite = rememberInfiniteTransition(label = "mascotIdle")
    val breathe by infinite.animateFloat(
        initialValue = 1f,
        targetValue = if (energetic) 1.035f else 1.014f,
        animationSpec = infiniteRepeatable(
            tween(if (energetic) 1800 else 3200, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "breathe",
    )

    Box(
        modifier = modifier.size(width = size, height = size * 1.18f),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = breathe
                    scaleY = breathe
                    translationY = bounceY
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                val path = lightningBoltPath(w, h)

                // Свечение под телом (радиальный ореол).
                val glowStrength = if (energetic) 0.42f else if (tired) 0f else 0.20f
                if (glowStrength > 0f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(bodyColor.copy(alpha = glowStrength), Color.Transparent),
                            center = Offset(w * 0.5f, h * 0.5f),
                            radius = w * 0.72f,
                        ),
                        radius = w * 0.72f,
                        center = Offset(w * 0.5f, h * 0.5f),
                    )
                }

                val bright = lerp(bodyColor, Color.White, 0.22f)
                val deep = lerp(bodyColor, Color.Black, 0.12f)
                val fillBrush = Brush.linearGradient(
                    colors = listOf(bright, bodyColor, deep),
                    start = Offset(w * 0.2f, 0f),
                    end = Offset(w * 0.8f, h),
                )
                // Скруглённый силуэт: толстый round-join обвод + заливка тем же градиентом.
                drawPath(path, fillBrush, style = Stroke(width = w * 0.13f, join = StrokeJoin.Round, cap = StrokeCap.Round))
                drawPath(path, fillBrush)

                // Лицо.
                val eyeR = w * 0.072f
                val eyeColor = if (tired) EyeTired else EyeDark
                val eyeL = Offset(w * 0.40f, h * 0.30f)
                val eyeRt = Offset(w * 0.585f, h * 0.255f)

                if (tired) {
                    val lw = eyeR * 1.7f
                    drawLine(eyeColor, Offset(eyeL.x - lw, eyeL.y), Offset(eyeL.x + lw, eyeL.y), strokeWidth = w * 0.03f, cap = StrokeCap.Round)
                    drawLine(eyeColor, Offset(eyeRt.x - lw, eyeRt.y), Offset(eyeRt.x + lw, eyeRt.y), strokeWidth = w * 0.03f, cap = StrokeCap.Round)
                } else {
                    val r = if (energetic) eyeR * 1.12f else eyeR
                    drawCircle(eyeColor, r, eyeL)
                    drawCircle(eyeColor, r, eyeRt)
                    drawCircle(EyeShine, r * 0.34f, Offset(eyeL.x + r * 0.32f, eyeL.y - r * 0.34f))
                    drawCircle(EyeShine, r * 0.34f, Offset(eyeRt.x + r * 0.32f, eyeRt.y - r * 0.34f))
                }

                // Рот.
                val mouthColor = if (tired) EyeTired else EyeDark
                val mcx = w * 0.475f
                val mcy = h * 0.40f
                val mw = w * 0.19f
                val stroke = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
                when (mood) {
                    MascotMood.CHARGED, MascotMood.GOOD ->
                        drawArc(mouthColor, 25f, 130f, false, Offset(mcx - mw / 2, mcy - mw / 2), Size(mw, mw), style = stroke)
                    MascotMood.CELEBRATING -> {
                        val ow = w * 0.16f
                        drawArc(mouthColor, 0f, 180f, true, Offset(mcx - ow / 2, mcy - ow * 0.15f), Size(ow, ow * 0.95f))
                    }
                    MascotMood.IDLE ->
                        drawLine(mouthColor, Offset(mcx - mw * 0.45f, mcy + mw * 0.12f), Offset(mcx + mw * 0.45f, mcy + mw * 0.12f), strokeWidth = w * 0.032f, cap = StrokeCap.Round)
                    MascotMood.SLIPPING, MascotMood.DRAINED ->
                        drawArc(mouthColor, 200f, 140f, false, Offset(mcx - mw / 2, mcy + mw * 0.1f), Size(mw, mw), style = stroke)
                }

                // Искры у заряженного — статичные (без перерисовки каждый кадр).
                if (mood == MascotMood.CHARGED) {
                    drawSpark(Offset(w * 0.86f, h * 0.14f), w * 0.05f, accent.copy(alpha = 0.9f))
                    drawSpark(Offset(w * 0.12f, h * 0.60f), w * 0.038f, accent.copy(alpha = 0.6f))
                }
            }
        }
        if (mood == MascotMood.DRAINED) ZzzParticles(size)
    }
}

/** Маленькая искра-крестик. */
private fun DrawScope.drawSpark(c: Offset, r: Float, color: Color) {
    drawLine(color, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = r * 0.5f, cap = StrokeCap.Round)
    drawLine(color, Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = r * 0.5f, cap = StrokeCap.Round)
}

/** Три «Z» всплывают и тают — только для DRAINED. */
@Composable
private fun ZzzParticles(parentSize: Dp) {
    val starts = listOf(0, 350, 700)
    Box(Modifier.fillMaxSize()) {
        starts.forEachIndexed { idx, startDelay ->
            val anim = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                delay(startDelay.toLong())
                while (true) {
                    anim.snapTo(0f)
                    anim.animateTo(1f, tween(1400, easing = LinearEasing))
                    delay(300)
                }
            }
            Text(
                text = "Z",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .graphicsLayer {
                        alpha = 1f - anim.value
                        translationX = -parentSize.toPx() * 0.10f
                        translationY = parentSize.toPx() * (0.10f - anim.value * 0.4f)
                        val sc = 0.7f + idx * 0.12f
                        scaleX = sc
                        scaleY = sc
                    },
            )
        }
    }
}

/** Пустое состояние с маскотом — мягкий призыв без укора. */
@Composable
fun EmptyStateMascot(
    title: String,
    subtitle: String,
    mood: MascotMood = MascotMood.IDLE,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MascotView(mood = mood, size = 76.dp)
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Чип серии с настроением: pop и цвет зависят от mood. */
@Composable
fun StreakChip(streak: Int, mood: MascotMood, modifier: Modifier = Modifier) {
    val scale by animateFloatAsState(
        targetValue = if (mood == MascotMood.CELEBRATING || mood == MascotMood.CHARGED) 1.06f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "streakScale",
    )
    val textColor by animateColorAsState(
        targetValue = when (mood) {
            MascotMood.CELEBRATING, MascotMood.CHARGED -> MaterialTheme.colorScheme.primary
            MascotMood.SLIPPING, MascotMood.DRAINED -> TextSecondary
            else -> MaterialTheme.colorScheme.onBackground
        },
        animationSpec = tween(400), label = "streakColor",
    )
    val icon = if (mood == MascotMood.DRAINED || mood == MascotMood.SLIPPING) "💤" else "🔥"
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, CardStroke),
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(icon, style = MaterialTheme.typography.titleMedium)
            AnimatedCounter(
                value = streak,
                style = MaterialTheme.typography.titleMedium,
                color = textColor,
            )
        }
    }
}
