@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.lexeler.zaryad.ui.screens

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexeler.zaryad.data.db.HabitType
import com.lexeler.zaryad.ui.ZaryadViewModel
import com.lexeler.zaryad.ui.components.BarSpec
import com.lexeler.zaryad.ui.components.DonutSlice
import com.lexeler.zaryad.ui.components.SectionTitle
import com.lexeler.zaryad.ui.components.StudyDonut
import com.lexeler.zaryad.ui.components.WeeklyBars
import com.lexeler.zaryad.ui.components.ZaryadCard
import com.lexeler.zaryad.ui.theme.Accent
import com.lexeler.zaryad.ui.theme.RingStudy
import com.lexeler.zaryad.util.formatDuration
import com.lexeler.zaryad.util.weekdayShort
import java.time.LocalDate

@Composable
fun StatsScreen(vm: ZaryadViewModel, modifier: Modifier = Modifier) {
    val today by vm.today.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    val weekTotals by vm.weeklyDailyTotals.collectAsStateWithLifecycle()
    val weekSubjects by vm.weeklySubjectTotals.collectAsStateWithLifecycle()
    val allSubjects by vm.allSubjects.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val habitTotals by vm.recentHabitTotals.collectAsStateWithLifecycle()
    val totalSec by vm.totalStudySeconds.collectAsStateWithLifecycle()

    val byDay = weekTotals.associate { it.epochDay to it.totalSec }
    val bars = (0..6).map { i ->
        val d = today - 6 + i
        BarSpec(
            label = weekdayShort(LocalDate.ofEpochDay(d)),
            value = (byDay[d] ?: 0L) / 60f,
            highlight = d == today,
        )
    }
    val weekTotalSec = weekTotals.sumOf { it.totalSec }

    val slices = weekSubjects.mapNotNull { t ->
        allSubjects.find { it.id == t.subjectId }?.let { s -> DonutSlice(s.name, t.totalSec.toFloat(), Color(s.color)) }
    }

    // Выполнение каждой привычки за последние 30 дней.
    val completedById = habitTotals.associate { it.habitId to it.completedSlots }
    val habitStats = habits.map { h ->
        val span = (today - h.createdEpochDay + 1).coerceIn(1L, 30L)
        val done = completedById[h.id] ?: 0
        val denom = if (h.type == HabitType.COUNTER.name) span else span * h.slotsPerDay.coerceAtLeast(1)
        val pct = if (denom > 0) ((done * 100) / denom).toInt().coerceIn(0, 100) else 0
        Triple(h.emoji + " " + h.name, pct, Color(h.colorArgb))
    }
    val studyHours = totalSec / 3600

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text("Статистика", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)

        // Серия
        ZaryadCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(22.dp)) {
                StatBig("🔥 ${streak.current}", "серия дней", Modifier.weight(1f))
                StatBig("${streak.best}", "рекорд", Modifier.weight(1f))
            }
        }

        // Учёба за неделю
        SectionTitle("Учёба за неделю")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Всего ${formatDuration(weekTotalSec)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                WeeklyBars(bars = bars, modifier = Modifier.fillMaxWidth().height(120.dp), barColor = RingStudy)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    bars.forEach { b ->
                        Text(b.label, style = MaterialTheme.typography.labelMedium, color = if (b.highlight) Accent else MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Предметы за неделю
        SectionTitle("Предметы за неделю")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                StudyDonut(slices, Modifier.size(184.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatDuration(weekTotalSec), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                        Text("за неделю", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (slices.isEmpty()) {
                    Text("На этой неделе занятий не было", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        slices.sortedByDescending { it.value }.forEach { sl ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(sl.color))
                                Spacer(Modifier.size(10.dp))
                                Text(sl.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                                Text(formatDuration(sl.value.toLong()), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Привычки за 30 дней
        SectionTitle("Привычки за 30 дней")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (habitStats.isEmpty()) {
                    Text("Пока нет привычек", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    habitStats.forEach { (label, pct, color) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(color))
                            Spacer(Modifier.size(10.dp))
                            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                            Text("$pct%", style = MaterialTheme.typography.titleMedium, color = color)
                        }
                    }
                }
                Spacer(Modifier.size(2.dp))
                Text("Учёба всего: $studyHours ч", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Достижения
        SectionTitle("Достижения")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Badge("🔥 7 дней", streak.best >= 7)
            Badge("🔥 30 дней", streak.best >= 30)
            Badge("🔥 100 дней", streak.best >= 100)
            Badge("📚 10 часов", studyHours >= 10)
            Badge("📚 50 часов", studyHours >= 50)
            Badge("📚 100 часов", studyHours >= 100)
        }
    }
}

@Composable
private fun StatBig(value: String, label: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onBackground) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Badge(label: String, unlocked: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (unlocked) Accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (unlocked) Accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}
