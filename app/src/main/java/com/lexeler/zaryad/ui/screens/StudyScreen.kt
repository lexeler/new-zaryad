@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.lexeler.zaryad.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexeler.zaryad.ui.TimerState
import com.lexeler.zaryad.ui.TimerUi
import com.lexeler.zaryad.ui.ZaryadViewModel
import com.lexeler.zaryad.domain.MascotMood
import com.lexeler.zaryad.ui.components.ActivityRings
import com.lexeler.zaryad.ui.components.DonutSlice
import com.lexeler.zaryad.ui.components.EmptyStateMascot
import com.lexeler.zaryad.ui.components.RingSpec
import com.lexeler.zaryad.ui.components.SectionTitle
import com.lexeler.zaryad.ui.components.StudyDonut
import com.lexeler.zaryad.ui.components.ZaryadCard
import com.lexeler.zaryad.ui.components.hapticClick
import com.lexeler.zaryad.ui.components.hapticHeavy
import com.lexeler.zaryad.ui.components.hapticTick
import com.lexeler.zaryad.ui.theme.Sad
import com.lexeler.zaryad.util.formatDuration
import com.lexeler.zaryad.util.formatStopwatch

// Крупные моноширинные цифры таймера — не «дёргаются» при тиканье.
private val TimerDigits = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 64.sp,
    letterSpacing = (-1).sp,
    fontFeatureSettings = "tnum",
)

