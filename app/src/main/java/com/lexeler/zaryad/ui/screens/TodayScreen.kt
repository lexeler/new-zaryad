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
import com.lexeler.zaryad.domain.exerciseCount
import com.lexeler.zaryad.domain.teethCount
import com.lexeler.zaryad.ui.ZaryadViewModel
import com.lexeler.zaryad.ui.components.ActivityRings
import com.lexeler.zaryad.ui.components.HabitButton
import com.lexeler.zaryad.ui.components.RingSpec
import com.lexeler.zaryad.ui.components.SectionTitle
import com.lexeler.zaryad.ui.components.ZaryadCard
import com.lexeler.zaryad.ui.theme.RingExercise
import com.lexeler.zaryad.ui.theme.RingStudy
import com.lexeler.zaryad.ui.theme.RingTeeth
import com.lexeler.zaryad.ui.theme.SportColor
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
    modifier: Modifier = Modifier,
) {
    val day by vm.todayDay.collectAsStateWithLifecycle()
    val studySec by vm.todayStudySeconds.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val timer by vm.timer.collectAsStateWithLifecycle()

    val exCount = day.exerciseCount
    val teethCount = day.teethCount
    val goalSec = (settings.dailyStudyGoalMin * 60).coerceAtLeast(1)
    val date = LocalDate.ofEpochDay(day.epochDay)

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
                        rings = listOf(
                            RingSpec(exCount / 2f, RingExercise),
                            RingSpec(studySec.toFloat() / goalSec, RingStudy),
                            RingSpec(teethCount / 2f, RingTeeth),
                        ),
                        modifier = Modifier.fillMaxSize(),
                        strokeWidth = 16.dp,
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "$exCount/2",
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            "зарядка",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    LegendDot(RingExercise, "Зарядка", "$exCount/2")
                    LegendDot(RingStudy, "Учёба", formatDuration(studySec))
                    LegendDot(RingTeeth, "Зубы", "$teethCount/2")
                }
            }
        }

        // Активный таймер
        if (timer.running) {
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
                        "Идёт занятие: ${timer.subjectName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        // Зарядка
        SectionTitle("Зарядка")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HabitButton("Утром", day.exMorning, RingExercise, vm::toggleExerciseMorning, Modifier.weight(1f))
            HabitButton("Вечером", day.exEvening, RingExercise, vm::toggleExerciseEvening, Modifier.weight(1f))
        }

        // Зубы
        SectionTitle("Зубы")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HabitButton("Утром", day.teethMorning, RingTeeth, vm::toggleTeethMorning, Modifier.weight(1f))
            HabitButton("Вечером", day.teethEvening, RingTeeth, vm::toggleTeethEvening, Modifier.weight(1f))
        }

        // Спорт
        SectionTitle("Спорт")
        HabitButton("Был на спорте", day.sport, SportColor, vm::toggleSport, Modifier.fillMaxWidth())
        Text(
            "Цель: ${settings.sportWeeklyGoal} раза в неделю",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
