package com.lexeler.zaryad.data.backup

import com.lexeler.zaryad.data.db.DayEntity
import com.lexeler.zaryad.data.db.HabitEntity
import com.lexeler.zaryad.data.db.HabitEntryEntity
import com.lexeler.zaryad.data.db.StudySessionEntity
import com.lexeler.zaryad.data.db.SubjectEntity
import com.lexeler.zaryad.data.prefs.Settings
import org.json.JSONArray
import org.json.JSONObject

/** Несовместимый файл бэкапа — слишком новая версия или не наш формат. */
class IncompatibleBackupException(message: String) : Exception(message)

/** Разобранный бэкап для импорта. */
data class BackupData(
    val habits: List<HabitEntity>,
    val entries: List<HabitEntryEntity>,
    val subjects: List<SubjectEntity>,
    val sessions: List<StudySessionEntity>,
    val days: List<DayEntity>,
    val settings: Settings,
)

/**
 * Экспорт/импорт всех данных в читаемый JSON. Без сторонних библиотек —
 * только `org.json` (встроен в Android). Формат версионирован: импорт более
 * новой версии отклоняется с понятным сообщением.
 */
object BackupManager {

    const val SCHEMA_VERSION = 3
    private const val APP_MARKER = "zaryad"

    fun export(
        habits: List<HabitEntity>,
        entries: List<HabitEntryEntity>,
        subjects: List<SubjectEntity>,
        sessions: List<StudySessionEntity>,
        days: List<DayEntity>,
        settings: Settings,
        exportedAtMillis: Long,
    ): String {
        val root = JSONObject()
        root.put("app", APP_MARKER)
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAt", exportedAtMillis)

        root.put("habits", JSONArray().apply { habits.forEach { put(habitToJson(it)) } })
        root.put("entries", JSONArray().apply { entries.forEach { put(entryToJson(it)) } })
        root.put("subjects", JSONArray().apply { subjects.forEach { put(subjectToJson(it)) } })
        root.put("sessions", JSONArray().apply { sessions.forEach { put(sessionToJson(it)) } })
        root.put("days", JSONArray().apply { days.forEach { put(dayToJson(it)) } })
        root.put("settings", settingsToJson(settings))

        return root.toString(2)
    }

    /** Разобрать и проверить совместимость. Кидает [IncompatibleBackupException]. */
    fun parse(text: String): BackupData {
        val root = try {
            JSONObject(text)
        } catch (_: Exception) {
            throw IncompatibleBackupException("Файл не распознан как резервная копия «Заряд».")
        }
        if (root.optString("app") != APP_MARKER) {
            throw IncompatibleBackupException("Это не резервная копия «Заряд».")
        }
        val version = root.optInt("schemaVersion", -1)
        if (version < 1) {
            throw IncompatibleBackupException("Не указана версия резервной копии.")
        }
        if (version > SCHEMA_VERSION) {
            throw IncompatibleBackupException(
                "Копия сделана в более новой версии приложения (v$version). Обновите «Заряд».",
            )
        }

        return BackupData(
            habits = root.optJSONArray("habits").mapObjects(::habitFromJson),
            entries = root.optJSONArray("entries").mapObjects(::entryFromJson),
            subjects = root.optJSONArray("subjects").mapObjects(::subjectFromJson),
            sessions = root.optJSONArray("sessions").mapObjects(::sessionFromJson),
            days = root.optJSONArray("days").mapObjects(::dayFromJson),
            settings = settingsFromJson(root.optJSONObject("settings")),
        )
    }

    // --- entity ↔ json ---

    private fun habitToJson(h: HabitEntity) = JSONObject().apply {
        put("id", h.id)
        put("name", h.name)
        put("emoji", h.emoji)
        put("colorArgb", h.colorArgb)
        put("type", h.type)
        put("scheduleDays", h.scheduleDays)
        put("slotsPerDay", h.slotsPerDay)
        put("target", h.target)
        put("sortOrder", h.sortOrder)
        put("archived", h.archived)
        put("createdEpochDay", h.createdEpochDay)
        put("streakWeight", h.streakWeight)
        put("reminderEnabled", h.reminderEnabled)
        put("reminderHour", h.reminderHour)
        put("reminderMinute", h.reminderMinute)
    }

