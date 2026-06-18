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
import com.lexeler.zaryad.domain.currentStreak
import com.lexeler.zaryad.domain.exerciseCount
import com.lexeler.zaryad.domain.teethCount
import com.lexeler.zaryad.util.todayEpochDay

private val Accent = Color(0xFFB5FF3A)
private val TextMain = Color(0xFFF2F5F7)
private val TextDim = Color(0xFF9AA4B2)
private val BgOk = Color(0xFF151A21)
private val BgSad = Color(0xFF2A1517)

class DayWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Graph.init(context)
        val repo = Graph.repository
        val today = todayEpochDay()
        val day = repo.getDayOnce(today)
        val studyMin = (repo.studySecondsForDayOnce(today) / 60).toInt()
        val streak = currentStreak(repo.completeDaysOnce().toSet(), today)
        val exCount = day.exerciseCount
        val anyDone = exCount > 0 || day.sport || studyMin > 0 || day.teethCount > 0

        provideContent {
            WidgetContent(exCount, studyMin, streak, day.sport, anyDone)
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
        Graph.repository.updateDay(today) { it.copy(exMorning = !it.exMorning) }
        DayWidget().update(context, glanceId)
    }
}

@Composable
private fun WidgetContent(exCount: Int, studyMin: Int, streak: Int, sport: Boolean, anyDone: Boolean) {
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
        Text(
            "Зарядка $exCount/2",
            style = TextStyle(color = ColorProvider(if (exCount == 2) Accent else TextMain), fontSize = 14.sp, fontWeight = FontWeight.Medium),
        )
        Text("Учёба $studyMin мин", style = TextStyle(color = ColorProvider(TextMain), fontSize = 14.sp))
        if (sport) {
            Text("Спорт ✓", style = TextStyle(color = ColorProvider(Color(0xFFFFB23E)), fontSize = 13.sp))
        }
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
                text = if (exCount > 0) "Зарядка ✓" else "+ Зарядка",
                style = TextStyle(color = ColorProvider(BgOk), fontSize = 14.sp, fontWeight = FontWeight.Bold),
            )
        }
    }
}
