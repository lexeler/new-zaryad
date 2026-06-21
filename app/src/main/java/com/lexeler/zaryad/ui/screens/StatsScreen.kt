@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.lexeler.zaryad.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexeler.zaryad.data.db.HabitEntity
import com.lexeler.zaryad.data.db.HabitType
import com.lexeler.zaryad.data.db.SubjectEntity
import com.lexeler.zaryad.domain.bestStreak
import com.lexeler.zaryad.domain.currentStreak
import com.lexeler.zaryad.domain.habitInsights
import com.lexeler.zaryad.domain.habitWeekdayRates
import com.lexeler.zaryad.domain.MascotMood
import com.lexeler.zaryad.domain.studyInsights
import com.lexeler.zaryad.domain.weekdayAverages
import com.lexeler.zaryad.ui.ZaryadViewModel
import com.lexeler.zaryad.ui.components.BarSpec
import com.lexeler.zaryad.ui.components.DonutSlice
import com.lexeler.zaryad.ui.components.EmptyStateMascot
import com.lexeler.zaryad.ui.components.SectionTitle
import com.lexeler.zaryad.ui.components.Sparkline
import com.lexeler.zaryad.ui.components.StudyDonut
import com.lexeler.zaryad.ui.components.WeeklyBars
import com.lexeler.zaryad.ui.components.YearHeatmap
import com.lexeler.zaryad.ui.components.ZaryadCard
import com.lexeler.zaryad.ui.theme.Accent
import com.lexeler.zaryad.ui.theme.RingStudy
import com.lexeler.zaryad.util.formatDuration
import com.lexeler.zaryad.util.weekdayShort
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** Что открыто в deep-dive поверх статистики. */
private sealed interface StatDetail {
    data class Habit(val habit: HabitEntity) : StatDetail
    data class Subject(val subject: SubjectEntity) : StatDetail
}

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
    val settings by vm.settings.collectAsStateWithLifecycle()
    val yearStudy by vm.yearStudyDaily.collectAsStateWithLifecycle()
    val yearHabits by vm.yearHabitCompletion.collectAsStateWithLifecycle()
    val expectedSlots by vm.expectedStreakSlots.collectAsStateWithLifecycle()

    var detail by remember { mutableStateOf<StatDetail?>(null) }

    val from = today - vm.yearSpanDays
    val goalSec = (settings.dailyStudyGoalMin * 60).coerceAtLeast(1)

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

    // Предметы за неделю как пары (предмет, секунды) — для кликабельной легенды.
    val subjectRows = weekSubjects.mapNotNull { t ->
        allSubjects.find { it.id == t.subjectId }?.let { s -> s to t.totalSec }
    }.sortedByDescending { it.second }
    val slices = subjectRows.map { (s, sec) -> DonutSlice(s.name, sec.toFloat(), Color(s.color)) }

    // Год-хитмапы.
    val studyYearIntensity = yearStudy.associate { it.epochDay to (it.totalSec.toFloat() / goalSec).coerceIn(0f, 1f) }
    val studyYearSec = yearStudy.associate { it.epochDay to it.totalSec }
    val habitDenom = expectedSlots.coerceAtLeast(1).toFloat()
    val habitYearIntensity = yearHabits.associate { it.epochDay to (it.completedSlots / habitDenom).coerceIn(0f, 1f) }

    val insights = studyInsights(studyYearSec, from, today)

    // Выполнение каждой привычки за последние 30 дней.
    val completedById = habitTotals.associate { it.habitId to it.completedSlots }
    val studyHours = totalSec / 3600

    Box(modifier) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 20.dp, bottom = 108.dp),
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

            // Инсайты
            if (insights.isNotEmpty()) {
                SectionTitle("Инсайты")
                ZaryadCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        insights.forEach { InsightRow(it) }
                    }
                }
            }

            // Год учёбы
            SectionTitle("Учёба за год")
            ZaryadCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (studyYearSec.isEmpty()) {
                        EmptyStateMascot(
                            title = "Пока пусто",
                            subtitle = "Здесь появится карта занятий за год",
                            mood = MascotMood.IDLE,
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                        )
                    } else {
                        YearHeatmap(values = studyYearIntensity, from = from, to = today, color = RingStudy, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // Год привычек
            SectionTitle("Привычки за год")
            ZaryadCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    if (yearHabits.isEmpty()) {
                        EmptyStateMascot(
                            title = "Пока пусто",
                            subtitle = "Здесь появится карта привычек за год",
                            mood = MascotMood.IDLE,
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                        )
                    } else {
                        YearHeatmap(values = habitYearIntensity, from = from, to = today, color = Accent, modifier = Modifier.fillMaxWidth())
                    }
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

            // Предметы за неделю (тап → deep-dive)
            SectionTitle("Предметы за неделю")
            ZaryadCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    StudyDonut(slices, Modifier.size(184.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(formatDuration(weekTotalSec), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                            Text("за неделю", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (subjectRows.isEmpty()) {
                        Text("На этой неделе занятий не было", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            subjectRows.forEach { (s, sec) ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { detail = StatDetail.Subject(s) }
                                        .padding(vertical = 6.dp),
                                ) {
                                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(Color(s.color)))
                                    Spacer(Modifier.size(10.dp))
                                    Text(s.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                                    Text(formatDuration(sec), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("  ›", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            // Привычки за 30 дней (тап → deep-dive)
            SectionTitle("Привычки за 30 дней")
            ZaryadCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (habits.isEmpty()) {
                        Text("Пока нет привычек", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        habits.forEach { h ->
                            val span = (today - h.createdEpochDay + 1).coerceIn(1L, 30L)
                            val done = completedById[h.id] ?: 0
                            val denom = if (h.type == HabitType.COUNTER.name) span else span * h.slotsPerDay.coerceAtLeast(1)
                            val pct = if (denom > 0) ((done * 100) / denom).toInt().coerceIn(0, 100) else 0
                            val color = Color(h.colorArgb)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { detail = StatDetail.Habit(h) }
                                    .padding(vertical = 6.dp),
                            ) {
                                Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(color))
                                Spacer(Modifier.size(10.dp))
                                Text("${h.emoji} ${h.name}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                                Text("$pct%", style = MaterialTheme.typography.titleMedium, color = color)
                                Text("  ›", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

        when (val d = detail) {
            is StatDetail.Habit -> HabitDetail(vm, d.habit, today, from) { detail = null }
            is StatDetail.Subject -> SubjectDetail(vm, d.subject, today, from) { detail = null }
            null -> Unit
        }
    }
}

// --- Deep-dive: привычка ---

@Composable
private fun HabitDetail(vm: ZaryadViewModel, habit: HabitEntity, today: Long, from: Long, onBack: () -> Unit) {
    BackHandler { onBack() }
    val flow = remember(habit.id) { vm.habitYearCompletion(habit.id) }
    val data by flow.collectAsStateWithLifecycle(emptyList())

    val completion = data.associate { it.epochDay to it.completedSlots }
    val slots = habit.slotsPerDay.coerceAtLeast(1)
    val complete = completion.filter { it.value >= slots }.keys.toSet()
    val cur = currentStreak(complete, today)
    val best = bestStreak(complete)
    val totalDone = completion.values.sum()
    val activeDays = completion.count { it.value > 0 }
    val color = Color(habit.colorArgb)

    val rates = habitWeekdayRates(completion, slots, from, today)
    val maxRate = rates.values.maxOrNull() ?: 0f
    val wdBars = DayOfWeek.values().map { wd ->
        BarSpec(weekdayShort(wd), (rates[wd] ?: 0f), highlight = (rates[wd] ?: 0f) >= maxRate && maxRate > 0f)
    }
    val spark = (0 until 30).map { i -> (completion[today - 29 + i] ?: 0).toFloat() }
    val heat = completion.mapValues { (it.value.toFloat() / slots).coerceIn(0f, 1f) }
    val facts = habitInsights(completion, slots, from, today)

    DetailScaffold(title = "${habit.emoji} ${habit.name}", onBack = onBack) {
        ZaryadCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(20.dp)) {
                StatBig("🔥 $cur", "серия", Modifier.weight(1f), color)
                StatBig("$best", "рекорд", Modifier.weight(1f))
                StatBig("$totalDone", "отметок", Modifier.weight(1f))
            }
        }

        if (facts.isNotEmpty()) {
            ZaryadCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    facts.forEach { InsightRow(it) }
                }
            }
        }

        SectionTitle("Карта за год")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                YearHeatmap(values = heat, from = from, to = today, color = color, modifier = Modifier.fillMaxWidth())
            }
        }

        SectionTitle("По дням недели")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WeeklyBars(bars = wdBars, modifier = Modifier.fillMaxWidth().height(110.dp), barColor = color)
                BarLabels(wdBars)
            }
        }

        SectionTitle("Тренд за 30 дней")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Sparkline(values = spark, color = color, modifier = Modifier.fillMaxWidth().height(64.dp))
                Text("Активных дней за год: $activeDays", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// --- Deep-dive: предмет ---

@Composable
private fun SubjectDetail(vm: ZaryadViewModel, subject: SubjectEntity, today: Long, from: Long, onBack: () -> Unit) {
    BackHandler { onBack() }
    val flow = remember(subject.id) { vm.subjectYearDaily(subject.id) }
    val data by flow.collectAsStateWithLifecycle(emptyList())

    val sec = data.associate { it.epochDay to it.totalSec }
    val totalSec = sec.values.sum()
    val activeDays = sec.count { it.value > 0 }
    val color = Color(subject.color)
    val maxDay = (sec.values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val heat = sec.mapValues { (it.value.toFloat() / maxDay).coerceIn(0f, 1f) }

    val avgs = weekdayAverages(sec.mapValues { it.value.toFloat() }, from, today)
    val maxAvg = avgs.values.maxOrNull() ?: 0f
    val wdBars = DayOfWeek.values().map { wd ->
        BarSpec(weekdayShort(wd), (avgs[wd] ?: 0f) / 60f, highlight = (avgs[wd] ?: 0f) >= maxAvg && maxAvg > 0f)
    }
    val topDays = sec.entries.filter { it.value > 0 }.sortedByDescending { it.value }.take(3)

    val months = (0..5).map { YearMonth.from(LocalDate.ofEpochDay(today)).minusMonths((5 - it).toLong()) }
    val monthBars = months.map { ym ->
        val s = sec.filterKeys { LocalDate.ofEpochDay(it).let { d -> d.year == ym.year && d.monthValue == ym.monthValue } }.values.sum()
        BarSpec(ym.month.getDisplayName(java.time.format.TextStyle.SHORT, com.lexeler.zaryad.util.RU), s / 60f)
    }
    val maxMonth = monthBars.maxOfOrNull { it.value } ?: 0f
    val monthBarsHi = monthBars.map { it.copy(highlight = it.value >= maxMonth && maxMonth > 0f) }

    DetailScaffold(title = subject.name, onBack = onBack) {
        ZaryadCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(20.dp)) {
                StatBig(formatDuration(totalSec), "всего за год", Modifier.weight(1f), color)
                StatBig("$activeDays", "дней с учёбой", Modifier.weight(1f))
            }
        }

        SectionTitle("Карта за год")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                YearHeatmap(values = heat, from = from, to = today, color = color, modifier = Modifier.fillMaxWidth())
            }
        }

        SectionTitle("По месяцам")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WeeklyBars(bars = monthBarsHi, modifier = Modifier.fillMaxWidth().height(110.dp), barColor = color)
                BarLabels(monthBarsHi)
            }
        }

        SectionTitle("По дням недели")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WeeklyBars(bars = wdBars, modifier = Modifier.fillMaxWidth().height(110.dp), barColor = color)
                BarLabels(wdBars)
            }
        }

        if (topDays.isNotEmpty()) {
            SectionTitle("Лучшие дни")
            ZaryadCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    topDays.forEach { e ->
                        val date = LocalDate.ofEpochDay(e.key)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("${date.dayOfMonth} ${date.month.getDisplayName(java.time.format.TextStyle.FULL, com.lexeler.zaryad.util.RU)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                            Text(formatDuration(e.value), style = MaterialTheme.typography.titleMedium, color = color)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailScaffold(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                onClick = onBack,
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(40.dp),
            ) {
                Text("←", fontSize = 20.sp, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 7.dp))
            }
            Spacer(Modifier.size(12.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
        }
        content()
    }
}

@Composable
private fun BarLabels(bars: List<BarSpec>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        bars.forEach { b ->
            Text(
                b.label,
                style = MaterialTheme.typography.labelMedium,
                color = if (b.highlight) Accent else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun InsightRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("💡", fontSize = 15.sp)
        Spacer(Modifier.size(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
private fun StatBig(value: String, label: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onBackground) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = color)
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
