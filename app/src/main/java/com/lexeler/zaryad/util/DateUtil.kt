package com.lexeler.zaryad.util

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

val RU: Locale = Locale("ru")

fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

fun Long.toLocalDate(): LocalDate = LocalDate.ofEpochDay(this)

fun LocalDate.epochDay(): Long = toEpochDay()

/** День (epochDay по локальной таймзоне), к которому относится момент времени. */
fun epochDayOf(millis: Long): Long =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

/** «47 мин», «1 ч 23 мин», «2 ч». */
fun formatDuration(totalSec: Long): String {
    val totalMin = totalSec / 60
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h <= 0 -> "$m мин"
        m == 0L -> "$h ч"
        else -> "$h ч $m мин"
    }
}

/** «47:12» для бегущего таймера (мм:сс), либо «1:02:09» с часами. */
fun formatStopwatch(totalSec: Long): String {
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

fun monthTitle(ym: YearMonth): String {
    val name = ym.month.getDisplayName(TextStyle.FULL_STANDALONE, RU)
        .replaceFirstChar { it.titlecase(RU) }
    return "$name ${ym.year}"
}

fun weekdayShort(date: LocalDate): String =
    date.dayOfWeek.getDisplayName(TextStyle.SHORT, RU)

fun weekdayShort(day: java.time.DayOfWeek): String =
    day.getDisplayName(TextStyle.SHORT, RU)

/** Понедельник недели, содержащей дату (RU неделя начинается с пн). */
fun startOfWeek(date: LocalDate): LocalDate =
    date.minusDays(((date.dayOfWeek.value + 6) % 7).toLong())
