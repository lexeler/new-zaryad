package com.lexeler.zaryad.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.lexeler.zaryad.Graph
import com.lexeler.zaryad.MainActivity
import com.lexeler.zaryad.data.db.HabitType
import com.lexeler.zaryad.util.todayEpochDay

private val Accent = Color(0xFFB5FF3A)
private val TextMain = Color(0xFFF2F5F7)
private val TextDim = Color(0xFF9AA4B2)
private val BgOk = Color(0xFF151A21)
private val BgSad = Color(0xFF2A1517)

/** ID привычки «Зарядка» — детерминирован миграцией и сидированием. */
private const val EXERCISE_HABIT_ID = 1L

/** Строка привычки для виджета. */
private data class WidgetLine(val label: String, val value: String, val complete: Boolean)

class DayWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Graph.init(context)
        val repo = Graph.repository
        val today = todayEpochDay()
        val entries = repo.getEntriesOnce(today)
        val habits = repo.getActiveHabitsOnce()
        val studyMin = (repo.studySecondsForDayOnce(today) / 60).toInt()
        val streak = repo.currentStreakOnce(today)

        val lines = habits.take(3).map { h ->
            val mine = entries.filter { it.habitId == h.id }
            if (h.type == HabitType.COUNTER.name) {
                val cur = mine.firstOrNull()?.count ?: 0
                WidgetLine("${h.emoji} ${h.name}", "$cur/${h.target}", cur >= h.target)
            } else {
                val done = mine.size
                WidgetLine("${h.emoji} ${h.name}", "$done/${h.slotsPerDay}", done >= h.slotsPerDay)
            }
        }
        val exerciseDone = entries.any { it.habitId == EXERCISE_HABIT_ID }
        val anyDone = entries.isNotEmpty() || studyMin > 0

        provideContent {
            WidgetContent(streak, studyMin, anyDone, lines, exerciseDone)
        }
    }
}

class DayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DayWidget()
}

class ToggleExerciseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Graph.init(context)
        val today = todayEpochDay()
        // Отмечаем первый слот привычки «Зарядка».
        Graph.repository.toggleHabitSlot(EXERCISE_HABIT_ID, today, 0)
        DayWidget().update(context, glanceId)
    }
}

@Composable
private fun WidgetContent(
    streak: Int,
    studyMin: Int,
    anyDone: Boolean,
    lines: List<WidgetLine>,
    exerciseDone: Boolean,
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(if (anyDone) BgOk else BgSad))
            .padding(14.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (anyDone) "🔥 $streak" else "😔 $streak",
                style = TextStyle(color = ColorProvider(if (anyDone) Accent else Color(0xFFFF7A7E)), fontSize = 22.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(GlanceModifier.defaultWeight())
            Text("Заряд", style = TextStyle(color = ColorProvider(TextDim), fontSize = 12.sp))
        }
        Spacer(GlanceModifier.height(8.dp))
        lines.forEach { line ->
            Text(
                "${line.label} ${line.value}",
                style = TextStyle(
                    color = ColorProvider(if (line.complete) Accent else TextMain),
                    fontSize = 13.sp,
                    fontWeight = if (line.complete) FontWeight.Medium else FontWeight.Normal,
                ),
            )
        }
        Text("Учёба $studyMin мин", style = TextStyle(color = ColorProvider(TextMain), fontSize = 13.sp))
        Spacer(GlanceModifier.height(10.dp))
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(ColorProvider(Accent))
                .cornerRadius(14.dp)
                .clickable(actionRunCallback<ToggleExerciseAction>())
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (exerciseDone) "Зарядка ✓" else "+ Зарядка",
                style = TextStyle(color = ColorProvider(BgOk), fontSize = 14.sp, fontWeight = FontWeight.Bold),
            )
        }
    }
}
