package com.lexeler.zaryad.domain

/**
 * Текущая серия (подряд идущие «полные» дни, заканчивающиеся сегодня/вчера).
 * Незавершённый сегодняшний день не обрывает серию — отсчёт начинается со вчера.
 */
fun currentStreak(completeDays: Set<Long>, today: Long): Int {
    var streak = 0
    var d = if (completeDays.contains(today)) today else today - 1
    while (completeDays.contains(d)) {
        streak++
        d--
    }
    return streak
}

/** Лучшая серия за всё время. */
fun bestStreak(completeDays: Collection<Long>): Int {
    if (completeDays.isEmpty()) return 0
    val sorted = completeDays.toSortedSet()
    var best = 0
    var cur = 0
    var prev: Long? = null
    for (day in sorted) {
        cur = if (prev != null && day == prev + 1) cur + 1 else 1
        if (cur > best) best = cur
        prev = day
    }
    return best
}
