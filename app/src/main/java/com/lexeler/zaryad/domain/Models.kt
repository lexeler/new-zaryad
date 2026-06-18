package com.lexeler.zaryad.domain

import com.lexeler.zaryad.data.db.HabitType

// --- Привычки ---

/**
 * Метка слота для многослотовых BOOLEAN-привычек.
 * 1 слот → пустая строка; 2 → «Утром»/«Вечером»; 3+ → «Утром»/«Днём»/«Вечером»/«Ночью».
 */
fun slotLabel(slot: Int, total: Int): String = when {
    total <= 1 -> ""
    total == 2 -> if (slot == 0) "Утром" else "Вечером"
    else -> listOf("Утром", "Днём", "Вечером", "Ночью").getOrElse(slot) { "Слот ${slot + 1}" }
}

/** Стартовая привычка для онбординга и сидирования чистой установки. */
data class DefaultHabit(
    val name: String,
    val emoji: String,
    val colorArgb: Int,
    val type: HabitType,
    val slotsPerDay: Int,
    val streakWeight: Boolean,
)

/**
 * Три привычки по умолчанию. ID и поля совпадают с MIGRATION_1_2,
 * чтобы свежая установка и мигрированная база были идентичны.
 */
val DEFAULT_HABITS: List<DefaultHabit> = listOf(
    DefaultHabit("Зарядка", "⚡", 0xFFB5FF3A.toInt(), HabitType.BOOLEAN, 2, streakWeight = true),
    DefaultHabit("Зубы", "🦷", 0xFF38BDF8.toInt(), HabitType.BOOLEAN, 2, streakWeight = false),
    DefaultHabit("Спорт", "🏃", 0xFFFBBF24.toInt(), HabitType.BOOLEAN, 1, streakWeight = false),
)

/** Палитра для новых пользовательских привычек. */
val HABIT_PALETTE: List<Int> = listOf(
    0xFFB5FF3A, 0xFF38BDF8, 0xFFFBBF24, 0xFFFF4D8D, 0xFFA78BFA, 0xFF34D399,
    0xFFFB7185, 0xFF60A5FA, 0xFF22D3EE, 0xFFF59E0B,
).map { it.toInt() }

/** Эмодзи на выбор при создании привычки. */
val HABIT_EMOJI: List<String> = listOf(
    "⚡", "🦷", "🏃", "💧", "📖", "🧘", "💊", "🏋️", "🥗", "🛌", "🚭", "🎯",
)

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