    private fun habitFromJson(o: JSONObject) = HabitEntity(
        id = o.getLong("id"),
        name = o.getString("name"),
        emoji = o.optString("emoji", "⚡"),
        colorArgb = o.getInt("colorArgb"),
        type = o.optString("type", "BOOLEAN"),
        scheduleDays = o.optInt("scheduleDays", 127),
        slotsPerDay = o.optInt("slotsPerDay", 1),
        target = o.optInt("target", 1),
        sortOrder = o.optInt("sortOrder", 0),
        archived = o.optBoolean("archived", false),
        createdEpochDay = o.optLong("createdEpochDay", 0L),
        streakWeight = o.optBoolean("streakWeight", false),
        reminderEnabled = o.optBoolean("reminderEnabled", false),
        reminderHour = o.optInt("reminderHour", 9),
        reminderMinute = o.optInt("reminderMinute", 0),
    )

    private fun entryToJson(e: HabitEntryEntity) = JSONObject().apply {
        put("habitId", e.habitId)
        put("epochDay", e.epochDay)
        put("slot", e.slot)
        put("count", e.count)
    }

    private fun entryFromJson(o: JSONObject) = HabitEntryEntity(
        habitId = o.getLong("habitId"),
        epochDay = o.getLong("epochDay"),
        slot = o.getInt("slot"),
        count = o.optInt("count", 1),
    )

    private fun subjectToJson(s: SubjectEntity) = JSONObject().apply {
        put("id", s.id)
        put("name", s.name)
        put("color", s.color)
        put("sortOrder", s.sortOrder)
        put("archived", s.archived)
    }

    private fun subjectFromJson(o: JSONObject) = SubjectEntity(
        id = o.getLong("id"),
        name = o.getString("name"),
        color = o.getInt("color"),
        sortOrder = o.optInt("sortOrder", 0),
        archived = o.optBoolean("archived", false),
    )

    private fun sessionToJson(s: StudySessionEntity) = JSONObject().apply {
        put("id", s.id)
        put("subjectId", s.subjectId)
        put("epochDay", s.epochDay)
        put("startMillis", s.startMillis)
        put("durationSec", s.durationSec)
    }

    private fun sessionFromJson(o: JSONObject) = StudySessionEntity(
        id = o.getLong("id"),
        subjectId = o.getLong("subjectId"),
        epochDay = o.getLong("epochDay"),
        startMillis = o.getLong("startMillis"),
        durationSec = o.getLong("durationSec"),
    )

    private fun dayToJson(d: DayEntity) = JSONObject().apply {
        put("epochDay", d.epochDay)
        put("note", d.note ?: JSONObject.NULL)
    }

    private fun dayFromJson(o: JSONObject) = DayEntity(
        epochDay = o.getLong("epochDay"),
        note = if (o.isNull("note")) null else o.getString("note"),
    )

    private fun settingsToJson(s: Settings) = JSONObject().apply {
        put("remindersEnabled", s.remindersEnabled)
        put("morningHour", s.morningHour)
        put("morningMinute", s.morningMinute)
        put("eveningHour", s.eveningHour)
        put("eveningMinute", s.eveningMinute)
        put("dailyStudyGoalMin", s.dailyStudyGoalMin)
        put("sportWeeklyGoal", s.sportWeeklyGoal)
        put("pomodoroEnabled", s.pomodoroEnabled)
        put("pomodoroFocusMin", s.pomodoroFocusMin)
        put("pomodoroBreakMin", s.pomodoroBreakMin)
        put("accentKey", s.accentKey)
        put("graceEnabled", s.graceEnabled)
    }

    private fun settingsFromJson(o: JSONObject?): Settings {
        val d = Settings()
        if (o == null) return d
        return Settings(
            remindersEnabled = o.optBoolean("remindersEnabled", d.remindersEnabled),
            morningHour = o.optInt("morningHour", d.morningHour),
            morningMinute = o.optInt("morningMinute", d.morningMinute),
            eveningHour = o.optInt("eveningHour", d.eveningHour),
            eveningMinute = o.optInt("eveningMinute", d.eveningMinute),
            dailyStudyGoalMin = o.optInt("dailyStudyGoalMin", d.dailyStudyGoalMin),
            sportWeeklyGoal = o.optInt("sportWeeklyGoal", d.sportWeeklyGoal),
            pomodoroEnabled = o.optBoolean("pomodoroEnabled", d.pomodoroEnabled),
            pomodoroFocusMin = o.optInt("pomodoroFocusMin", d.pomodoroFocusMin),
            pomodoroBreakMin = o.optInt("pomodoroBreakMin", d.pomodoroBreakMin),
            accentKey = o.optString("accentKey", d.accentKey),
            graceEnabled = o.optBoolean("graceEnabled", d.graceEnabled),
        )
    }

    private inline fun <T> JSONArray?.mapObjects(map: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        val out = ArrayList<T>(length())
        for (i in 0 until length()) {
            out += map(getJSONObject(i))
        }
        return out
    }
}
