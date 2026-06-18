package com.lexeler.zaryad.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexeler.zaryad.R
import com.lexeler.zaryad.data.db.HabitEntity
import com.lexeler.zaryad.data.db.HabitType
import com.lexeler.zaryad.domain.MascotMood
import com.lexeler.zaryad.domain.slotLabel
import com.lexeler.zaryad.ui.TimerState
import com.lexeler.zaryad.ui.ZaryadViewModel
import com.lexeler.zaryad.ui.components.ActivityRings
import com.lexeler.zaryad.ui.components.AnimatedCounter
import com.lexeler.zaryad.ui.components.CounterRow
import com.lexeler.zaryad.ui.components.DayCompleteCelebration
import com.lexeler.zaryad.ui.components.EmptyStateMascot
import com.lexeler.zaryad.ui.components.HabitButton
import com.lexeler.zaryad.ui.components.MascotView
import com.lexeler.zaryad.ui.components.RingSpec
import com.lexeler.zaryad.ui.components.SectionTitle
import com.lexeler.zaryad.ui.components.StaggeredItem
import com.lexeler.zaryad.ui.components.StreakChip
import com.lexeler.zaryad.ui.components.ZaryadCard
import com.lexeler.zaryad.ui.components.hapticConfirm
import com.lexeler.zaryad.ui.components.hapticTick
import com.lexeler.zaryad.ui.theme.NumberXL
import com.lexeler.zaryad.ui.theme.RingStudy
import com.lexeler.zaryad.util.RU
import com.lexeler.zaryad.util.formatDuration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle

