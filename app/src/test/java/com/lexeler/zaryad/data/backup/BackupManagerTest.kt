package com.lexeler.zaryad.data.backup

import com.lexeler.zaryad.data.db.DayEntity
import com.lexeler.zaryad.data.db.HabitEntity
import com.lexeler.zaryad.data.db.HabitEntryEntity
import com.lexeler.zaryad.data.db.StudySessionEntity
import com.lexeler.zaryad.data.db.SubjectEntity
import com.lexeler.zaryad.data.prefs.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupManagerTest {

    private val habits = listOf(
        HabitEntity(
            id = 1, name = "Зарядка", emoji = "⚡", colorArgb = -4849862, type = "BOOLEAN",
            scheduleDays = 127, slotsPerDay = 2, target = 2, sortOrder = 0, archived = false,
            createdEpochDay = 20000, streakWeight = true,
            reminderEnabled = true, reminderHour = 8, reminderMinute = 15,
        ),
        HabitEntity(
            id = 2, name = "Вода", emoji = "💧", colorArgb = 100, type = "COUNTER",
            scheduleDays = 127, slotsPerDay = 1, target = 8, sortOrder = 1, archived = true,
            createdEpochDay = 20010, streakWeight = false,
        ),
    )
    private val entries = listOf(
        HabitEntryEntity(habitId = 1, epochDay = 20100, slot = 0, count = 1),
        HabitEntryEntity(habitId = 2, epochDay = 20100, slot = 0, count = 5),
    )
    private val subjects = listOf(SubjectEntity(id = 1, name = "Математика", color = 123, sortOrder = 0))
    private val sessions = listOf(
        StudySessionEntity(id = 1, subjectId = 1, epochDay = 20100, startMillis = 1_700_000_000_000, durationSec = 3600),
    )
    private val days = listOf(DayEntity(20100, "заметка дня"), DayEntity(20101, null))
    private val settings = Settings(accentKey = "plasma", graceEnabled = true, dailyStudyGoalMin = 90)

    @Test fun roundTrip_preservesAllData() {
        val json = BackupManager.export(habits, entries, subjects, sessions, days, settings, 1_700_000_111_000)
        val parsed = BackupManager.parse(json)

        assertEquals(habits, parsed.habits)
        assertEquals(entries, parsed.entries)
        assertEquals(subjects, parsed.subjects)
        assertEquals(sessions, parsed.sessions)
        assertEquals(days, parsed.days)
        // Сериализуемые поля настроек восстановлены; onboardingComplete/celebrated — дефолтные.
        assertEquals(settings, parsed.settings)
    }

    @Test fun parse_rejectsNewerSchema() {
        val json = """{"app":"zaryad","schemaVersion":999}"""
        assertThrows(IncompatibleBackupException::class.java) { BackupManager.parse(json) }
    }

    @Test fun parse_rejectsForeignFile() {
        val json = """{"app":"other","schemaVersion":1}"""
        assertThrows(IncompatibleBackupException::class.java) { BackupManager.parse(json) }
    }

    @Test fun parse_rejectsGarbage() {
        assertThrows(IncompatibleBackupException::class.java) { BackupManager.parse("не json вовсе") }
    }
}
