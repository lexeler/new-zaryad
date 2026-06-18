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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexeler.zaryad.domain.MascotMood
import com.lexeler.zaryad.ui.theme.Sad
import com.lexeler.zaryad.ui.theme.TextSecondary
import kotlinx.coroutines.delay

/** Силуэт молнии (нормализованные координаты w×h). Читается за 100мс. */
fun lightningBoltPath(w: Float, h: Float): Path = Path().apply {
    moveTo(w * 0.58f, 0f)
    lineTo(w * 0.15f, h * 0.52f)
    lineTo(w * 0.42f, h * 0.48f)
    lineTo(w * 0.00f, h * 1.0f)
    lineTo(w * 0.85f, h * 0.50f)
    lineTo(w * 0.58f, h * 0.54f)
    close()
}

private val SlipColor = Color(0xFF6B7280)
private val DrainColor = Color(0xFF4B5563)
private val EyeDark = Color(0xFF0B0E13)
private val EyeTired = Color(0xFFB9C0CC)

/**
 * Маскот «Заряд» — молния с лицом. Настроение задаёт цвет, мимику и движение.
 * Непрерывные анимации идут через graphicsLayer/Canvas — без рекомпозиции на кадр.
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
        transitionSpec = { tween(400) }, label = "body",
    ) { m ->
        when (m) {
            MascotMood.CHARGED, MascotMood.CELEBRATING -> accent
            MascotMood.GOOD -> accent.copy(alpha = 0.92f)
            MascotMood.IDLE -> accent.copy(alpha = 0.6f)
            MascotMood.SLIPPING -> SlipColor
            MascotMood.DRAINED -> DrainColor
        }
    }
    val bounceY by transition.animateFloat(
        transitionSpec = { spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium) },
        label = "bounce",
    ) { if (it == MascotMood.CELEBRATING) -16f else 0f }

    val infinite = rememberInfiniteTransition(label = "mascotIdle")
    val rawPulse by infinite.animateFloat(
        initialValue = 1f, targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    val wobble by infinite.animateFloat(
        initialValue = -4f, targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "wobble",
    )

    val glow = mood == MascotMood.CHARGED || mood == MascotMood.CELEBRATING

    Box(
        modifier = modifier
            .size(width = size, height = size * 1.25f)
            .graphicsLayer {
                val s = if (mood == MascotMood.CHARGED || mood == MascotMood.CELEBRATING) rawPulse else 1f
                scaleX = s
                scaleY = s
                translationY = bounceY
                rotationZ = when (mood) {
                    MascotMood.SLIPPING -> wobble * 0.6f
                    MascotMood.DRAINED -> wobble
                    MascotMood.CELEBRATING -> wobble * 2.5f
                    else -> 0f
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val path = lightningBoltPath(w, h)
            if (glow) {
                drawPath(
                    path, bodyColor.copy(alpha = 0.25f),
                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            drawPath(path, bodyColor)

            // Глаза
            val eyeR = w * 0.075f
            val tired = mood == MascotMood.DRAINED || mood == MascotMood.SLIPPING
            val eyeColor = if (tired) EyeTired else EyeDark
            val eyeL = Offset(w * 0.34f, h * 0.36f)
            val eyeRt = Offset(w * 0.58f, h * 0.30f)
            drawCircle(eyeColor, eyeR, eyeL)
            drawCircle(eyeColor, eyeR, eyeRt)

            // Тяжёлые веки у уставшего маскота
            if (tired) {
                val lidH = if (mood == MascotMood.DRAINED) eyeR * 1.5f else eyeR * 0.95f
                drawRect(bodyColor, topLeft = Offset(eyeL.x - eyeR * 1.3f, eyeL.y - eyeR * 1.3f), size = Size(eyeR * 2.6f, lidH))
                drawRect(bodyColor, topLeft = Offset(eyeRt.x - eyeR * 1.3f, eyeRt.y - eyeR * 1.3f), size = Size(eyeR * 2.6f, lidH))
            }

            // Рот
            val mouthColor = if (tired) EyeTired else EyeDark
            val mouthStroke = Stroke(width = w * 0.035f, cap = StrokeCap.Round)
            val mcx = w * 0.44f
            val mcy = h * 0.46f
            val mw = w * 0.2f
            when (mood) {
                MascotMood.CHARGED, MascotMood.GOOD, MascotMood.CELEBRATING ->
                    drawArc(
                        mouthColor, 20f, 140f, false,
                        topLeft = Offset(mcx - mw / 2, mcy - mw / 2), size = Size(mw, mw),
                        style = mouthStroke,
                    )
                MascotMood.IDLE ->
                    drawLine(
                        mouthColor, Offset(mcx - mw / 2, mcy), Offset(mcx + mw / 2, mcy),
                        strokeWidth = w * 0.035f, cap = StrokeCap.Round,
                    )
                MascotMood.SLIPPING, MascotMood.DRAINED ->
                    drawArc(
                        mouthColor, 200f, 140f, false,
                        topLeft = Offset(mcx - mw / 2, mcy), size = Size(mw, mw),
                        style = mouthStroke,
                    )
            }

            // Искры у заряженного
            if (mood == MascotMood.CHARGED) {
                val sparkAlpha = ((rawPulse - 1f) / 0.05f).coerceIn(0f, 1f)
                drawCircle(accent.copy(alpha = sparkAlpha), w * 0.03f, Offset(w * 0.84f, h * 0.16f))
                drawCircle(accent.copy(alpha = sparkAlpha * 0.7f), w * 0.025f, Offset(w * 0.1f, h * 0.62f))
            }
        }

        if (mood == MascotMood.DRAINED) ZzzParticles(size)
    }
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
                    .padding(end = parentSize * 0.06f, top = parentSize * 0.1f)
                    .graphicsLayer {
                        alpha = 1f - anim.value
                        translationY = -anim.value * parentSize.toPx() * 0.4f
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MascotView(mood = mood, size = 72.dp)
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
            MascotMood.SLIPPING, MascotMood.DRAINED -> Sad
            else -> MaterialTheme.colorScheme.onBackground
        },
        animationSpec = tween(400), label = "streakColor",
    )
    val icon = if (mood == MascotMood.DRAINED || mood == MascotMood.SLIPPING) "💤" else "🔥"
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(icon, fontSize = 16.sp)
            AnimatedCounter(
                value = streak,
                style = MaterialTheme.typography.titleMedium,
                color = textColor,
            )
        }
    }
}
