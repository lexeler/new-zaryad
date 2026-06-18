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

/**
 * Текущая серия с «мягким» режимом (grace): один пропуск между закрытыми днями
 * не обрывает серию. Сам пропущенный день в счёт не идёт — он лишь мостик.
 * Grace не запускает серию с нуля (нужен хотя бы один закрытый день в начале).
 */
fun currentStreakWithGrace(completeDays: Set<Long>, today: Long): Int {
    var streak = 0
    var graceUsed = false
    var d = if (completeDays.contains(today)) today else today - 1
    while (true) {
        if (completeDays.contains(d)) {
            streak++
            d--
        } else if (!graceUsed && streak > 0) {
            graceUsed = true
            d--
        } else {
            break
        }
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