@Composable
fun TodayScreen(
    vm: ZaryadViewModel,
    onOpenSettings: () -> Unit,
    onOpenStudy: () -> Unit,
    onOpenHabits: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val day by vm.todayDay.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val entries by vm.todayEntries.collectAsStateWithLifecycle()
    val studySec by vm.todayStudySeconds.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val timer by vm.timer.collectAsStateWithLifecycle()
    val mood by vm.mascotMood.collectAsStateWithLifecycle()
    val allClosed by vm.allRingsClosedToday.collectAsStateWithLifecycle()

    val view = LocalView.current
    val epochDay = day.epochDay
    val goalSec = (settings.dailyStudyGoalMin * 60).coerceAtLeast(1)
    val date = LocalDate.ofEpochDay(epochDay)

    // Индекс выполненных слотов и значений счётчиков по каждой привычке.
    val doneSlots: Map<Long, Set<Int>> = remember(entries) {
        entries.groupBy { it.habitId }.mapValues { (_, v) -> v.map { it.slot }.toSet() }
    }
    val counters: Map<Long, Int> = remember(entries) {
        entries.filter { it.slot == 0 }.associate { it.habitId to it.count }
    }

    // Кольца: до двух BOOLEAN-привычек + кольцо учёбы.
    val ringHabits = habits.filter { it.type == HabitType.BOOLEAN.name }.take(2)
    val rings = ringHabits.map { h ->
        val done = (doneSlots[h.id]?.size ?: 0).toFloat()
        RingSpec(done / h.slotsPerDay.coerceAtLeast(1), Color(h.colorArgb))
    } + RingSpec(studySec.toFloat() / goalSec, RingStudy)

    val centerHabit = ringHabits.firstOrNull()
    val centerDone = centerHabit?.let { doneSlots[it.id]?.size ?: 0 } ?: 0
    val centerTotal = centerHabit?.slotsPerDay ?: 0

    // Празднование закрытия дня — один раз за день (защита переживает рестарт).
    var showCelebration by remember { mutableStateOf(false) }
    LaunchedEffect(allClosed, epochDay, settings.celebratedEpochDay) {
        if (allClosed && settings.celebratedEpochDay != epochDay) {
            showCelebration = true
            vm.markDayCelebrated(epochDay)
        }
    }

    Box(modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Шапка
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(greeting(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${date.dayOfMonth} ${date.month.getDisplayName(TextStyle.FULL, RU)}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                StreakChip(streak.current, mood)
                Spacer(Modifier.size(10.dp))
                Surface(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_settings),
                        contentDescription = "Настройки",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(11.dp),
                    )
                }
            }

            // Кольца дня + маскот
            ZaryadCard(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    MascotView(mood = mood, size = 72.dp)
                    Text(
                        moodPhrase(mood),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(196.dp)) {
                        ActivityRings(
                            rings = rings,
                            modifier = Modifier.fillMaxSize(),
                            strokeWidth = 16.dp,
                            onRingMilestone = { _, milestone ->
                                when (milestone) {
                                    0.5f -> view.hapticTick()
                                    1f -> view.hapticConfirm()
                                }
                            },
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (centerHabit != null) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    AnimatedCounter(
                                        value = centerDone,
                                        style = NumberXL,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        "/$centerTotal",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    centerHabit.name.lowercase(RU),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Text(
                                    formatDuration(studySec),
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    "учёба",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        ringHabits.forEach { h ->
                            val d = doneSlots[h.id]?.size ?: 0
                            LegendDot(Color(h.colorArgb), h.name, "$d/${h.slotsPerDay}")
                        }
                        LegendDot(RingStudy, "Учёба", formatDuration(studySec))
                    }
                }
            }

            // Активный таймер
            if (timer.state == TimerState.RUNNING || timer.state == TimerState.PAUSED) {
                Surface(
                    onClick = onOpenStudy,
                    shape = RoundedCornerShape(20.dp),
                    color = Color(timer.color).copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(Color(timer.color)))
                        Text(
                            if (timer.state == TimerState.PAUSED) "На паузе: ${timer.subjectName}"
                            else "Идёт занятие: ${timer.subjectName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            // Привычки — с появлением «лесенкой»
            habits.forEachIndexed { i, habit ->
                StaggeredItem(index = i, modifier = Modifier.fillMaxWidth()) {
                    HabitRow(
                        habit = habit,
                        doneSlots = doneSlots[habit.id] ?: emptySet(),
                        counterValue = counters[habit.id] ?: 0,
                        onToggleSlot = { slot -> vm.toggleHabitSlot(habit.id, epochDay, slot) },
                        onIncrement = { vm.incrementCounter(habit.id, epochDay, counters[habit.id] ?: 0) },
                        onDecrement = { vm.decrementCounter(habit.id, epochDay, counters[habit.id] ?: 0) },
                    )
                }
            }

            if (habits.isEmpty()) {
                EmptyStateMascot(
                    title = "Пока нет привычек",
                    subtitle = "Добавьте первую — и она появится здесь",
                    mood = MascotMood.IDLE,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }

            // Управление привычками
            Surface(
                onClick = onOpenHabits,
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "+ Привычка",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }

        if (showCelebration) {
            DayCompleteCelebration(
                accentColor = MaterialTheme.colorScheme.primary,
                onDismiss = { showCelebration = false },
            )
        }
    }
}

/** Короткая фраза маскота под настроение — мягкая, без укора. */
private fun moodPhrase(mood: MascotMood): String = when (mood) {
    MascotMood.CHARGED -> "На полном заряде!"
    MascotMood.GOOD -> "Так держать"
    MascotMood.CELEBRATING -> "День закрыт!"
    MascotMood.IDLE -> "Готов начать день"
    MascotMood.SLIPPING -> "Бывает. Вернёмся в ритм"
    MascotMood.DRAINED -> "Отдохнул? Начнём заново"
}

@Composable
private fun HabitRow(
    habit: HabitEntity,
    doneSlots: Set<Int>,
    counterValue: Int,
    onToggleSlot: (Int) -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
) {
    val color = Color(habit.colorArgb)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("${habit.emoji} ${habit.name}")
        when (habit.type) {
            HabitType.COUNTER.name -> {
                CounterRow(
                    label = "Сегодня",
                    count = counterValue,
                    target = habit.target,
                    accent = color,
                    onDecrement = onDecrement,
                    onIncrement = onIncrement,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            else -> {
                val total = habit.slotsPerDay.coerceAtLeast(1)
                if (total == 1) {
                    HabitButton("Готово", doneSlots.contains(0), color, { onToggleSlot(0) }, Modifier.fillMaxWidth())
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        repeat(total) { slot ->
                            HabitButton(
                                label = slotLabel(slot, total),
                                checked = doneSlots.contains(slot),
                                accent = color,
                                onClick = { onToggleSlot(slot) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(color))
        Spacer(Modifier.height(6.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Доброе утро"
    in 12..17 -> "Добрый день"
    in 18..22 -> "Добрый вечер"
    else -> "Доброй ночи"
}
