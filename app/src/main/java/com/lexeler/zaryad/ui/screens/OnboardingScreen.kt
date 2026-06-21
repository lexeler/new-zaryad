package com.lexeler.zaryad.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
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
import com.lexeler.zaryad.ui.components.ZaryadCard
import com.lexeler.zaryad.ui.theme.CardStroke
import com.lexeler.zaryad.ui.theme.PrimaryButton
import com.lexeler.zaryad.ui.theme.accentSoftGradient
import com.lexeler.zaryad.ui.theme.screenBackground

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
            .screenBackground(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 24.dp)
            .padding(top = 28.dp, bottom = 28.dp),
    ) {
        // Контент шага занимает всё свободное место; кнопки прижаты к низу.
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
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
        }

        Spacer(Modifier.height(16.dp))
        StepDots(step, 3)
        Spacer(Modifier.height(18.dp))

        val primaryLabel = if (step < 2) "Далее" else "Поехали!"
        val canProceed = step != 1 || selected.value.isNotEmpty() || customName.isNotBlank()
        PrimaryButton(
            text = primaryLabel,
            enabled = canProceed,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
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
            },
        )
        if (step > 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Назад",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { step-- }
                    .padding(10.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun WelcomeStep() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        MascotView(mood = MascotMood.CHARGED, size = 132.dp)
        Text(
            "Привет! Я Заряд ⚡",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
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
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("С чего начнём?", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "Выбери привычки — потом всегда можно изменить.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        val primary = MaterialTheme.colorScheme.primary
        ONBOARDING_SUGGESTIONS.forEachIndexed { i, h ->
            val on = i in selected.value
            val shape = RoundedCornerShape(18.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .then(
                        if (on) Modifier.background(accentSoftGradient(primary))
                        else Modifier.background(MaterialTheme.colorScheme.surface),
                    )
                    .border(BorderStroke(1.dp, if (on) primary else CardStroke), shape)
                    .clickable { selected.value = if (on) selected.value - i else selected.value + i }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(38.dp).clip(RoundedCornerShape(50)).background(Color(h.colorArgb).copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) { Text(h.emoji, fontSize = 19.sp) }
                Text(h.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                Text(if (on) "✓" else "+", color = if (on) primary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            }
        }
        OutlinedTextField(
            value = customName,
            onValueChange = onCustomChange,
            singleLine = true,
            label = { Text("Своя привычка (необязательно)") },
            shape = RoundedCornerShape(16.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
    }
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
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Напоминания", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text("Лёгкий толчок утром и вечером, чтобы не забывать.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Включить напоминания", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                    Switch(
                        checked = remindersOn,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedThumbColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                }
                if (remindersOn) {
                    OnboardingTimeRow("Утром", morningH, morningM, onPickMorning)
                    OnboardingTimeRow("Вечером", eveningH, eveningM, onPickEvening)
                }
            }
        }
        Text(
            "Нажми «Поехали!» — создам выбранные привычки и настрою напоминания.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun OnboardingTimeRow(label: String, hour: Int, minute: Int, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            Text("%02d:%02d".format(hour, minute), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun StepDots(current: Int, total: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        repeat(total) { i ->
            val active = i == current
            Box(
                Modifier
                    .padding(horizontal = 4.dp)
                    .size(width = if (active) 22.dp else 8.dp, height = 8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
            )
        }
    }
}
