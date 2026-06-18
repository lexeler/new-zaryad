package com.lexeler.zaryad.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Миграция v1 → v2: обобщение фиксированных привычек в user-defined модель.
 *
 * Привычки из v1 и их seed-ID:
 *   1 = Зарядка  (exMorning=slot 0, exEvening=slot 1)
 *   2 = Зубы     (teethMorning=slot 0, teethEvening=slot 1)
 *   3 = Спорт    (sport=slot 0)
 *
 * Цвета — подписанные 32-bit Int:
 *   -4849862  = 0xFFB5FF3A (акцентный неон-зелёный, зарядка)
 *   -13058568 = 0xFF38BDF8 (голубой, зубы)
 *   -278748   = 0xFFFBBF24 (янтарный, спорт)
 *
 * scheduleDays = 127 = 0b1111111 = все 7 дней недели.
 * createdEpochDay = MIN(epochDay) из day (либо 20000 ≈ 2024-10-04 для пустых баз).
 */
val MIGRATION_1_2 = Migration(1, 2) { db: SupportSQLiteDatabase ->

    // ── Шаг 1: таблица habit ──────────────────────────────────────────────

    db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `habit` (
            `id`             INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `name`           TEXT    NOT NULL,
            `emoji`          TEXT    NOT NULL,
            `colorArgb`      INTEGER NOT NULL,
            `type`           TEXT    NOT NULL,
            `scheduleDays`   INTEGER NOT NULL,
            `slotsPerDay`    INTEGER NOT NULL,
            `target`         INTEGER NOT NULL,
            `sortOrder`      INTEGER NOT NULL,
            `archived`       INTEGER NOT NULL DEFAULT 0,
            `createdEpochDay` INTEGER NOT NULL,
            `streakWeight`   INTEGER NOT NULL DEFAULT 1
        )
        """.trimIndent()
    )

    // Дату создания берём из самого раннего размеченного дня (или fallback для пустой базы).
    val seedDay = "(SELECT COALESCE(MIN(epochDay), 20000) FROM day)"

    // Зарядка: slotsPerDay=2, streakWeight=1 (засчитывается в серию).
    db.execSQL(
        """
        INSERT INTO habit (id, name, emoji, colorArgb, type, scheduleDays, slotsPerDay, target, sortOrder, archived, createdEpochDay, streakWeight)
        VALUES (1, 'Зарядка', '⚡', -4849862, 'BOOLEAN', 127, 2, 2, 0, 0, $seedDay, 1)
        """.trimIndent()
    )

    // Зубы: slotsPerDay=2, streakWeight=0.
    db.execSQL(
        """
        INSERT INTO habit (id, name, emoji, colorArgb, type, scheduleDays, slotsPerDay, target, sortOrder, archived, createdEpochDay, streakWeight)
        VALUES (2, 'Зубы', '🦷', -13058568, 'BOOLEAN', 127, 2, 2, 1, 0, $seedDay, 0)
        """.trimIndent()
    )

    // Спорт: slotsPerDay=1, streakWeight=0.
    db.execSQL(
        """
        INSERT INTO habit (id, name, emoji, colorArgb, type, scheduleDays, slotsPerDay, target, sortOrder, archived, createdEpochDay, streakWeight)
        VALUES (3, 'Спорт', '🏃', -278748, 'BOOLEAN', 127, 1, 1, 2, 0, $seedDay, 0)
        """.trimIndent()
    )

    // ── Шаг 2: таблица habit_entry ────────────────────────────────────────

    db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `habit_entry` (
            `habitId`  INTEGER NOT NULL,
            `epochDay` INTEGER NOT NULL,
            `slot`     INTEGER NOT NULL,
            `count`    INTEGER NOT NULL DEFAULT 1,
            PRIMARY KEY(`habitId`, `epochDay`, `slot`),
            FOREIGN KEY(`habitId`) REFERENCES `habit`(`id`) ON DELETE CASCADE
        )
        """.trimIndent()
    )
    db.execSQL(
        "CREATE INDEX IF NOT EXISTS `index_habit_entry_epochDay` ON `habit_entry` (`epochDay`)"
    )
    db.execSQL(
        "CREATE INDEX IF NOT EXISTS `index_habit_entry_habitId_epochDay` ON `habit_entry` (`habitId`, `epochDay`)"
    )

    // ── Шаг 3: конвертируем булевы столбцы day → строки habit_entry ───────
    //
    // Каждый SELECT фильтрует только строки, где флаг = 1, так что дни без
    // отметки не создадут запись (поведение идентично v1).

    db.execSQL(
        "INSERT INTO habit_entry (habitId, epochDay, slot, count) SELECT 1, epochDay, 0, 1 FROM day WHERE exMorning = 1"
    )
    db.execSQL(
        "INSERT INTO habit_entry (habitId, epochDay, slot, count) SELECT 1, epochDay, 1, 1 FROM day WHERE exEvening = 1"
    )
    db.execSQL(
        "INSERT INTO habit_entry (habitId, epochDay, slot, count) SELECT 2, epochDay, 0, 1 FROM day WHERE teethMorning = 1"
    )
    db.execSQL(
        "INSERT INTO habit_entry (habitId, epochDay, slot, count) SELECT 2, epochDay, 1, 1 FROM day WHERE teethEvening = 1"
    )
    db.execSQL(
        "INSERT INTO habit_entry (habitId, epochDay, slot, count) SELECT 3, epochDay, 0, 1 FROM day WHERE sport = 1"
    )

    // ── Шаг 4: пересоздаём day без старых столбцов ───────────────────────
    //
    // ALTER TABLE … DROP COLUMN недоступен на API < 33 (SQLite < 3.35).
    // Стандартный обходной путь: CREATE temp → INSERT → DROP → RENAME.
    // ForeignKey на day отсутствуют — DROP TABLE безопасен.

    db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `day_new` (
            `epochDay` INTEGER PRIMARY KEY NOT NULL,
            `note`     TEXT
        )
        """.trimIndent()
    )
    db.execSQL("INSERT INTO day_new (epochDay, note) SELECT epochDay, note FROM day")
    db.execSQL("DROP TABLE day")
    db.execSQL("ALTER TABLE day_new RENAME TO day")
}

/**
 * Миграция v2 → v3: индивидуальные напоминания привычек.
 * Добавляем три столбца в habit с безопасными дефолтами (напоминание выключено).
 */
val MIGRATION_2_3 = Migration(2, 3) { db: SupportSQLiteDatabase ->
    db.execSQL("ALTER TABLE habit ADD COLUMN reminderEnabled INTEGER NOT NULL DEFAULT 0")
    db.execSQL("ALTER TABLE habit ADD COLUMN reminderHour INTEGER NOT NULL DEFAULT 9")
    db.execSQL("ALTER TABLE habit ADD COLUMN reminderMinute INTEGER NOT NULL DEFAULT 0")
}
