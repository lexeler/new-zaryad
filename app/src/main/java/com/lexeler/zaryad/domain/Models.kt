package com.lexeler.zaryad.domain

import com.lexeler.zaryad.data.db.DayEntity

// --- Хелперы по дню ---

val DayEntity.exerciseCount: Int
    get() = (if (exMorning) 1 else 0) + (if (exEvening) 1 else 0)

val DayEntity.teethCount: Int
    get() = (if (teethMorning) 1 else 0) + (if (teethEvening) 1 else 0)

/** День засчитывается в серию, когда сделаны обе зарядки (утром и вечером). */
val DayEntity.isStreakComplete: Boolean
    get() = exMorning && exEvening

/** Есть ли вообще хоть какая-то активность за день (для виджета). */
fun DayEntity.anyDone(studySeconds: Long): Boolean =
    exerciseCount > 0 || sport || teethCount > 0 || studySeconds > 0

// --- Предметы ---

data class DefaultSubject(val name: String, val color: Int)

val DEFAULT_SUBJECTS: List<DefaultSubject> = listOf(
    DefaultSubject("Русский", 0xFF4ADE80.toInt()),
    DefaultSubject("Математика", 0xFF38BDF8.toInt()),
    DefaultSubject("Физика", 0xFFA78BFA.toInt()),
    DefaultSubject("Информатика", 0xFF22D3EE.toInt()),
    DefaultSubject("Программирование", 0xFFB5FF3A.toInt()),
    DefaultSubject("Проектная деятельность", 0xFFFBBF24.toInt()),
)

/** Палитра для новых пользовательских предметов (берётся по кругу). */
val SUBJECT_PALETTE: List<Int> = listOf(
    0xFF4ADE80, 0xFF38BDF8, 0xFFA78BFA, 0xFF22D3EE, 0xFFB5FF3A, 0xFFFBBF24,
    0xFFFB7185, 0xFFF472B6, 0xFF34D399, 0xFF60A5FA, 0xFFF59E0B, 0xFFE879F9,
).map { it.toInt() }
