package com.lexeler.zaryad.domain

import com.lexeler.zaryad.util.RU
import com.lexeler.zaryad.util.formatDuration
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

/**
 * Чистые функции для инсайтов и агрегатов статистики. Без Android-зависимостей —
 * считаются из карт «день → значение», которые UI собирает из Room-проекций.
 */

/** Полное название дня недели в именительном падеже («вторник»). */
fun weekdayName(day: DayOfWeek): String =
    day.getDisplayName(TextStyle.FULL_STANDALONE, RU)

/** «по вторникам» — для фраз вида «лучше всего идёт по вторникам». */
fun weekdayNamePlural(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "по понедельникам"
    DayOfWeek.TUESDAY -> "по вторникам"
    DayOfWeek.WEDNESDAY -> "по средам"
    DayOfWeek.THURSDAY -> "по четвергам"
    DayOfWeek.FRIDAY -> "по пятницам"
    DayOfWeek.SATURDAY -> "по субботам"
    DayOfWeek.SUNDAY -> "по воскресеньям"
}

/**
 * Средние значения по дням недели за окно [from..to] включительно.
 * Считается по всем календарным вхождениям дня недели (отсутствующий день = 0).
 */
fun weekdayAverages(values: Map<Long, Float>, from: Long, to: Long): Map<DayOfWeek, Float> {
    if (to < from) return emptyMap()
    val sums = HashMap<DayOfWeek, Float>()
    val counts = HashMap<DayOfWeek, Int>()
    var d = from
    while (d <= to) {
        val wd = LocalDate.ofEpochDay(d).dayOfWeek
        sums[wd] = (sums[wd] ?: 0f) + (values[d] ?: 0f)
        counts[wd] = (counts[wd] ?: 0) + 1
        d++
    }
    return DayOfWeek.values().associateWith { wd ->
        val c = counts[wd] ?: 0
        if (c > 0) (sums[wd] ?: 0f) / c else 0f
    }
}

/** День недели с наибольшим средним; null, если значимых данных мало. */
fun bestWeekday(values: Map<Long, Float>, from: Long, to: Long, minActiveDays: Int = 4): DayOfWeek? {
    val active = values.count { it.value > 0f }
    if (active < minActiveDays) return null
    val avgs = weekdayAverages(values, from, to)
    val best = avgs.maxByOrNull { it.value } ?: return null
    return if (best.value > 0f) best.key else null
}

/**
 * Текстовые инсайты по учёбе. Появляются только при достаточном объёме данных,
 * чтобы не выдавать случайные «лучшие дни» по паре сессий.
 */
fun studyInsights(daily: Map<Long, Long>, from: Long, to: Long): List<String> {
    val active = daily.filterValues { it > 0L }
    if (active.size < 4) return emptyList()
    val out = ArrayList<String>(3)

    val valuesF = daily.mapValues { it.value.toFloat() }
    bestWeekday(valuesF, from, to)?.let { wd ->
        out += "Лучший день учёбы — ${weekdayName(wd)}"
    }

    val peak = active.maxByOrNull { it.value }
    if (peak != null) {
        val date = LocalDate.ofEpochDay(peak.key)
        val title = "${date.dayOfMonth} ${date.month.getDisplayName(TextStyle.FULL, RU)}"
        out += "Рекордный день: $title — ${formatDuration(peak.value)}"
    }

    val totalSec = active.values.sum()
    val avgPerActive = totalSec / active.size
    out += "В среднем ${formatDuration(avgPerActive)} в активный день"

    return out
}

/**
 * Доля выполнения привычки по дням недели (0..1) за окно. Знаменатель —
 * число календарных вхождений дня недели × слотов в день.
 */
fun habitWeekdayRates(
    completion: Map<Long, Int>,
    slotsPerDay: Int,
    from: Long,
    to: Long,
): Map<DayOfWeek, Float> {
    if (to < from) return emptyMap()
    val slots = slotsPerDay.coerceAtLeast(1)
    val done = HashMap<DayOfWeek, Int>()
    val possible = HashMap<DayOfWeek, Int>()
    var d = from
    while (d <= to) {
        val wd = LocalDate.ofEpochDay(d).dayOfWeek
        done[wd] = (done[wd] ?: 0) + (completion[d] ?: 0)
        possible[wd] = (possible[wd] ?: 0) + slots
        d++
    }
    return DayOfWeek.values().associateWith { wd ->
        val p = possible[wd] ?: 0
        if (p > 0) ((done[wd] ?: 0).toFloat() / p).coerceIn(0f, 1f) else 0f
    }
}

/** Текстовые инсайты по привычке. */
fun habitInsights(
    completion: Map<Long, Int>,
    slotsPerDay: Int,
    from: Long,
    to: Long,
): List<String> {
    val activeDays = completion.count { it.value > 0 }
    if (activeDays < 4) return emptyList()
    val out = ArrayList<String>(2)

    val rates = habitWeekdayRates(completion, slotsPerDay, from, to)
    rates.maxByOrNull { it.value }?.takeIf { it.value > 0f }?.let { best ->
        out += "Лучше всего идёт ${weekdayNamePlural(best.key)}"
    }
    rates.filter { it.value > 0f }.minByOrNull { it.value }?.let { worst ->
        if (rates.any { it.value > worst.value }) {
            out += "Сложнее всего ${weekdayNamePlural(worst.key)}"
        }
    }
    return out
}
