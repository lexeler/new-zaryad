package com.lexeler.zaryad.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexeler.zaryad.data.db.HabitType
import com.lexeler.zaryad.domain.DefaultHabit
import com.lexeler.zaryad.domain.MascotMood
import com.lexeler.zaryad.ui.ZaryadViewModel
import com.lexeler.zaryad.ui.components.MascotView
import com.lexeler.zaryad.ui.components.SectionTitle
import com.lexeler.zaryad.ui.components.ZaryadCard
import com.lexeler.zaryad.ui.theme.Accent

/** Стартовые привычки на выбор в онбординге (первые три — по умолчанию включены). */
private val ONBOARDING_SUGGESTIONS = listOf(
    DefaultHabit("Зарядка", "⚡", 0xFFB5FF3A.toInt(), HabitType.BOOLEAN, 2, streakWeight = true),
    DefaultHabit("Зубы", "🦷", 0xFF38BDF8.toInt(), HabitType.BOOLEAN, 2, streakWeight = false),
    DefaultHabit("Спорт", "🏃", 0xFFFBBF24.toInt(), HabitType.BOOLEAN, 1, streakWeight = false),
    DefaultHabit("Вода", "💧", 0xFF22D3EE.toInt(), HabitType.COUNTER, 1, streakWeight = false),
    DefaultHabit("Чтение", "📖", 0xFFA78BFA.toInt(), HabitType.BOOLEAN, 1, streakWeight = false),
    DefaultHabit("Медитация", "🧘", 0xFF34D399.toInt(), HabitType.BOOLEAN, 1, streakWeight = false),
)

@Composable
fun OnboardingScreen(vm: ZaryadViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }

    val selected = remember { mutableStateOf(setOf(0, 1, 2)) }
    var customName by remember { mutableStateOf("") }

    var remindersOn by remember { mutableStateOf(true) }
    var morningH by remember { mutableIntStateOf(8) }
    var morningM by remember { mutableIntStateOf(0) }
    var eveningH by remember { mutableIntStateOf(21) }
    var eveningM by remember { mutableIntStateOf(30) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 40.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        when (step) {
            0 -> WelcomeStep()
            1 -> HabitsStep(selected, customName, onCustomChange = { customName = it })
            else -> RemindersStep(
                remindersOn = remindersOn,
                onToggle = { remindersOn = it },
                morningH = morningH, morningM = morningM,
                eveningH = eveningH, eveningM = eveningM,
                onPickMorning = {
                    TimePickerDialog(context, { _, hh, mm -> morningH = hh; morningM = mm }, morningH, morningM, true).show()
                },
                onPickEvening = {
                    TimePickerDialog(context, { _, hh, mm -> eveningH = hh; eveningM = mm }, eveningH, eveningM, true).show()
                },
            )
        }

        Spacer(Modifier.size(4.dp))
        StepDots(step, 3)

        val primaryLabel = if (step < 2) "Далее" else "Поехали!"
        val canProceed = step != 1 || selected.value.isNotEmpty() || customName.isNotBlank()
        Surface(
            onClick = {
                if (canProceed) {
                    if (step < 2) {
                        step++
                    } else {
                        val habits = buildList {
                            selected.value.sorted().forEach { add(ONBOARDING_SUGGESTIONS[it]) }
                            if (customName.isNotBlank()) {
                                add(DefaultHabit(customName.trim(), "🎯", 0xFFFF4D8D.toInt(), HabitType.BOOLEAN, 1, streakWeight = false))
                            }
                        }
                        vm.completeOnboarding(habits, remindersOn, morningH, morningM, eveningH, eveningM)
                    }
                }
            },
            shape = RoundedCornerShape(18.dp),
            color = if (canProceed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                primaryLabel,
                style = MaterialTheme.typography.labelLarge,
                color = if (canProceed) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                textAlign = TextAlign.Center,
            )
        }
        if (step > 0) {
            Text(
                "Назад",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { step-- }
                    .padding(8.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun WelcomeStep() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        MascotView(mood = MascotMood.CHARGED, size = 96.dp)
        Text("Привет! Я Заряд ⚡", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
        Text(
            "Помогу держать привычки и фокус каждый день. Быстро, плавно и без занудства. Давай настроим под тебя за минуту.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HabitsStep(
    selected: androidx.compose.runtime.MutableState<Set<Int>>,
    customName: String,
    onCustomChange: (String) -> Unit,
) {
    Text("С чего начнём?", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
    Text("Выбери привычки — потом всегда можно изменить.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    ONBOARDING_SUGGESTIONS.forEachIndexed { i, h ->
        val on = i in selected.value
        Surface(
            onClick = { selected.value = if (on) selected.value - i else selected.value + i },
            shape = RoundedCornerShape(16.dp),
            color = if (on) Accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
            border = if (on) BorderStroke(1.5.dp, Accent) else null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(50)).background(Color(h.colorArgb).copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                    Text(h.emoji, fontSize = 18.sp)
                }
                Text(h.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                Text(if (on) "✓" else "+", color = if (on) Accent else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }
    }
    OutlinedTextField(
        value = customName,
        onValueChange = onCustomChange,
        singleLine = true,
        label = { Text("Своя привычка (необязательно)") },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun RemindersStep(
    remindersOn: Boolean,
    onToggle: (Boolean) -> Unit,
    morningH: Int, morningM: Int,
    eveningH: Int, eveningM: Int,
    onPickMorning: () -> Unit,
    onPickEvening: () -> Unit,
) {
    Text("Напоминания", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
    Text("Лёгкий толчок утром и вечером, чтобы не забывать.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    ZaryadCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Включить напоминания", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                Switch(
                    checked = remindersOn,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = MaterialTheme.colorScheme.background),
                )
            }
            if (remindersOn) {
                OnboardingTimeRow("Утром", morningH, morningM, onPickMorning)
                OnboardingTimeRow("Вечером", eveningH, eveningM, onPickEvening)
            }
        }
    }
    SectionTitle("Почти готово")
    Text("Нажми «Поехали!» — создам выбранные привычки и настрою напоминания.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun OnboardingTimeRow(label: String, hour: Int, minute: Int, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(12.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
            Text("%02d:%02d".format(hour, minute), style = MaterialTheme.typography.titleMedium, color = Accent)
        }
    }
}

@Composable
private fun StepDots(current: Int, total: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        repeat(total) { i ->
            Box(
                Modifier
                    .padding(horizontal = 4.dp)
                    .size(if (i == current) 10.dp else 8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (i == current) Accent else MaterialTheme.colorScheme.surfaceVariant),
            )
        }
    }
}
