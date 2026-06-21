@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.lexeler.zaryad.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexeler.zaryad.data.db.HabitType
import com.lexeler.zaryad.domain.slotLabel
import com.lexeler.zaryad.pdf.CalendarPdf
import com.lexeler.zaryad.pdf.PdfDay
import com.lexeler.zaryad.ui.ZaryadViewModel
import com.lexeler.zaryad.ui.components.CounterRow
import com.lexeler.zaryad.ui.components.HabitButton
import com.lexeler.zaryad.ui.components.SectionTitle
import com.lexeler.zaryad.ui.theme.CardStroke
import com.lexeler.zaryad.ui.theme.PrimaryButton
import com.lexeler.zaryad.ui.theme.RingExercise
import com.lexeler.zaryad.ui.theme.RingStudy
import com.lexeler.zaryad.ui.theme.accentSoftGradient
import com.lexeler.zaryad.util.RU
import com.lexeler.zaryad.util.formatDuration
import com.lexeler.zaryad.util.monthTitle
import com.lexeler.zaryad.util.todayEpochDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

@Composable
fun CalendarScreen(vm: ZaryadViewModel, modifier: Modifier = Modifier) {
    val monthSaver = Saver<YearMonth, Int>(
        save = { it.year * 12 + (it.monthValue - 1) },
        restore = { YearMonth.of(it / 12, it % 12 + 1) },
    )
    var month by rememberSaveable(stateSaver = monthSaver) { mutableStateOf(YearMonth.now()) }
    val studyTotals by remember(month) { vm.studyInMonth(month) }.collectAsStateWithLifecycle(emptyList())
    val streakCounts by vm.streakCountsByDay.collectAsStateWithLifecycle()
    val expected by vm.expectedStreakSlots.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedDay by rememberSaveable { mutableStateOf<Long?>(null) }

    val studyMap = studyTotals.associate { it.epochDay to (it.totalSec / 60).toInt() }
    val today = todayEpochDay()

    fun fractionFor(ed: Long): Float =
        if (expected > 0) ((streakCounts[ed] ?: 0).toFloat() / expected).coerceIn(0f, 1f) else 0f

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(monthTitle(month), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
            ArrowButton("‹") { month = month.minusMonths(1) }
            Spacer(Modifier.size(8.dp))
            ArrowButton("›") { month = month.plusMonths(1) }
        }

        Row(Modifier.fillMaxWidth()) {
            listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach {
                Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }

        val first = month.atDay(1)
        val startCol = (first.dayOfWeek.value + 6) % 7
        val len = month.lengthOfMonth()
        val rows = (startCol + len + 6) / 7
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (r in 0 until rows) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (col in 0..6) {
                        val dayNum = r * 7 + col - startCol + 1
                        if (dayNum in 1..len) {
                            val ed = month.atDay(dayNum).toEpochDay()
                            DayCell(
                                dayNum = dayNum,
                                fraction = fractionFor(ed),
                                studyMin = studyMap[ed] ?: 0,
                                isToday = ed == today,
                                modifier = Modifier.weight(1f),
                            ) { selectedDay = ed }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Легенда
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendSwatch(RingExercise.copy(alpha = 0.85f), "готово")
            LegendSwatch(RingExercise.copy(alpha = 0.28f), "частично")
            Box(Modifier.size(width = 16.dp, height = 4.dp).clip(RoundedCornerShape(50)).background(RingStudy))
            Text("учёба", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        PrimaryButton(
            text = "Скачать PDF за ${monthTitle(month)}",
            onClick = {
                val pdfDays = (1..len).associateWith { d ->
                    val ed = month.atDay(d).toEpochDay()
                    PdfDay(streakCounts[ed] ?: 0, expected, studyMap[ed] ?: 0)
                }
                val ym = month
                scope.launch {
                    val uri = withContext(Dispatchers.IO) { CalendarPdf.exportMonth(context, ym, pdfDays) }
                    Toast.makeText(
                        context,
                        if (uri != null) "PDF сохранён в «Загрузки»" else "Не удалось сохранить PDF",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    selectedDay?.let { ed ->
        DayDetailSheet(
            vm = vm,
            epochDay = ed,
            studyMin = studyMap[ed] ?: 0,
            onDismiss = { selectedDay = null },
        )
    }
}

@Composable
private fun DayCell(
    dayNum: Int,
    fraction: Float,
    studyMin: Int,
    isToday: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg = when {
        fraction >= 1f -> RingExercise.copy(alpha = 0.85f)
        fraction > 0f -> RingExercise.copy(alpha = 0.28f)
        else -> MaterialTheme.colorScheme.surface
    }
    val numColor = if (fraction >= 1f) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = if (isToday) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, CardStroke),
        modifier = modifier.aspectRatio(1f),
    ) {
        Box(
            Modifier
                .then(if (isToday) Modifier.background(accentSoftGradient(MaterialTheme.colorScheme.primary)) else Modifier)
                .padding(4.dp),
        ) {
            Text("$dayNum", style = MaterialTheme.typography.labelMedium, color = numColor, modifier = Modifier.align(Alignment.TopStart))
            if (studyMin > 0) {
                Box(Modifier.align(Alignment.BottomCenter).size(width = 16.dp, height = 4.dp).clip(RoundedCornerShape(50)).background(RingStudy))
            }
        }
    }
}

@Composable
private fun LegendSwatch(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(color))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ArrowButton(symbol: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier.size(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}

@Composable
private fun DayDetailSheet(
    vm: ZaryadViewModel,
    epochDay: Long,
    studyMin: Int,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    val date = LocalDate.ofEpochDay(epochDay)
    val habits by vm.habits.collectAsStateWithLifecycle()
    val entries by remember(epochDay) { vm.entriesForDay(epochDay) }.collectAsStateWithLifecycle(emptyList())

    val doneSlots = entries.groupBy { it.habitId }.mapValues { (_, v) -> v.map { it.slot }.toSet() }
    val counters = entries.filter { it.slot == 0 }.associate { it.habitId to it.count }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "${date.dayOfMonth} ${date.month.getDisplayName(TextStyle.FULL, RU)}",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            habits.forEach { h ->
                val color = Color(h.colorArgb)
                SectionTitle("${h.emoji} ${h.name}")
                when (h.type) {
                    HabitType.COUNTER.name -> {
                        val count = counters[h.id] ?: 0
                        CounterRow(
                            label = "Счётчик",
                            count = count,
                            target = h.target,
                            accent = color,
                            onDecrement = { vm.decrementCounter(h.id, epochDay, count) },
                            onIncrement = { vm.incrementCounter(h.id, epochDay, count) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    else -> {
                        val done = doneSlots[h.id] ?: emptySet()
                        val total = h.slotsPerDay.coerceAtLeast(1)
                        if (total == 1) {
                            HabitButton("Готово", done.contains(0), color, { vm.toggleHabitSlot(h.id, epochDay, 0) }, Modifier.fillMaxWidth())
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                repeat(total) { slot ->
                                    HabitButton(
                                        label = slotLabel(slot, total),
                                        checked = done.contains(slot),
                                        accent = color,
                                        onClick = { vm.toggleHabitSlot(h.id, epochDay, slot) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (studyMin > 0) {
                Text("Учёба: ${formatDuration(studyMin * 60L)}", style = MaterialTheme.typography.titleMedium, color = RingStudy)
            }
        }
    }
}
