package com.lexeler.zaryad.ui.screens

import android.app.TimePickerDialog
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexeler.zaryad.ui.ZaryadViewModel
import com.lexeler.zaryad.ui.components.SectionTitle
import com.lexeler.zaryad.ui.components.ZaryadCard
import com.lexeler.zaryad.ui.theme.Accent
import com.lexeler.zaryad.ui.theme.AccentThemes

@Composable
fun SettingsScreen(vm: ZaryadViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val subjects by vm.subjects.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showAdd by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            vm.exportTo(uri) { ok ->
                Toast.makeText(context, if (ok) "Данные сохранены" else "Не удалось сохранить", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            vm.importFrom(uri) { ok, msg ->
                Toast.makeText(context, if (ok) "Данные восстановлены" else (msg ?: "Не удалось импортировать"), Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(onClick = onBack, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text("←", fontSize = 22.sp, color = MaterialTheme.colorScheme.onBackground)
                }
            }
            Text("Настройки", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        }

        // Оформление
        SectionTitle("Оформление")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Акцент", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    AccentThemes.forEach { theme ->
                        val selected = theme.key == settings.accentKey
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(theme.primary)
                                .border(
                                    BorderStroke(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.onBackground),
                                    CircleShape,
                                )
                                .clickable { vm.updateSettings { it.copy(accentKey = theme.key) } },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Text("✓", color = Color(0xFF0B0E13), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            }
                        }
                    }
                }
                Text(
                    AccentThemes.firstOrNull { it.key == settings.accentKey }?.name ?: "Заряд",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Напоминания
        SectionTitle("Напоминания")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Напоминать о зарядке", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                    Switch(
                        checked = settings.remindersEnabled,
                        onCheckedChange = { on -> vm.updateReminderSettings { it.copy(remindersEnabled = on) } },
                        colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = MaterialTheme.colorScheme.background),
                    )
                }
                TimeRow("Утром", settings.morningHour, settings.morningMinute, settings.remindersEnabled) { h, m ->
                    TimePickerDialog(context, { _, hh, mm -> vm.updateReminderSettings { it.copy(morningHour = hh, morningMinute = mm) } }, h, m, true).show()
                }
                TimeRow("Вечером", settings.eveningHour, settings.eveningMinute, settings.remindersEnabled) { h, m ->
                    TimePickerDialog(context, { _, hh, mm -> vm.updateReminderSettings { it.copy(eveningHour = hh, eveningMinute = mm) } }, h, m, true).show()
                }
            }
        }

        // Цели
        SectionTitle("Цели")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Stepper(
                    label = "Учёба в день",
                    value = "${settings.dailyStudyGoalMin} мин",
                    onMinus = { vm.updateSettings { it.copy(dailyStudyGoalMin = (it.dailyStudyGoalMin - 15).coerceAtLeast(15)) } },
                    onPlus = { vm.updateSettings { it.copy(dailyStudyGoalMin = it.dailyStudyGoalMin + 15) } },
                )
                Stepper(
                    label = "Спорт в неделю",
                    value = "${settings.sportWeeklyGoal} раз",
                    onMinus = { vm.updateSettings { it.copy(sportWeeklyGoal = (it.sportWeeklyGoal - 1).coerceAtLeast(1)) } },
                    onPlus = { vm.updateSettings { it.copy(sportWeeklyGoal = (it.sportWeeklyGoal + 1).coerceAtMost(7)) } },
                )
            }
        }

        // Фокус (Помодоро)
        SectionTitle("Фокус")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Режим Помодоро", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Text(
                            "Цель фокус-интервала на экране таймера",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.pomodoroEnabled,
                        onCheckedChange = { on -> vm.updateSettings { it.copy(pomodoroEnabled = on) } },
                        colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = MaterialTheme.colorScheme.background),
                    )
                }
                if (settings.pomodoroEnabled) {
                    Stepper(
                        label = "Фокус",
                        value = "${settings.pomodoroFocusMin} мин",
                        onMinus = { vm.updateSettings { it.copy(pomodoroFocusMin = (it.pomodoroFocusMin - 5).coerceAtLeast(5)) } },
                        onPlus = { vm.updateSettings { it.copy(pomodoroFocusMin = (it.pomodoroFocusMin + 5).coerceAtMost(120)) } },
                    )
                    Stepper(
                        label = "Перерыв",
                        value = "${settings.pomodoroBreakMin} мин",
                        onMinus = { vm.updateSettings { it.copy(pomodoroBreakMin = (it.pomodoroBreakMin - 1).coerceAtLeast(1)) } },
                        onPlus = { vm.updateSettings { it.copy(pomodoroBreakMin = (it.pomodoroBreakMin + 1).coerceAtMost(30)) } },
                    )
                }
            }
        }

        // Предметы
        SectionTitle("Предметы")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                subjects.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).clip(RoundedCornerShape(50)).background(Color(s.color)))
                        Spacer(Modifier.size(12.dp))
                        Text(s.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                        Surface(onClick = { vm.archiveSubject(s) }, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Text("✕", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                }
                Surface(onClick = { showAdd = true }, shape = RoundedCornerShape(14.dp), color = Accent.copy(alpha = 0.16f), modifier = Modifier.fillMaxWidth()) {
                    Text("+ Добавить предмет", color = Accent, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(14.dp))
                }
            }
        }

        // Серия
        SectionTitle("Серия")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Мягкая серия", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text("Один пропуск не обрывает серию", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = settings.graceEnabled,
                    onCheckedChange = { on -> vm.updateSettings { it.copy(graceEnabled = on) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = MaterialTheme.colorScheme.background),
                )
            }
        }

        // Данные
        SectionTitle("Данные")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Резервная копия всех привычек, отметок, предметов и занятий в один файл JSON.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    onClick = { exportLauncher.launch("zaryad-backup.json") },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Экспорт данных",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
                Surface(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Импорт данных (заменит текущие)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }

        Text(
            "Заряд — твой ежедневный трекер. Данные хранятся только на устройстве.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (showAdd) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            confirmButton = { TextButton(onClick = { vm.addSubject(text); showAdd = false }, enabled = text.isNotBlank()) { Text("Добавить") } },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Отмена") } },
            title = { Text("Новый предмет") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, label = { Text("Название") }) },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
}

@Composable
private fun TimeRow(label: String, hour: Int, minute: Int, enabled: Boolean, onClick: (Int, Int) -> Unit) {
    Surface(
        onClick = { if (enabled) onClick(hour, minute) },
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
            Text(
                "%02d:%02d".format(hour, minute),
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) Accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            )
        }
    }
}

@Composable
private fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StepButton("−", onMinus)
            Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            StepButton("+", onPlus)
        }
    }
}

@Composable
private fun StepButton(symbol: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(36.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}
