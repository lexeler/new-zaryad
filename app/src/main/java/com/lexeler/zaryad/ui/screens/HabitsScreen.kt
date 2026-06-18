package com.lexeler.zaryad.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexeler.zaryad.data.db.HabitEntity
import com.lexeler.zaryad.data.db.HabitType
import com.lexeler.zaryad.domain.HABIT_EMOJI
import com.lexeler.zaryad.domain.HABIT_PALETTE
import com.lexeler.zaryad.ui.ZaryadViewModel
import com.lexeler.zaryad.ui.components.SectionTitle
import com.lexeler.zaryad.ui.components.ZaryadCard
import com.lexeler.zaryad.ui.theme.Accent

private const val EVERY_DAY = 127

@Composable
fun HabitsScreen(vm: ZaryadViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val habits by vm.habits.collectAsStateWithLifecycle()

    // Состояние редактора: editing == null и showEditor → создание; иначе редактирование.
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<HabitEntity?>(null) }
    var editorKey by remember { mutableIntStateOf(0) }

    fun openCreate() { editing = null; editorKey++; showEditor = true }
    fun openEdit(h: HabitEntity) { editing = h; editorKey++; showEditor = true }

    if (showEditor) {
        HabitEditor(
            key = editorKey,
            initial = editing,
            onCancel = { showEditor = false },
            onSave = { name, emoji, color, type, slots, target, schedule, streak, remOn, remH, remM ->
                val cur = editing
                if (cur == null) {
                    vm.addHabit(name, emoji, color, type, slots, target, schedule, streak, remOn, remH, remM)
                } else {
                    val s = if (type == HabitType.COUNTER) 1 else slots
                    vm.updateHabit(
                        cur.copy(
                            name = name.trim(),
                            emoji = emoji,
                            colorArgb = color,
                            type = type.name,
                            slotsPerDay = s,
                            target = if (type == HabitType.COUNTER) target else s,
                            scheduleDays = schedule,
                            streakWeight = streak,
                            reminderEnabled = remOn,
                            reminderHour = remH,
                            reminderMinute = remM,
                        )
                    )
                }
                showEditor = false
            },
            onArchive = editing?.let { h -> { vm.archiveHabit(h); showEditor = false } },
        )
        return
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BackButton(onBack)
            Text("Привычки", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        }

        habits.forEach { h ->
            Surface(
                onClick = { openEdit(h) },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(50)).background(Color(h.colorArgb).copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                    ) { Text(h.emoji, fontSize = 18.sp) }
                    Column(Modifier.weight(1f)) {
                        Text(h.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Text(habitSubtitle(h), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("✎", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 18.sp)
                }
            }
        }

        Surface(
            onClick = { openCreate() },
            shape = RoundedCornerShape(18.dp),
            color = Accent.copy(alpha = 0.16f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                "+ Новая привычка",
                color = Accent,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }

        Text(
            "Изменение состава привычек может повлиять на историческую серию.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun habitSubtitle(h: HabitEntity): String {
    val kind = when (h.type) {
        HabitType.COUNTER.name -> "счётчик · цель ${h.target}"
        else -> if (h.slotsPerDay > 1) "галочка · ${h.slotsPerDay} раза в день" else "галочка"
    }
    val sched = if (h.scheduleDays == EVERY_DAY) "каждый день" else "по дням недели"
    val streak = if (h.streakWeight) " · в серии" else ""
    return "$kind · $sched$streak"
}

@Composable
private fun HabitEditor(
    key: Int,
    initial: HabitEntity?,
    onCancel: () -> Unit,
    onSave: (String, String, Int, HabitType, Int, Int, Int, Boolean, Boolean, Int, Int) -> Unit,
    onArchive: (() -> Unit)?,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var name by remember(key) { mutableStateOf(initial?.name ?: "") }
    var emoji by remember(key) { mutableStateOf(initial?.emoji ?: HABIT_EMOJI.first()) }
    var color by remember(key) { mutableIntStateOf(initial?.colorArgb ?: HABIT_PALETTE.first()) }
    var type by remember(key) {
        mutableStateOf(
            when (initial?.type) {
                HabitType.COUNTER.name -> HabitType.COUNTER
                else -> HabitType.BOOLEAN
            }
        )
    }
    var slots by remember(key) { mutableIntStateOf(initial?.slotsPerDay?.coerceAtLeast(1) ?: 1) }
    var target by remember(key) { mutableIntStateOf(initial?.target?.coerceAtLeast(1) ?: 8) }
    var everyDay by remember(key) { mutableStateOf((initial?.scheduleDays ?: EVERY_DAY) == EVERY_DAY) }
    var mask by remember(key) { mutableIntStateOf(initial?.scheduleDays ?: EVERY_DAY) }
    var streakWeight by remember(key) { mutableStateOf(initial?.streakWeight ?: false) }
    var reminderOn by remember(key) { mutableStateOf(initial?.reminderEnabled ?: false) }
    var reminderHour by remember(key) { mutableIntStateOf(initial?.reminderHour ?: 9) }
    var reminderMinute by remember(key) { mutableIntStateOf(initial?.reminderMinute ?: 0) }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BackButton(onCancel)
            Text(
                if (initial == null) "Новая привычка" else "Привычка",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            singleLine = true,
            label = { Text("Название") },
            modifier = Modifier.fillMaxWidth(),
        )

        SectionTitle("Иконка")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HABIT_EMOJI.forEach { e ->
                val sel = e == emoji
                Surface(
                    onClick = { emoji = e },
                    shape = RoundedCornerShape(50),
                    color = if (sel) Accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface,
                    border = if (sel) BorderStroke(1.5.dp, Accent) else null,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) { Text(e, fontSize = 20.sp) }
                }
            }
        }

        SectionTitle("Цвет")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HABIT_PALETTE.forEach { c ->
                val sel = c == color
                Surface(
                    onClick = { color = c },
                    shape = RoundedCornerShape(50),
                    color = Color(c),
                    border = if (sel) BorderStroke(2.dp, MaterialTheme.colorScheme.onBackground) else null,
                    modifier = Modifier.size(38.dp),
                ) {
                    if (sel) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("✓", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        SectionTitle("Тип")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ChoiceChip("Галочка", type == HabitType.BOOLEAN, Modifier.weight(1f)) { type = HabitType.BOOLEAN }
            ChoiceChip("Счётчик", type == HabitType.COUNTER, Modifier.weight(1f)) { type = HabitType.COUNTER }
        }

        if (type == HabitType.BOOLEAN) {
            ZaryadCard(Modifier.fillMaxWidth()) {
                StepperRow(
                    label = "Раз в день",
                    value = "$slots",
                    onMinus = { slots = (slots - 1).coerceAtLeast(1) },
                    onPlus = { slots = (slots + 1).coerceAtMost(4) },
                )
            }
        } else {
            ZaryadCard(Modifier.fillMaxWidth()) {
                StepperRow(
                    label = "Цель за день",
                    value = "$target",
                    onMinus = { target = (target - 1).coerceAtLeast(1) },
                    onPlus = { target = (target + 1).coerceAtMost(50) },
                )
            }
        }

        SectionTitle("Расписание")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ChoiceChip("Каждый день", everyDay, Modifier.weight(1f)) { everyDay = true; mask = EVERY_DAY }
            ChoiceChip("По дням", !everyDay, Modifier.weight(1f)) {
                everyDay = false
                if (mask == EVERY_DAY) mask = EVERY_DAY // оставляем выбранными все, пользователь снимет лишние
            }
        }
        if (!everyDay) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val labels = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
                labels.forEachIndexed { i, lbl ->
                    val bit = 1 shl i
                    val on = mask and bit != 0
                    Surface(
                        onClick = { mask = mask xor bit },
                        shape = RoundedCornerShape(12.dp),
                        color = if (on) Accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface,
                        border = if (on) BorderStroke(1.5.dp, Accent) else null,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(lbl, style = MaterialTheme.typography.labelMedium, color = if (on) Accent else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        ZaryadCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Учитывать в серии", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text("Влияет на 🔥 серию дней", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = streakWeight,
                    onCheckedChange = { streakWeight = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = MaterialTheme.colorScheme.background),
                )
            }
        }

        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Напоминание", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Text("Будильник для этой привычки", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = reminderOn,
                        onCheckedChange = { reminderOn = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = MaterialTheme.colorScheme.background),
                    )
                }
                if (reminderOn) {
                    Surface(
                        onClick = {
                            android.app.TimePickerDialog(
                                context,
                                { _, hh, mm -> reminderHour = hh; reminderMinute = mm },
                                reminderHour, reminderMinute, true,
                            ).show()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Время", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                            Text("%02d:%02d".format(reminderHour, reminderMinute), style = MaterialTheme.typography.titleMedium, color = Accent)
                        }
                    }
                }
            }
        }

        Surface(
            onClick = {
                val effectiveMask = if (everyDay) EVERY_DAY else mask.coerceAtLeast(1)
                onSave(name, emoji, color, type, slots, target, effectiveMask, streakWeight, reminderOn, reminderHour, reminderMinute)
            },
            shape = RoundedCornerShape(18.dp),
            color = if (name.isBlank()) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                "Сохранить",
                style = MaterialTheme.typography.labelLarge,
                color = if (name.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }

        if (onArchive != null) {
            Surface(
                onClick = onArchive,
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "Удалить привычку",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface,
        border = if (selected) BorderStroke(1.5.dp, Accent) else null,
        modifier = modifier,
    ) {
        Box(Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Accent else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StepperRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            StepBtn("−", onMinus)
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            StepBtn("+", onPlus)
        }
    }
}

@Composable
private fun StepBtn(symbol: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(38.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    Surface(onClick = onBack, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface, modifier = Modifier.size(44.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text("←", fontSize = 22.sp, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}
