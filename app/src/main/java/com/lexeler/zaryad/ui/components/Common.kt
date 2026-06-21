package com.lexeler.zaryad.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexeler.zaryad.ui.theme.GlassBorder
import com.lexeler.zaryad.ui.theme.GlassFill
import com.lexeler.zaryad.ui.theme.GlassSheen

/**
 * Стеклянная карточка: полупрозрачная заливка (сквозь неё проступает свет фона),
 * верхний глянец и блик-кромка — «жидкое стекло».
 * [color] != null — сплошная заливка вместо стекла (для особых случаев).
 */
@Composable
fun ZaryadCard(
    modifier: Modifier = Modifier,
    color: Color? = null,
    radius: Dp = 26.dp,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (color != null) Modifier.background(color)
                else Modifier.background(GlassFill),
            )
            .background(GlassSheen)
            .border(BorderStroke(1.dp, GlassBorder), shape),
    ) {
        content()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** Число с плавным count-up (animateIntAsState). Для стрика, счётчиков, минут. */
@Composable
fun AnimatedCounter(
    value: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.headlineMedium,
    color: Color = MaterialTheme.colorScheme.onBackground,
) {
    val animated by animateIntAsState(
        targetValue = value,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "counter",
    )
    Text(text = "$animated", style = style, color = color, modifier = modifier)
}

/**
 * Контейнер элемента списка. Раньше проигрывал «лесенку» появления, но она
 * повторялась при каждом возврате на вкладку и ощущалась как дёрганье — поэтому
 * теперь просто отрисовывает контент. Сигнатура сохранена ради мест вызова.
 */
@Composable
fun StaggeredItem(
    index: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier) { content() }
}

/** Кнопка-привычка: тёмная пилюля, при выполнении — подсветка акцентом, scale-pop и хаптик. */
@Composable
fun HabitButton(
    label: String,
    checked: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    // При нажатии мягко «проседает» и плавно возвращается — без отскока.
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
        label = "habitScale",
    )
    val bg by animateColorAsState(
        targetValue = if (checked) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
        animationSpec = tween(200), label = "habitBg",
    )
    val border by animateColorAsState(
        targetValue = if (checked) accent else MaterialTheme.colorScheme.outline,
        animationSpec = tween(200), label = "habitBorder",
    )
    val fg by animateColorAsState(
        targetValue = if (checked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(200), label = "habitFg",
    )

    Surface(
        onClick = {
            haptic.performHapticFeedback(
                if (!checked) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove,
            )
            onClick()
        },
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = BorderStroke(1.5.dp, border),
        interactionSource = interactionSource,
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
        ) {
            AnimatedCheckmark(checked = checked, accent = accent, fg = fg)
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = fg)
        }
    }
}

/** Кружок-галочка: при отметке акцент заливается, галочка «прорисовывается». */
@Composable
private fun AnimatedCheckmark(checked: Boolean, accent: Color, fg: Color) {
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "check",
    )
    val bgColor by animateColorAsState(
        targetValue = if (checked) accent else Color.Transparent,
        animationSpec = tween(150), label = "checkBg",
    )
    val onAccent = MaterialTheme.colorScheme.background
    Box(
        Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(bgColor)
            .then(
                if (checked) Modifier
                else Modifier.border(BorderStroke(1.5.dp, fg), CircleShape),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (progress > 0f) {
            Canvas(Modifier.size(12.dp)) {
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(w * 0.1f, h * 0.52f)
                    lineTo(w * 0.4f, h * 0.8f)
                    lineTo(w * 0.92f, h * 0.2f)
                }
                drawPath(
                    path = path,
                    color = onAccent,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(progress * 100f, 100f), 0f,
                        ),
                    ),
                )
            }
        }
    }
}

/** Счётчик с целью: «− N/цель +». При count ≥ target подсвечивается акцентом. */
@Composable
fun CounterRow(
    label: String,
    count: Int,
    target: Int,
    accent: Color,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reached = target > 0 && count >= target
    val bg by animateColorAsState(
        targetValue = if (reached) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
        animationSpec = tween(200), label = "counterBg",
    )
    val border by animateColorAsState(
        targetValue = if (reached) accent else MaterialTheme.colorScheme.outline,
        animationSpec = tween(200), label = "counterBorder",
    )
    val numberColor = if (reached) accent else MaterialTheme.colorScheme.onBackground
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = BorderStroke(1.5.dp, border),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (reached) accent else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CounterButton("−", accent, onDecrement)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedCounter(
                        value = count,
                        style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                        color = numberColor,
                    )
                    Text(
                        text = "из $target",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                CounterButton("+", accent, onIncrement)
            }
        }
    }
}

@Composable
private fun CounterButton(symbol: String, accent: Color, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.18f),
        modifier = Modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}
