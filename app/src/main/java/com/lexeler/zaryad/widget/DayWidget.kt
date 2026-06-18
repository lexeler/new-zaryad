package com.lexeler.zaryad.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.lexeler.zaryad.Graph
import com.lexeler.zaryad.MainActivity
import com.lexeler.zaryad.data.db.HabitType
import com.lexeler.zaryad.domain.MascotMood
import com.lexeler.zaryad.domain.daysMissed
import com.lexeler.zaryad.domain.moodForState
import com.lexeler.zaryad.domain.slotLabel
import com.lexeler.zaryad.ui.theme.accentForKey
import com.lexeler.zaryad.util.todayEpochDay
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Параметры действия — какой слот какой привычки переключить. */
private val HABIT_ID_KEY = ActionParameters.Key<Long>("habitId")
private val SLOT_KEY = ActionParameters.Key<Int>("slot")

/** Готовые данные виджета (всё вычислено в provideGlance, composable только рисуют). */
private data class WidgetData(
    val streak: Int,
    val studyMin: Int,
    val mood: MascotMood,
    val accentArgb: Int,
    val ringLabels: List<RingLabelUi>,
    val quickActions: List<QuickActionUi>,
)

private data class RingLabelUi(
    val name: String,
    val value: String,
    val colorArgb: Int,
    val complete: Boolean,
)

private data class QuickActionUi(
    val habitId: Long,
    val slot: Int,
    val label: String,
    val done: Boolean,
)

class DayWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(
        setOf(
            DpSize(140.dp, 110.dp),  // S: 2×2
            DpSize(270.dp, 110.dp),  // M: 4×2
            DpSize(270.dp, 240.dp),  // L: 4×4
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Graph.init(context)
        val repo = Graph.repository
        val today = todayEpochDay()
        val entries = repo.getEntriesOnce(today)
        val habits = repo.getActiveHabitsOnce()
        val studySec = repo.studySecondsForDayOnce(today)
        val studyMin = (studySec / 60).toInt()
        val streak = repo.currentStreakOnce(today)
        val settings = Graph.settings.current()
        val goalSec = (settings.dailyStudyGoalMin * 60).coerceAtLeast(1)
        val accentArgb = accentForKey(settings.accentKey).primary.toArgb()

        // Кольца: до двух BOOLEAN-привычек + учёба — как на экране «Сегодня».
        val ringHabits = habits.filter { it.type == HabitType.BOOLEAN.name }.take(2)
        val doneByHabit = ringHabits.associate { h -> h.id to entries.count { it.habitId == h.id } }
        val rings = ringHabits.map { h ->
            val done = doneByHabit[h.id] ?: 0
            WidgetRing(done.toFloat() / h.slotsPerDay.coerceAtLeast(1), h.colorArgb)
        } + WidgetRing(studySec.toFloat() / goalSec, RingStudyArgb)

        val studyDone = studySec.toFloat() / goalSec >= 1f
        val ringLabels = ringHabits.map { h ->
            val done = doneByHabit[h.id] ?: 0
            val slots = h.slotsPerDay.coerceAtLeast(1)
            RingLabelUi("${h.emoji} ${h.name}", "$done/$slots", h.colorArgb, done >= slots)
        } + RingLabelUi("Учёба", "$studyMin м", RingStudyArgb, studyDone)

        // Закрытие дня и настроение — повторяют логику ZaryadViewModel.
        val boolDone = ringHabits.all { h -> (doneByHabit[h.id] ?: 0) >= h.slotsPerDay.coerceAtLeast(1) }
        val allClosed = ringHabits.isNotEmpty() && boolDone && studyDone
        val completeDays = repo.completeStreakDaysOnce()
        val mood = moodForState(streak, allClosed, daysMissed(completeDays, today))

        // Быстрые действия — слоты первой BOOLEAN-привычки (макс. 2 для компоновки).
        val primary = ringHabits.firstOrNull()
        val quickActions = primary?.let { p ->
            val doneSlots = entries.filter { it.habitId == p.id }.map { it.slot }.toSet()
            val slots = p.slotsPerDay.coerceIn(1, 2)
            (0 until slots).map { slot ->
                val label = slotLabel(slot, p.slotsPerDay).ifEmpty { p.name }
                QuickActionUi(p.id, slot, label, slot in doneSlots)
            }
        } ?: emptyList()

        // Bitmap рендерим «с запасом» под самый крупный размер — Glance масштабирует.
        val density = context.resources.displayMetrics.density
        val ringsProvider = ImageProvider(renderRingsBitmap(rings, (104 * density).toInt()))
        val mascotProvider = ImageProvider(renderMascotBitmap(mood, accentArgb, (72 * density).toInt()))

        val data = WidgetData(streak, studyMin, mood, accentArgb, ringLabels, quickActions)

        provideContent {
            WidgetRoot(data, ringsProvider, mascotProvider)
        }
    }
}

class DayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DayWidget()

    /** При смене календарного дня (полночь) / времени перерисовываем виджет. */
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action in DAY_CHANGE_ACTIONS) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    Graph.init(context)
                    DayWidget().updateAll(context)
                } finally {
                    pending.finish()
                }
            }
        }
    }

    private companion object {
        val DAY_CHANGE_ACTIONS = setOf(
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}

/** Переключить слот привычки прямо из виджета, без открытия приложения. */
class ToggleHabitSlotAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Graph.init(context)
        val habitId = parameters[HABIT_ID_KEY] ?: return
        val slot = parameters[SLOT_KEY] ?: 0
        // toggleHabitSlot → notifyChanged() → updateAll() обновит все экземпляры;
        // явный update(glanceId) даёт мгновенный отклик на нажатом виджете.
        Graph.repository.toggleHabitSlot(habitId, todayEpochDay(), slot)
        DayWidget().update(context, glanceId)
    }
}

// --- Composable-слой ---

@Composable
private fun WidgetRoot(data: WidgetData, rings: ImageProvider, mascot: ImageProvider) {
    val size = LocalSize.current
    when {
        size.height >= 200.dp -> LargeLayout(data, rings, mascot)
        size.width >= 250.dp -> MediumLayout(data, rings, mascot)
        else -> SmallLayout(data, rings, mascot)
    }
}

private fun streakColor(mood: MascotMood, accentArgb: Int): Color =
    if (mood == MascotMood.DRAINED || mood == MascotMood.SLIPPING) SadWidget else Color(accentArgb)

private fun streakIcon(mood: MascotMood): String =
    if (mood == MascotMood.DRAINED || mood == MascotMood.SLIPPING) "💤" else "🔥"

private fun widgetPhrase(mood: MascotMood): String = when (mood) {
    MascotMood.CELEBRATING -> "День закрыт!"
    MascotMood.CHARGED -> "Заряжен на 100%!"
    MascotMood.GOOD -> "Так держать!"
    MascotMood.IDLE -> "Начни день"
    MascotMood.SLIPPING -> "Вернёмся в ритм?"
    MascotMood.DRAINED -> "Подзарядимся?"
}

private fun rootModifier(corner: Int) = GlanceModifier
    .fillMaxSize()
    .background(ColorProvider(BgWidget))
    .cornerRadius(corner.dp)
    .clickable(actionStartActivity<MainActivity>())

// --- S: 140×110 ---

@Composable
private fun SmallLayout(data: WidgetData, rings: ImageProvider, mascot: ImageProvider) {
    Column(modifier = rootModifier(16).padding(10.dp)) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Image(provider = mascot, contentDescription = "Заряд", modifier = GlanceModifier.size(42.dp))
            Spacer(GlanceModifier.width(8.dp))
            Column {
                Text(
                    "${streakIcon(data.mood)} ${data.streak}",
                    style = TextStyle(color = ColorProvider(streakColor(data.mood, data.accentArgb)), fontSize = 20.sp, fontWeight = FontWeight.Bold),
                )
                Text("серия", style = TextStyle(color = ColorProvider(TextDim), fontSize = 10.sp))
            }
            Spacer(GlanceModifier.defaultWeight())
            Image(provider = rings, contentDescription = "прогресс", modifier = GlanceModifier.size(46.dp))
        }
        Spacer(GlanceModifier.defaultWeight())
        val action = data.quickActions.firstOrNull()
        if (action != null) {
            QuickButton(action, data.accentArgb, GlanceModifier.fillMaxWidth())
        } else {
            data.ringLabels.firstOrNull()?.let { RingLabelText(it) }
        }
    }
}

// --- M: 270×110 (две колонки) ---

