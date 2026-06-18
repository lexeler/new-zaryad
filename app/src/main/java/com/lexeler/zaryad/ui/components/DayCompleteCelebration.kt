package com.lexeler.zaryad.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lexeler.zaryad.domain.MascotMood
import com.lexeler.zaryad.ui.theme.RingStudy
import com.lexeler.zaryad.ui.theme.RingTeeth
import com.lexeler.zaryad.ui.theme.SportColor
import com.lexeler.zaryad.ui.theme.SurfaceColor
import com.lexeler.zaryad.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import nl.dionsegijn.konfetti.compose.KonfettiView
import nl.dionsegijn.konfetti.core.Angle
import nl.dionsegijn.konfetti.core.Party
import nl.dionsegijn.konfetti.core.Position
import nl.dionsegijn.konfetti.core.Spread
import nl.dionsegijn.konfetti.core.emitter.Emitter
import java.util.concurrent.TimeUnit

/**
 * Кульминация дня: конфетти + ликующий маскот + двойной хаптик. Автозакрытие ~4с.
 * Запускается извне один раз за день (защита от повторов — у вызывающего).
 */
@Composable
fun DayCompleteCelebration(
    accentColor: Color,
    onDismiss: () -> Unit,
) {
    val view = LocalView.current

    LaunchedEffect(Unit) {
        view.hapticConfirm()
        delay(200)
        view.hapticConfirm()
        delay(4000)
        onDismiss()
    }

    val parties = remember(accentColor) {
        listOf(
            Party(
                angle = Angle.TOP,
                spread = Spread.ROUND,
                speed = 0f,
                maxSpeed = 32f,
                damping = 0.9f,
                colors = listOf(
                    accentColor.toArgb(),
                    RingStudy.toArgb(),
                    RingTeeth.toArgb(),
                    SportColor.toArgb(),
                    Color.White.toArgb(),
                ),
                emitter = Emitter(duration = 150L, TimeUnit.MILLISECONDS).max(120),
                position = Position.Relative(0.5, 0.35),
            ),
        )
    }

    Box(Modifier.fillMaxSize()) {
        KonfettiView(modifier = Modifier.fillMaxSize(), parties = parties)

        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            delay(100)
            visible = true
        }
        AnimatedVisibility(
            visible = visible,
            enter = scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)) +
                fadeIn(tween(200)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = SurfaceColor,
                modifier = Modifier
                    .padding(horizontal = 32.dp)
                    .clickable { onDismiss() },
            ) {
                Column(
                    Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    MascotView(mood = MascotMood.CELEBRATING, size = 96.dp, accent = accentColor)
                    Text(
                        "День закрыт!",
                        style = MaterialTheme.typography.headlineMedium,
                        color = accentColor,
                    )
                    Text(
                        "Все кольца заполнены. Так держать.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