@Composable
fun StudyScreen(vm: ZaryadViewModel, modifier: Modifier = Modifier) {
    val timer by vm.timer.collectAsStateWithLifecycle()
    val now by vm.nowMillis.collectAsStateWithLifecycle()
    val subjects by vm.subjects.collectAsStateWithLifecycle()
    val allSubjects by vm.allSubjects.collectAsStateWithLifecycle()
    val totals by vm.todaySubjectTotals.collectAsStateWithLifecycle()
    val totalSec by vm.todayStudySeconds.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }

    // Полное накопленное время с учётом пауз.
    val elapsed = when (timer.state) {
        TimerState.RUNNING -> timer.pausedElapsedSec + ((now - timer.startMillis) / 1000).coerceAtLeast(0)
        TimerState.PAUSED -> timer.pausedElapsedSec
        else -> 0L
    }
    // Цель кольца: при Помодоро — фокус-интервал, иначе дневная цель учёбы.
    val targetMin = if (settings.pomodoroEnabled) settings.pomodoroFocusMin else settings.dailyStudyGoalMin
    val targetSec = (targetMin * 60).coerceAtLeast(60)

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            "Учёба",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                when (timer.state) {
                    TimerState.IDLE -> IdleSelector(
                        subjects = subjects.map { it.name to Color(it.color) },
                        onSelect = { i -> vm.selectSubject(subjects[i]) },
                        onAdd = { showAdd = true },
                    )
                    TimerState.CONFIRM -> ConfirmView(
                        timer = timer,
                        onStart = vm::startTimer,
                        onCancel = vm::cancelSelection,
                    )
                    TimerState.RUNNING -> FocusView(
                        timer = timer,
                        elapsed = elapsed,
                        targetSec = targetSec,
                        paused = false,
                        pomodoroEnabled = settings.pomodoroEnabled,
                        pomodoroFocusMin = settings.pomodoroFocusMin,
                        pomodoroBreakMin = settings.pomodoroBreakMin,
                        onPause = vm::pauseTimer,
                        onResume = vm::resumeTimer,
                        onStop = vm::stopTimer,
                    )
                    TimerState.PAUSED -> FocusView(
                        timer = timer,
                        elapsed = elapsed,
                        targetSec = targetSec,
                        paused = true,
                        pomodoroEnabled = settings.pomodoroEnabled,
                        pomodoroFocusMin = settings.pomodoroFocusMin,
                        pomodoroBreakMin = settings.pomodoroBreakMin,
                        onPause = vm::pauseTimer,
                        onResume = vm::resumeTimer,
                        onStop = vm::stopTimer,
                    )
                }
            }
        }

        SectionTitle("Сегодня по предметам")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val slices = totals.mapNotNull { t ->
                    allSubjects.find { it.id == t.subjectId }?.let { s ->
                        DonutSlice(s.name, t.totalSec.toFloat(), Color(s.color))
                    }
                }
                StudyDonut(slices, Modifier.size(184.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            formatDuration(totalSec),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            "сегодня",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (slices.isEmpty()) {
                    EmptyStateMascot(
                        title = "Сегодня ещё не занимался",
                        subtitle = "Выбери предмет и запусти таймер",
                        mood = MascotMood.IDLE,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        slices.sortedByDescending { it.value }.forEach { sl ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(sl.color))
                                Spacer(Modifier.size(10.dp))
                                Text(
                                    sl.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    formatDuration(sl.value.toLong()),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddSubjectDialog(
            onDismiss = { showAdd = false },
            onAdd = { name -> vm.addSubject(name); showAdd = false },
        )
    }
}

/** IDLE: выбор предмета. Тап НЕ запускает таймер — переводит в CONFIRM. */
@Composable
private fun IdleSelector(
    subjects: List<Pair<String, Color>>,
    onSelect: (Int) -> Unit,
    onAdd: () -> Unit,
) {
    val view = LocalView.current
    Text(
        "Выбери предмет, чтобы начать",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        subjects.forEachIndexed { i, (name, color) ->
            SubjectChip(name, color) { view.hapticTick(); onSelect(i) }
        }
        AddChip(onAdd)
    }
}

/** CONFIRM: предмет выбран, явная кнопка «Старт» + «Отмена». */
@Composable
private fun ConfirmView(timer: TimerUi, onStart: () -> Unit, onCancel: () -> Unit) {
    val view = LocalView.current
    val color = Color(timer.color)
    Box(Modifier.size(12.dp).clip(RoundedCornerShape(50)).background(color))
    Text(
        timer.subjectName,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Text(
        "Готов начать занятие?",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.weight(1f),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        ) {
            Text("Отмена", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(
            onClick = { view.hapticClick(); onStart() },
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(
                containerColor = color,
                contentColor = MaterialTheme.colorScheme.background,
            ),
        ) {
            Text("Старт", style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** RUNNING/PAUSED: крупный таймер в кольце прогресса + управление. */
@Composable
private fun FocusView(
    timer: TimerUi,
    elapsed: Long,
    targetSec: Int,
    paused: Boolean,
    pomodoroEnabled: Boolean,
    pomodoroFocusMin: Int,
    pomodoroBreakMin: Int,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
) {
    val view = LocalView.current
    val color = Color(timer.color)
    val progress = (elapsed.toFloat() / targetSec).coerceIn(0f, 1f)

    Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
        ActivityRings(
            rings = listOf(RingSpec(progress, color)),
            modifier = Modifier.size(240.dp),
            strokeWidth = 18.dp,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                formatStopwatch(elapsed),
                style = TimerDigits,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                if (paused) "На паузе · ${timer.subjectName}" else timer.subjectName,
                style = MaterialTheme.typography.bodyMedium,
                color = if (paused) MaterialTheme.colorScheme.onSurfaceVariant else color,
            )
        }
    }

    if (pomodoroEnabled) {
        val reached = elapsed >= pomodoroFocusMin * 60
        Text(
            if (reached) "Пора отдохнуть · перерыв $pomodoroBreakMin мин"
            else "Помодоро · цель $pomodoroFocusMin мин",
            style = MaterialTheme.typography.labelMedium,
            color = if (reached) color else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (paused) {
            Button(
                onClick = { view.hapticClick(); onResume() },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = color,
                    contentColor = MaterialTheme.colorScheme.background,
                ),
            ) {
                Text("Продолжить", style = MaterialTheme.typography.labelLarge)
            }
        } else {
            OutlinedButton(
                onClick = { view.hapticTick(); onPause() },
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.5.dp, color.copy(alpha = 0.6f)),
            ) {
                Text("Пауза", color = color)
            }
        }
        Button(
            onClick = { view.hapticHeavy(); onStop() },
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(
                containerColor = Sad,
                contentColor = MaterialTheme.colorScheme.background,
            ),
        ) {
            Text("Стоп", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun SubjectChip(name: String, color: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(9.dp).clip(RoundedCornerShape(50)).background(color))
            Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}

@Composable
private fun AddChip(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            "+ предмет",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun AddSubjectDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onAdd(text) }, enabled = text.isNotBlank()) { Text("Добавить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
        title = { Text("Новый предмет") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text("Название") },
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
    Spacer(Modifier.height(0.dp))
}
