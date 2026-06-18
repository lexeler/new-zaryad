package com.lexeler.zaryad.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class StreakTest {

    private val today = 100L

    @Test fun strictStreak_consecutive() {
        assertEquals(3, currentStreak(setOf(100L, 99L, 98L), today))
    }

    @Test fun strictStreak_todayMissingStartsYesterday() {
        // Сегодня не закрыт — серия считается со вчера и не обнуляется.
        assertEquals(2, currentStreak(setOf(99L, 98L), today))
    }

    @Test fun strictStreak_gapBreaks() {
        assertEquals(1, currentStreak(setOf(100L, 98L), today))
    }

    @Test fun grace_bridgesSingleGap() {
        // 99 закрыт, 98 пропущен, 97 закрыт → grace перешагивает один пропуск.
        assertEquals(2, currentStreakWithGrace(setOf(99L, 97L), today))
    }

    @Test fun grace_bridgesGapFromToday() {
        assertEquals(2, currentStreakWithGrace(setOf(100L, 98L), today))
    }

    @Test fun grace_twoGapsStop() {
        assertEquals(1, currentStreakWithGrace(setOf(100L, 97L), today))
    }

    @Test fun grace_doesNotStartFromNothing() {
        // Сегодня и вчера пусты — grace не выдумывает серию.
        assertEquals(0, currentStreakWithGrace(setOf(98L), today))
        assertEquals(0, currentStreakWithGrace(emptySet(), today))
    }

    @Test fun grace_neverShorterThanStrict() {
        val days = setOf(100L, 99L, 97L, 96L)
        assert(currentStreakWithGrace(days, today) >= currentStreak(days, today))
    }

    @Test fun bestStreak_findsLongestRun() {
        assertEquals(3, bestStreak(setOf(1L, 2L, 3L, 5L, 6L)))
        assertEquals(0, bestStreak(emptyList()))
        assertEquals(1, bestStreak(setOf(10L)))
    }
}
