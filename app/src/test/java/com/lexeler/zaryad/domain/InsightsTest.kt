package com.lexeler.zaryad.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class InsightsTest {

    // epochDay 4 = 1970-01-05 = понедельник.
    private fun mondays(weeks: Int): List<Long> = (0 until weeks).map { 4L + it * 7 }

    @Test fun bestWeekday_detectsDominantDay() {
        val values = HashMap<Long, Float>()
        mondays(4).forEach { values[it] = 60f }
        val best = bestWeekday(values, from = 0L, to = 27L)
        assertEquals(DayOfWeek.MONDAY, best)
    }

    @Test fun bestWeekday_nullWhenTooFewData() {
        val values = mapOf(4L to 60f, 11L to 60f) // только 2 активных дня < порога
        assertEquals(null, bestWeekday(values, from = 0L, to = 27L))
    }

    @Test fun studyInsights_emptyBelowThreshold() {
        val daily = mapOf(4L to 600L, 11L to 600L) // 2 активных дня
        assertTrue(studyInsights(daily, 0L, 27L).isEmpty())
    }

    @Test fun studyInsights_nonEmptyWithEnoughData() {
        val daily = mondays(5).associateWith { 1800L }
        val out = studyInsights(daily, 0L, 34L)
        assertTrue(out.isNotEmpty())
        assertTrue(out.any { it.startsWith("Лучший день учёбы") })
    }

    @Test fun habitWeekdayRates_fullOnActiveWeekday() {
        // Привычка с 1 слотом, закрыта во все понедельники окна → ставка понедельника = 1.0.
        val completion = mondays(4).associateWith { 1 }
        val rates = habitWeekdayRates(completion, slotsPerDay = 1, from = 0L, to = 27L)
        assertEquals(1.0f, rates[DayOfWeek.MONDAY]!!, 1e-4f)
        assertEquals(0.0f, rates[DayOfWeek.TUESDAY]!!, 1e-4f)
    }

    @Test fun weekdayName_isRussian() {
        // Проверяем, что локаль RU подхватывается (не падаем и отдаём кириллицу).
        val name = weekdayName(LocalDate.ofEpochDay(4L).dayOfWeek)
        assertTrue(name.any { it in 'а'..'я' })
    }
}
