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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexeler.zaryad.R
import com.lexeler.zaryad.data.db.HabitEntity
import com.lexeler.zaryad.data.db.HabitType
import com.lexeler.zaryad.domain.slotLabel
import com.lexeler.zaryad.ui.TimerState
import com.lexeler.zaryad.ui.ZaryadViewModel
import com.lexeler.zaryad.ui.components.ActivityRings
import com.lexeler.zaryad.ui.components.CounterRow
import com.lexeler.zaryad.ui.components.HabitButton
import com.lexeler.zaryad.ui.components.RingSpec
import com.lexeler.zaryad.ui.components.SectionTitle
import com.lexeler.zaryad.ui.components.ZaryadCard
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

    Column(
        modifier = modifier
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
            StreakChip(streak.current)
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

        // Кольца дня
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(196.dp)) {
                    ActivityRings(
                        rings = rings,
                        modifier = Modifier.fillMaxSize(),
                        strokeWidth = 16.dp,
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (centerHabit != null) {
                            Text(
                                "$centerDone/$centerTotal",
                                fontSize = 40.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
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

        // Привычки
        habits.forEach { habit ->
            HabitRow(
                habit = habit,
                doneSlots = doneSlots[habit.id] ?: emptySet(),
                counterValue = counters[habit.id] ?: 0,
                onToggleSlot = { slot -> vm.toggleHabitSlot(habit.id, epochDay, slot) },
                onIncrement = { vm.incrementCounter(habit.id, epochDay, counters[habit.id] ?: 0) },
                onDecrement = { vm.decrementCounter(habit.id, epochDay, counters[habit.id] ?: 0) },
            )
        }

        if (habits.isEmpty()) {
            Text(
                "Пока нет привычек. Добавьте первую — и она появится здесь.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun StreakChip(streak: Int) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("🔥", fontSize = 16.sp)
            Text(
                "$streak",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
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
