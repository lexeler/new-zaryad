@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.lexeler.zaryad.ui.screens

import android.widget.Toast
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
import com.lexeler.zaryad.data.db.DayEntity
import com.lexeler.zaryad.domain.exerciseCount
import com.lexeler.zaryad.pdf.CalendarPdf
import com.lexeler.zaryad.pdf.PdfDay
import com.lexeler.zaryad.ui.ZaryadViewModel
import com.lexeler.zaryad.ui.components.HabitButton
import com.lexeler.zaryad.ui.components.SectionTitle
import com.lexeler.zaryad.ui.theme.RingExercise
import com.lexeler.zaryad.ui.theme.RingStudy
import com.lexeler.zaryad.ui.theme.RingTeeth
import com.lexeler.zaryad.ui.theme.SportColor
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
    val days by remember(month) { vm.daysInMonth(month) }.collectAsStateWithLifecycle(emptyList())
    val studyTotals by remember(month) { vm.studyInMonth(month) }.collectAsStateWithLifecycle(emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedDay by rememberSaveable { mutableStateOf<Long?>(null) }

    val dayMap = days.associateBy { it.epochDay }
    val studyMap = studyTotals.associate { it.epochDay to (it.totalSec / 60).toInt() }
    val today = todayEpochDay()

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 28.dp),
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
                                exercises = dayMap[ed]?.exerciseCount ?: 0,
                                sport = dayMap[ed]?.sport == true,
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
            LegendSwatch(RingExercise.copy(alpha = 0.85f), "2/2")
            LegendSwatch(RingExercise.copy(alpha = 0.28f), "1/2")
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(SportColor))
            Text("спорт", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Surface(
            onClick = {
                val pdfDays = (1..len).associateWith { d ->
                    val ed = month.atDay(d).toEpochDay()
                    val de = dayMap[ed]
                    PdfDay(de?.exerciseCount ?: 0, de?.sport == true, studyMap[ed] ?: 0)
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
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                "Скачать PDF за ${monthTitle(month)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.background,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
        }
    }

    selectedDay?.let { ed ->
        DayDetailSheet(
            vm = vm,
            epochDay = ed,
            day = dayMap[ed],
            studyMin = studyMap[ed] ?: 0,
            onDismiss = { selectedDay = null },
        )
    }
}

@Composable
private fun DayCell(
    dayNum: Int,
    exercises: Int,
    sport: Boolean,
    studyMin: Int,
    isToday: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg = when (exercises) {
        2 -> RingExercise.copy(alpha = 0.85f)
        1 -> RingExercise.copy(alpha = 0.28f)
        else -> MaterialTheme.colorScheme.surface
    }
    val numColor = if (exercises == 2) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = if (isToday) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier.aspectRatio(1f),
    ) {
        Box(Modifier.padding(4.dp)) {
            Text("$dayNum", style = MaterialTheme.typography.labelMedium, color = numColor, modifier = Modifier.align(Alignment.TopStart))
            if (sport) {
                Box(Modifier.align(Alignment.TopEnd).size(7.dp).clip(RoundedCornerShape(50)).background(SportColor))
            }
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
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface, modifier = Modifier.size(44.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}

@Composable
private fun DayDetailSheet(
    vm: ZaryadViewModel,
    epochDay: Long,
    day: DayEntity?,
    studyMin: Int,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    val date = LocalDate.ofEpochDay(epochDay)
    val d = day ?: DayEntity(epochDay)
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
            SectionTitle("Зарядка")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HabitButton("Утром", d.exMorning, RingExercise, { vm.toggleField(epochDay) { it.copy(exMorning = !it.exMorning) } }, Modifier.weight(1f))
                HabitButton("Вечером", d.exEvening, RingExercise, { vm.toggleField(epochDay) { it.copy(exEvening = !it.exEvening) } }, Modifier.weight(1f))
            }
            SectionTitle("Зубы")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HabitButton("Утром", d.teethMorning, RingTeeth, { vm.toggleField(epochDay) { it.copy(teethMorning = !it.teethMorning) } }, Modifier.weight(1f))
                HabitButton("Вечером", d.teethEvening, RingTeeth, { vm.toggleField(epochDay) { it.copy(teethEvening = !it.teethEvening) } }, Modifier.weight(1f))
            }
            SectionTitle("Спорт")
            HabitButton("Был на спорте", d.sport, SportColor, { vm.toggleField(epochDay) { it.copy(sport = !it.sport) } }, Modifier.fillMaxWidth())
            if (studyMin > 0) {
                Text("Учёба: ${formatDuration(studyMin * 60L)}", style = MaterialTheme.typography.titleMedium, color = RingStudy)
            }
        }
    }
}