@Composable
private fun MediumLayout(data: WidgetData, rings: ImageProvider, mascot: ImageProvider) {
    Row(modifier = rootModifier(16).padding(12.dp)) {
        // Левая колонка: маскот + серия + быстрые действия.
        Column(modifier = GlanceModifier.defaultWeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(provider = mascot, contentDescription = "Заряд", modifier = GlanceModifier.size(40.dp))
                Spacer(GlanceModifier.width(8.dp))
                Column {
                    Text(
                        "${streakIcon(data.mood)} ${data.streak}",
                        style = TextStyle(color = ColorProvider(streakColor(data.mood, data.accentArgb)), fontSize = 20.sp, fontWeight = FontWeight.Bold),
                    )
                    Text(widgetPhrase(data.mood), style = TextStyle(color = ColorProvider(TextDim), fontSize = 10.sp), maxLines = 1)
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            if (data.quickActions.isNotEmpty()) {
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    data.quickActions.forEachIndexed { i, a ->
                        if (i > 0) Spacer(GlanceModifier.width(6.dp))
                        QuickButton(a, data.accentArgb, GlanceModifier.defaultWeight())
                    }
                }
            }
        }
        Spacer(GlanceModifier.width(10.dp))
        // Правая колонка: кольца + компактные подписи.
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
            Image(provider = rings, contentDescription = "кольца прогресса", modifier = GlanceModifier.size(62.dp))
            Spacer(GlanceModifier.height(4.dp))
            Row {
                data.ringLabels.forEachIndexed { i, l ->
                    if (i > 0) Spacer(GlanceModifier.width(5.dp))
                    Text(l.value, style = TextStyle(color = ColorProvider(Color(l.colorArgb)), fontSize = 10.sp), maxLines = 1)
                }
            }
        }
    }
}

// --- L: 270×240 ---

@Composable
private fun LargeLayout(data: WidgetData, rings: ImageProvider, mascot: ImageProvider) {
    // Весь виджет кликабелен (rootModifier открывает приложение), поэтому отдельной
    // кнопки «Открыть» нет — вертикальный бюджет 4×4 уходит на кольца и действия.
    Column(modifier = rootModifier(20).padding(14.dp)) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Image(provider = mascot, contentDescription = "Заряд", modifier = GlanceModifier.size(56.dp))
            Spacer(GlanceModifier.width(12.dp))
            Column {
                Text(
                    "${streakIcon(data.mood)} ${data.streak}",
                    style = TextStyle(color = ColorProvider(streakColor(data.mood, data.accentArgb)), fontSize = 26.sp, fontWeight = FontWeight.Bold),
                )
                Text(widgetPhrase(data.mood), style = TextStyle(color = ColorProvider(TextMain), fontSize = 12.sp), maxLines = 1)
            }
        }
        Spacer(GlanceModifier.height(8.dp))
        Box(modifier = GlanceModifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(provider = rings, contentDescription = "кольца прогресса", modifier = GlanceModifier.size(80.dp))
                Spacer(GlanceModifier.height(6.dp))
                Row {
                    data.ringLabels.forEachIndexed { i, l ->
                        if (i > 0) Spacer(GlanceModifier.width(10.dp))
                        RingLabelBlock(l)
                    }
                }
            }
        }
        Spacer(GlanceModifier.defaultWeight())
        if (data.quickActions.isNotEmpty()) {
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                data.quickActions.forEachIndexed { i, a ->
                    if (i > 0) Spacer(GlanceModifier.width(8.dp))
                    QuickButton(a, data.accentArgb, GlanceModifier.defaultWeight())
                }
            }
        }
    }
}

// --- Вспомогательные composable ---

@Composable
private fun QuickButton(action: QuickActionUi, accentArgb: Int, modifier: GlanceModifier) {
    Box(
        modifier = modifier
            .background(ColorProvider(if (action.done) SurfaceHighWidget else Color(accentArgb)))
            .cornerRadius(12.dp)
            .clickable(
                actionRunCallback<ToggleHabitSlotAction>(
                    actionParametersOf(HABIT_ID_KEY to action.habitId, SLOT_KEY to action.slot),
                ),
            )
            .padding(vertical = 7.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (action.done) "${action.label} ✓" else "+ ${action.label}",
            style = TextStyle(
                color = ColorProvider(if (action.done) TextDim else BgWidget),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun RingLabelText(label: RingLabelUi) {
    Text(
        "${label.name} ${label.value}",
        style = TextStyle(
            color = ColorProvider(if (label.complete) Color(label.colorArgb) else TextMain),
            fontSize = 12.sp,
        ),
        maxLines = 1,
    )
}

@Composable
private fun RingLabelBlock(label: RingLabelUi) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label.value,
            style = TextStyle(color = ColorProvider(Color(label.colorArgb)), fontSize = 13.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Text(label.name, style = TextStyle(color = ColorProvider(TextDim), fontSize = 10.sp), maxLines = 1)
    }
}
