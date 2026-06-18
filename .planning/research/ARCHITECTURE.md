# v2 Data Model: Обобщение привычек

*Дата: 2026-06-18. Анализ выполнен по реальному исходнику v1.*

---

## Контекст и ограничения

В v1 пять привычек захардкожены как булевы поля `DayEntity`:
`exMorning`, `exEvening`, `teethMorning`, `teethEvening`, `sport`.
Задача v2 — сделать привычки пользовательскими, не потеряв историю.

Жёсткие ограничения:
- Room 2.8.4, Kotlin 2.2.20, minSdk 26 (API 26 не поддерживает `ALTER TABLE … DROP COLUMN`)
- Полностью офлайн, никаких новых тяжёлых зависимостей
- **Данные должны быть сохранены** — только `Migration`, не `fallbackToDestructiveMigration`
- Стиль кода: без AI-следов, комментарии на русском, идентификаторы на английском

---

## Решение: сводная таблица

| Вопрос | Решение |
|--------|---------|
| Как хранить привычки | `HabitEntity` (определение) + `HabitEntryEntity` (записи) |
| Что делать с булевыми столбцами `day` | Пересоздать таблицу без них; данные перенести через `habit_entry` |
| Таймер учёбы | Оставить отдельным (`SubjectEntity` + `StudySessionEntity` без изменений) |
| Миграция или пересоздание | **Только миграция** — `Migration(1, 2)` с ручным SQL |
| AutoMigration (`@RenameColumn` и т.д.) | Не подходит: нужно создать 2 новые таблицы, пересеять данные, перестроить `day`; AutoMigration не поддерживает это |
| Серия (streak) | Переносится в ViewModel: combine(habits, entryCounts, today) |
| Слоты утро/вечер | Числовой `slot: Int` (0 = утро, 1 = вечер) в `HabitEntryEntity` |
| Типы привычек | `BOOLEAN` (галочка/слоты) и `COUNTER` (счётчик) в v2; `TIMED` — зарезервировать, реализовать в v3 |

---

## 1. Новые сущности

### 1.1 HabitEntity

**Файл:** `data/db/Entities.kt`

```kotlin
/**
 * Определение привычки, созданной пользователем.
 * type хранится как String (HabitType.name) — совместимо с SQL-миграцией без конвертера.
 * scheduleDays — битовая маска дней: бит 0 = пн, ..., бит 6 = вс; 127 = каждый день.
 * slotsPerDay — сколько раз за день (1 = один раз, 2 = утром и вечером).
 * target — для COUNTER: целевое значение; для BOOLEAN: равно slotsPerDay (избыточно, для удобства).
 * streakWeight — учитывается ли в общей серии дня.
 */
@Entity(tableName = "habit")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val colorArgb: Int,
    val type: String,           // HabitType.name: "BOOLEAN" | "COUNTER"
    val scheduleDays: Int,      // битовая маска, 127 = ежедневно
    val slotsPerDay: Int,       // 1..N (для COUNTER всегда 1)
    val target: Int,            // для COUNTER: цель; для BOOLEAN: = slotsPerDay
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    val createdEpochDay: Long,
    val streakWeight: Boolean = true,
)

/** Тип привычки. TIMED зарезервирован для v3 — таймер учёбы остаётся отдельным. */
enum class HabitType { BOOLEAN, COUNTER, TIMED }
```

Почему `type: String` а не `@TypeConverter` с enum:
- Миграция явно INSERT-ит строку `'BOOLEAN'` — никаких конвертеров в SQL
- На стороне Kotlin читается через `HabitType.valueOf(entity.type)`
- Если в будущем добавится новый тип, достаточно добавить значение в enum

### 1.2 HabitEntryEntity

```kotlin
/**
 * Запись о выполнении одного слота привычки за конкретный день.
 *
 * Для BOOLEAN:
 *   Строка присутствует → слот выполнен. Удалить строку = снять галку.
 *   count всегда 1 (семантически не используется).
 *
 * Для COUNTER:
 *   Всегда slot = 0. count = текущее значение счётчика.
 *   Удалить строку = сбросить счётчик в 0.
 *
 * Внешний ключ с CASCADE гарантирует удаление записей при архивировании/удалении привычки.
 */
@Entity(
    tableName = "habit_entry",
    primaryKeys = ["habitId", "epochDay", "slot"],
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["epochDay"]),
        Index(value = ["habitId", "epochDay"]),
    ],
)
data class HabitEntryEntity(
    val habitId: Long,
    val epochDay: Long,
    val slot: Int,
    val count: Int = 1,
)
```

**Семантика слотов для двухслотовых привычек:**
- slot 0 → «Утром»
- slot 1 → «Вечером»
- slot 2 → «Ночью» (если slotsPerDay = 3, редкий случай)

Метки берутся из вспомогательной функции в domain-слое (`slotLabel(slot, total): String`), а не хранятся в БД — достаточно для всех реалистичных случаев v2.

### 1.3 DayEntity (урезанная)

После миграции булевы столбцы удаляются — таблица остаётся только как якорь для заметок и PDF-календаря:

```kotlin
@Entity(tableName = "day")
data class DayEntity(
    @PrimaryKey val epochDay: Long,
    val note: String? = null,
)
```

Почему пересоздаём таблицу, а не оставляем старые столбцы:
- Room сравнивает хеш схемы сущности с реальной таблицей; если в DB есть лишние столбцы (`exMorning` и т.д.), которых нет в `DayEntity`, Room падает с исключением при открытии базы
- `ALTER TABLE … DROP COLUMN` поддерживается только с SQLite 3.35 (Android 12, API 31+); minSdk = 26 — нельзя
- Единственный корректный путь: CREATE temp table → INSERT → DROP old → RENAME

---

## 2. DAO

### 2.1 HabitDao

**Файл:** `data/db/Daos.kt`

```kotlin
@Dao
interface HabitDao {
    @Query("SELECT * FROM habit WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habit ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habit WHERE id = :id")
    suspend fun getOnce(id: Long): HabitEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(habit: HabitEntity): Long

    @Update
    suspend fun update(habit: HabitEntity)

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM habit")
    suspend fun maxOrder(): Int

    @Query("SELECT COUNT(*) FROM habit WHERE archived = 0")
    suspend fun countActive(): Int
}
```

### 2.2 HabitEntryDao

```kotlin
@Dao
interface HabitEntryDao {

    // --- Чтение ---

    @Query("SELECT * FROM habit_entry WHERE epochDay = :epochDay")
    fun observeForDay(epochDay: Long): Flow<List<HabitEntryEntity>>

    @Query(
        "SELECT * FROM habit_entry WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay"
    )
    fun observeRange(from: Long, to: Long): Flow<List<HabitEntryEntity>>

    @Query(
        "SELECT * FROM habit_entry WHERE habitId = :habitId AND epochDay = :epochDay AND slot = :slot LIMIT 1"
    )
    suspend fun getEntry(habitId: Long, epochDay: Long, slot: Int): HabitEntryEntity?

    /**
     * Для вычисления серии: количество выполненных streak-слотов по дням.
     * Только неархивированные привычки с streakWeight = 1 учитываются.
     */
    @Query(
        """
        SELECT he.epochDay, COUNT(*) AS entryCount
        FROM habit_entry he
        INNER JOIN habit h ON he.habitId = h.id
        WHERE h.archived = 0 AND h.streakWeight = 1
        GROUP BY he.epochDay
        """
    )
    fun observeStreakCountsPerDay(): Flow<List<DayStreakCount>>

    // --- Запись ---

    @Upsert
    suspend fun upsert(entry: HabitEntryEntity)

    @Query(
        "DELETE FROM habit_entry WHERE habitId = :habitId AND epochDay = :epochDay AND slot = :slot"
    )
    suspend fun delete(habitId: Long, epochDay: Long, slot: Int)

    /**
     * Атомарный toggle: проверяет существование и вставляет или удаляет.
     * @Transaction гарантирует атомарность — устраняет race condition из CONCERNS.md.
     */
    @Transaction
    suspend fun toggle(habitId: Long, epochDay: Long, slot: Int): Boolean {
        return if (getEntry(habitId, epochDay, slot) != null) {
            delete(habitId, epochDay, slot)
            false
        } else {
            upsert(HabitEntryEntity(habitId, epochDay, slot))
            true
        }
    }
}

/** Проекция: число streak-слотов за день (для вычисления серии). */
data class DayStreakCount(
    val epochDay: Long,
    @ColumnInfo(name = "entryCount") val entryCount: Int,
)
```

### 2.3 DayDao (обновлённый)

```kotlin
@Dao
interface DayDao {
    @Query("SELECT * FROM day WHERE epochDay = :epochDay")
    fun observe(epochDay: Long): Flow<DayEntity?>

    @Query("SELECT * FROM day WHERE epochDay = :epochDay")
    suspend fun getOnce(epochDay: Long): DayEntity?

    @Query("SELECT * FROM day WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay")
    fun observeRange(from: Long, to: Long): Flow<List<DayEntity>>

    @Query("SELECT * FROM day ORDER BY epochDay")
    fun observeAll(): Flow<List<DayEntity>>

    @Upsert
    suspend fun upsert(day: DayEntity)
}
```

Удалённые методы: `completeDaysOnce()` — логика серии теперь в `HabitEntryDao.observeStreakCountsPerDay()`.

---

## 3. ZaryadDatabase v2

**Файл:** `data/db/ZaryadDatabase.kt`

```kotlin
@Database(
    entities = [
        DayEntity::class,
        HabitEntity::class,
        HabitEntryEntity::class,
        SubjectEntity::class,
        StudySessionEntity::class,
    ],
    version = 2,
    exportSchema = true,          // ОБЯЗАТЕЛЬНО: иначе будущие AutoMigration невозможны
)
abstract class ZaryadDatabase : RoomDatabase() {
    abstract fun dayDao(): DayDao
    abstract fun habitDao(): HabitDao
    abstract fun habitEntryDao(): HabitEntryDao
    abstract fun subjectDao(): SubjectDao
    abstract fun studyDao(): StudyDao

    companion object {
        @Volatile private var instance: ZaryadDatabase? = null

        fun get(context: Context): ZaryadDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZaryadDatabase::class.java,
                    "zaryad.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
```

**Обязательное изменение в `app/build.gradle.kts`** — добавить аргумент KSP для генерации схем:

```kotlin
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
```

После первой сборки появится `app/schemas/com.lexeler.zaryad.data.db.ZaryadDatabase/2.json`.
Добавить этот файл в git — он нужен для проверки будущих AutoMigration и как эталон схемы.

---

## 4. Migration 1→2

**Новый файл:** `data/db/Migrations.kt`

Миграция выполняет пять шагов за одну транзакцию SQLite:
1. Создаёт таблицу `habit` и сеет 3 привычки из v1 с детерминированными ID
2. Создаёт таблицу `habit_entry` с индексами
3. Конвертирует 5 булевых столбцов `day` в строки `habit_entry`
4. Пересоздаёт `day` без старых столбцов (через CREATE → INSERT → DROP → RENAME)

```kotlin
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
 * createdEpochDay берётся как MIN(epochDay) из существующей таблицы day
 * (либо 20000 ≈ 2024-10-04 для пустых баз — безопасный fallback).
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

    // Вычисляем createdEpochDay один раз и используем в трёх INSERT-ах.
    // Подзапрос выполнится три раза, что допустимо для таблицы с малым объёмом.
    val seedDay = "(SELECT COALESCE(MIN(epochDay), 20000) FROM day)"

    // Зарядка: slotsPerDay=2, streakWeight=1 (засчитывается в серию)
    db.execSQL(
        """
        INSERT INTO habit (id, name, emoji, colorArgb, type, scheduleDays, slotsPerDay, target, sortOrder, archived, createdEpochDay, streakWeight)
        VALUES (1, 'Зарядка', '⚡', -4849862, 'BOOLEAN', 127, 2, 2, 0, 0, $seedDay, 1)
        """.trimIndent()
    )

    // Зубы: slotsPerDay=2, streakWeight=0 (не входит в основную серию по умолчанию)
    db.execSQL(
        """
        INSERT INTO habit (id, name, emoji, colorArgb, type, scheduleDays, slotsPerDay, target, sortOrder, archived, createdEpochDay, streakWeight)
        VALUES (2, 'Зубы', '🦷', -13058568, 'BOOLEAN', 127, 2, 2, 1, 0, $seedDay, 0)
        """.trimIndent()
    )

    // Спорт: slotsPerDay=1, streakWeight=0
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
        "CREATE INDEX IF NOT EXISTS `idx_habit_entry_epochDay` ON `habit_entry` (`epochDay`)"
    )
    db.execSQL(
        "CREATE INDEX IF NOT EXISTS `idx_habit_entry_habitId_epochDay` ON `habit_entry` (`habitId`, `epochDay`)"
    )

    // ── Шаг 3: конвертируем булевы столбцы day → строки habit_entry ───────

    // Каждый SELECT фильтрует только строки, где флаг = 1, так что
    // дни без отметки просто не создадут запись (поведение идентично v1).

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
```

**Регистрация в `ZaryadDatabase`:**

```kotlin
Room.databaseBuilder(...)
    .addMigrations(MIGRATION_1_2)
    .build()
```

Без `addMigrations` при инкременте version Room бросит `IllegalStateException` (потребует либо миграцию, либо `fallbackToDestructiveMigration` — последнее уничтожит данные).

---

## 5. Таймер учёбы: оставить отдельным

`SubjectEntity` и `StudySessionEntity` **не изменяются**.

Обоснование:
- Учёба — это тайм-трекинг с ForegroundService, субъектами, длительностью, donut-чартом по предметам и недельной статистикой. Всё это принципиально отличается от «галочки в день».
- Сложить учёбу в `TIMED`-привычку означало бы переписать `StudyTimerService`, потерять группировку по предметам и разрушить рабочую модель `elapsed = now - startMillis`.
- На `TodayScreen` кольцо учёбы по-прежнему читается из `todayStudySeconds` (из `StudySessionEntity`) — код не меняется.
- Если в v3 понадобится «произвольный тайм-трекер», он может либо расширить существующую модель, либо добавиться как `HabitType.TIMED` с отдельным FGS. Поле `type = "TIMED"` уже зарезервировано в enum.

---

## 6. Вычисление серии (streak)

### Логика «полного дня»

День засчитывается в серию, если все неархивированные привычки с `streakWeight = true` выполнили все свои слоты за этот день.

«Ожидаемое» число слотов за день = `SUM(slotsPerDay)` по habits где `archived = false AND streakWeight = true`.

Это число статично (не зависит от дня, пока пользователь не изменит привычки) и вычисляется в ViewModel.

### Запрос

`HabitEntryDao.observeStreakCountsPerDay()` возвращает `Flow<List<DayStreakCount>>` — количество фактически заполненных streak-слотов за каждый день с хотя бы одной записью.

```kotlin
// В ZaryadViewModel:
val streak: StateFlow<StreakInfo> =
    combine(
        repo.observeAllHabits(),
        repo.observeStreakCountsPerDay(),
        _today,
    ) { habits, counts, today ->
        val expected = habits
            .filter { !it.archived && it.streakWeight }
            .sumOf { it.slotsPerDay }
        if (expected == 0) return@combine StreakInfo(0, 0)
        val completeDays = counts
            .filter { it.entryCount >= expected }
            .map { it.epochDay }
            .toSet()
        StreakInfo(currentStreak(completeDays, today), bestStreak(completeDays))
    }.stateIn(viewModelScope, started, StreakInfo(0, 0))
```

`currentStreak` и `bestStreak` из `domain/Stats.kt` не изменяются — они принимают `Set<Long>`.

**Миграционная эквивалентность:** в v1 день считался полным при `exMorning && exEvening` (streak только по зарядке). После миграции «Зарядка» — единственная привычка с `streakWeight = true`, поэтому условие «обе слоты зарядки выполнены» сохраняется точно. История серии не изменится ни на один день.

---

## 7. ZaryadRepository: добавления

**Файл:** `data/repo/ZaryadRepository.kt`

```kotlin
class ZaryadRepository(
    private val appContext: Context,
    db: ZaryadDatabase,
    val settings: SettingsRepository,
) {
    // ... существующие поля
    private val habitDao = db.habitDao()
    private val habitEntryDao = db.habitEntryDao()

    // --- Привычки: чтение ---

    fun observeHabits(): Flow<List<HabitEntity>> = habitDao.observeActive()
    fun observeAllHabits(): Flow<List<HabitEntity>> = habitDao.observeAll()

    fun observeEntriesForDay(epochDay: Long): Flow<List<HabitEntryEntity>> =
        habitEntryDao.observeForDay(epochDay)

    fun observeEntriesInRange(from: Long, to: Long): Flow<List<HabitEntryEntity>> =
        habitEntryDao.observeRange(from, to)

    fun observeStreakCountsPerDay(): Flow<List<DayStreakCount>> =
        habitEntryDao.observeStreakCountsPerDay()

    // --- Привычки: запись ---

    /** Toggle одного слота. Атомарен благодаря @Transaction в DAO. */
    suspend fun toggleHabitSlot(habitId: Long, epochDay: Long, slot: Int) {
        habitEntryDao.toggle(habitId, epochDay, slot)
        notifyChanged()
    }

    /** Установить значение счётчика. count = 0 → удалить строку. */
    suspend fun setCounter(habitId: Long, epochDay: Long, count: Int) {
        if (count > 0) {
            habitEntryDao.upsert(HabitEntryEntity(habitId, epochDay, slot = 0, count = count))
        } else {
            habitEntryDao.delete(habitId, epochDay, slot = 0)
        }
        notifyChanged()
    }

    /** Добавить новую пользовательскую привычку. */
    suspend fun addHabit(
        name: String,
        emoji: String,
        colorArgb: Int,
        type: HabitType,
        slotsPerDay: Int,
        scheduleDays: Int = 127,
        streakWeight: Boolean = false,
    ): Long {
        val order = habitDao.maxOrder() + 1
        val today = java.time.LocalDate.now().toEpochDay()
        return habitDao.insert(
            HabitEntity(
                name = name.trim(),
                emoji = emoji,
                colorArgb = colorArgb,
                type = type.name,
                scheduleDays = scheduleDays,
                slotsPerDay = slotsPerDay.coerceAtLeast(1),
                target = slotsPerDay.coerceAtLeast(1),
                sortOrder = order,
                createdEpochDay = today,
                streakWeight = streakWeight,
            )
        )
    }

    suspend fun updateHabit(habit: HabitEntity) {
        habitDao.update(habit)
        notifyChanged()
    }

    suspend fun archiveHabit(habit: HabitEntity) {
        habitDao.update(habit.copy(archived = true))
        notifyChanged()
    }

    /** Вызывается при первом старте на чистой v2-установке (без миграции). */
    suspend fun ensureHabitsSeeded() {
        if (habitDao.countActive() == 0) {
            val today = java.time.LocalDate.now().toEpochDay()
            habitDao.insert(HabitEntity(id = 0, name = "Зарядка", emoji = "⚡", colorArgb = -4849862,  type = "BOOLEAN", scheduleDays = 127, slotsPerDay = 2, target = 2, sortOrder = 0, createdEpochDay = today, streakWeight = true))
            habitDao.insert(HabitEntity(id = 0, name = "Зубы",    emoji = "🦷", colorArgb = -13058568, type = "BOOLEAN", scheduleDays = 127, slotsPerDay = 2, target = 2, sortOrder = 1, createdEpochDay = today, streakWeight = false))
            habitDao.insert(HabitEntity(id = 0, name = "Спорт",   emoji = "🏃", colorArgb = -278748,   type = "BOOLEAN", scheduleDays = 127, slotsPerDay = 1, target = 1, sortOrder = 2, createdEpochDay = today, streakWeight = false))
        }
    }

    // updateDay(epochDay, note) остаётся для сохранения заметок через CalendarScreen
    suspend fun updateNote(epochDay: Long, note: String?) {
        val cur = dayDao.getOnce(epochDay) ?: DayEntity(epochDay)
        dayDao.upsert(cur.copy(note = note))
    }
}
```

Старые методы `updateDay(epochDay, transform: (DayEntity) -> DayEntity)` и `completeDaysOnce()` удаляются. `toggleExerciseMorning` и т.д. из `ZaryadViewModel` — тоже.

---

## 8. ZaryadViewModel: изменения

**Файл:** `ui/ZaryadViewModel.kt`

```kotlin
// --- Новые StateFlow ---

val habits: StateFlow<List<HabitEntity>> =
    repo.observeHabits().stateIn(viewModelScope, started, emptyList())

val allHabits: StateFlow<List<HabitEntity>> =
    repo.observeAllHabits().stateIn(viewModelScope, started, emptyList())

val todayEntries: StateFlow<List<HabitEntryEntity>> =
    _today.flatMapLatest { repo.observeEntriesForDay(it) }
        .stateIn(viewModelScope, started, emptyList())

// streak заменяется на версию из раздела 6 выше

// --- Новые действия ---

fun toggleHabitSlot(habitId: Long, epochDay: Long, slot: Int) {
    viewModelScope.launch { repo.toggleHabitSlot(habitId, epochDay, slot) }
}

fun incrementCounter(habitId: Long, epochDay: Long, current: Int) {
    viewModelScope.launch { repo.setCounter(habitId, epochDay, current + 1) }
}

fun decrementCounter(habitId: Long, epochDay: Long, current: Int) {
    viewModelScope.launch { repo.setCounter(habitId, epochDay, (current - 1).coerceAtLeast(0)) }
}

fun addHabit(name: String, emoji: String, colorArgb: Int, type: HabitType, slotsPerDay: Int) {
    if (name.isBlank()) return
    viewModelScope.launch { repo.addHabit(name, emoji, colorArgb, type, slotsPerDay) }
}

fun updateHabit(habit: HabitEntity) {
    viewModelScope.launch { repo.updateHabit(habit) }
}

fun archiveHabit(habit: HabitEntity) {
    viewModelScope.launch { repo.archiveHabit(habit) }
}

fun updateNote(epochDay: Long, note: String?) {
    viewModelScope.launch { repo.updateNote(epochDay, note) }
}

// --- Удаляются ---
// toggleExerciseMorning, toggleExerciseEvening,
// toggleTeethMorning, toggleTeethEvening, toggleSport,
// toggleField(epochDay, transform)
```

---

## 9. TodayScreen: адаптация

Экран становится полностью динамическим. Ключевой паттерн:

```kotlin
val habits  by vm.habits.collectAsStateWithLifecycle()
val entries by vm.todayEntries.collectAsStateWithLifecycle()

// Индекс выполненных слотов по каждой привычке — O(entries.size)
val doneSlots: Map<Long, Set<Int>> = remember(entries) {
    entries.groupBy { it.habitId }
        .mapValues { (_, v) -> v.map { it.slot }.toSet() }
}
```

Для каждой привычки:
```kotlin
habits.forEach { habit ->
    val done = doneSlots[habit.id] ?: emptySet()
    val completed = done.size
    val total = habit.slotsPerDay

    when (habit.type) {
        HabitType.BOOLEAN.name -> {
            SectionTitle("${habit.emoji} ${habit.name}")
            if (total == 1) {
                HabitButton(
                    label = habit.name,
                    checked = done.contains(0),
                    color = Color(habit.colorArgb),
                    onClick = { vm.toggleHabitSlot(habit.id, todayDay.epochDay, 0) },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(total) { slot ->
                        HabitButton(
                            label = slotLabel(slot, total),
                            checked = done.contains(slot),
                            color = Color(habit.colorArgb),
                            onClick = { vm.toggleHabitSlot(habit.id, todayDay.epochDay, slot) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        HabitType.COUNTER.name -> {
            val count = entries.find { it.habitId == habit.id }?.count ?: 0
            CounterRow(habit, count, onIncrement = { vm.incrementCounter(habit.id, todayDay.epochDay, count) }, ...)
        }
    }
}
```

Вспомогательная функция в `domain/Models.kt` (без Android-зависимостей):
```kotlin
fun slotLabel(slot: Int, total: Int): String = when {
    total == 1 -> ""
    total == 2 -> if (slot == 0) "Утром" else "Вечером"
    else -> listOf("Утром", "Днём", "Вечером", "Ночью").getOrElse(slot) { "Слот ${slot + 1}" }
}
```

**Кольца `ActivityRings`:** вместо захардкоженных `exCount/2f` и `teethCount/2f` вычислять из `habits` и `doneSlots`:
```kotlin
val rings = habits
    .filter { !it.archived && it.type == HabitType.BOOLEAN.name }
    .take(2)  // первые 2 habit'а для первых двух колец; третье — учёба
    .map { h ->
        val done = doneSlots[h.id]?.size?.toFloat() ?: 0f
        RingSpec(done / h.slotsPerDay, Color(h.colorArgb))
    } + listOf(RingSpec(studySec.toFloat() / goalSec, RingStudy))
```

---

## 10. Виджет: адаптация

**Файл:** `widget/DayWidget.kt`

`ToggleExerciseAction` переходит с `repo.updateDay(today) { it.copy(exMorning = !it.exMorning) }` на:
```kotlin
class ToggleExerciseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Graph.init(context)
        val today = todayEpochDay()
        Graph.repository.toggleHabitSlot(
            habitId = EXERCISE_HABIT_ID,  // = 1L — детерминировано миграцией
            epochDay = today,
            slot = 0,
        )
        DayWidget().update(context, glanceId)
    }
}

private const val EXERCISE_HABIT_ID = 1L
```

`provideGlance` меняет чтение `day.exerciseCount` на запрос к `habit_entry`:
```kotlin
// Вместо: val exCount = day.exerciseCount
val entries = repo.getEntriesOnce(today)  // новый метод в DAO/repo
val exCount = entries.count { it.habitId == EXERCISE_HABIT_ID }
```

Добавить в `HabitEntryDao`:
```kotlin
@Query("SELECT * FROM habit_entry WHERE epochDay = :epochDay")
suspend fun getEntriesOnce(epochDay: Long): List<HabitEntryEntity>
```

---

## 11. ZaryadApp: вызов seeding

**Файл:** `ZaryadApp.kt`

```kotlin
scope.launch { Graph.repository.ensureSeeded() }         // существующий (субъекты)
scope.launch { Graph.repository.ensureHabitsSeeded() }   // новый (привычки для свежей установки)
```

---

## 12. domain/Models.kt: убрать зависимость от DayEntity-булевых

После миграции `DayEntity` больше не имеет `exMorning` и т.д., поэтому:

```kotlin
// Удалить:
val DayEntity.exerciseCount: Int
val DayEntity.teethCount: Int
val DayEntity.isStreakComplete: Boolean
fun DayEntity.anyDone(studySeconds: Long): Boolean

// Добавить:
fun slotLabel(slot: Int, total: Int): String  // описано в разделе 9
```

`anyDone` для виджета вычисляется иначе: `entries.isNotEmpty() || studyMin > 0`.

---

## 13. Запросы «за диапазон» и статистика

Существующие stats-запросы остаются на `StudySessionEntity`. Для привычек добавляются:

```kotlin
// В HabitEntryDao:

/** Количество выполненных слотов по привычке за диапазон дней. */
@Query(
    """
    SELECT he.habitId, COUNT(*) AS completedSlots
    FROM habit_entry he
    WHERE he.epochDay BETWEEN :from AND :to
    GROUP BY he.habitId
    """
)
fun observeHabitTotalsInRange(from: Long, to: Long): Flow<List<HabitRangeTotal>>

data class HabitRangeTotal(
    val habitId: Long,
    @ColumnInfo(name = "completedSlots") val completedSlots: Int,
)

/** Год-хитмап (v3): число выполненных слотов по дням за год. */
@Query(
    """
    SELECT epochDay, COUNT(*) AS completedSlots
    FROM habit_entry
    WHERE epochDay BETWEEN :from AND :to
    GROUP BY epochDay ORDER BY epochDay
    """
)
fun observeDailyCompletionInRange(from: Long, to: Long): Flow<List<DayCompletion>>

data class DayCompletion(
    val epochDay: Long,
    @ColumnInfo(name = "completedSlots") val completedSlots: Int,
)
```

Эти запросы покрывают «год-хитмап» (GitHub-style) из требований v2 и per-habit статистику.

---

## 14. Риски и подводные камни

### exportSchema = false → должно стать true

Это **блокирует** любую будущую AutoMigration. Необходимо изменить до выпуска v2, иначе каждая следующая миграция будет написана «вслепую». Добавить `schemaLocation` KSP-аргумент (раздел 3) и закоммитить `app/schemas/`.

### Миграция без транзакции по умолчанию

Room оборачивает `Migration.migrate()` в единую транзакцию. Если какой-либо `execSQL` упадёт — вся миграция откатывается, база остаётся в v1. Это безопасное поведение.

### Детерминированные seed-ID (1, 2, 3)

В `MIGRATION_1_2` мы явно указываем `id = 1, 2, 3` при INSERT. SQLite-автоинкремент начнёт с 4 для следующих пользовательских привычек. `ToggleExerciseAction` в виджете закрепляет `EXERCISE_HABIT_ID = 1L` как константу — это намеренно и документировано.

### Race condition в toggle

В v1 `updateDay` имел race (CONCERNS.md). В v2 `HabitEntryDao.toggle()` использует `@Transaction` — атомарность гарантирована Room.

### Streak при смене состава привычек

Если пользователь добавит новую привычку с `streakWeight = true`, «ожидаемое» число слотов вырастет, и исторические дни могут перестать считаться «полными». Это ожидаемое поведение (аналог изменения целей). Документировать в UI: «изменение привычек может повлиять на историческую серию».

### COUNTER тип: отдельный UX

COUNTER в архитектуре хранится корректно (slot=0, count=X), но требует отдельного UI-компонента (CounterRow с +/−). `HabitButton` не подходит. Реализацию CounterRow вынести в `ui/components/Common.kt`.

### CalendarPdf и CalendarScreen

`CalendarPdf.kt` и `CalendarScreen.kt` читают `DayEntity` (только `epochDay` и `note`). После того как убраны boolean-поля, они продолжат работать без изменений. Цветовая раскраска дней в PDF переходит с «`exMorning && exEvening`» на «число выполненных streak-слотов / ожидаемое».

---

## 15. Пошаговый план реализации (фазы)

**Фаза 1 — Схема и миграция (Data layer):**
1. `app/build.gradle.kts`: добавить `ksp { arg("room.schemaLocation", ...) }`
2. `data/db/Entities.kt`: добавить `HabitEntity`, `HabitEntryEntity`; обновить `DayEntity`
3. `data/db/Daos.kt`: добавить `HabitDao`, `HabitEntryDao`; обновить `DayDao`
4. `data/db/Migrations.kt` (новый файл): `MIGRATION_1_2`
5. `data/db/ZaryadDatabase.kt`: version=2, exportSchema=true, новые DAOs, `.addMigrations(MIGRATION_1_2)`
6. Собрать проект — сгенерируется `app/schemas/.../2.json`; закоммитить

**Фаза 2 — Repository и ViewModel:**
7. `data/repo/ZaryadRepository.kt`: добавить habit/entry методы, удалить DayEntity-toggle методы
8. `domain/Models.kt`: убрать `DayEntity`-булевы расширения, добавить `slotLabel()`
9. `ui/ZaryadViewModel.kt`: добавить новые StateFlows и action-методы, удалить старые toggleXxx

**Фаза 3 — UI:**
10. `ui/screens/TodayScreen.kt`: переписать на динамический список привычек
11. `widget/DayWidget.kt`: обновить `ToggleExerciseAction` и `provideGlance`
12. `ZaryadApp.kt`: добавить `ensureHabitsSeeded()`

**Фаза 4 — Управление привычками:**
13. `ui/screens/HabitsSettingsScreen.kt` (новый): CRUD-экран для пользовательских привычек
14. `ui/components/Common.kt`: добавить `CounterRow` для COUNTER-типа
15. Онбординг-диалог при пустом списке привычек

---

## Итог

Модель `HabitEntity` + `HabitEntryEntity` полностью покрывает все типы привычек v2, включая одиночные галочки, утро/вечер-слоты и счётчики. `Migration(1, 2)` конвертирует всю историческую data без потери ни одного дня. Учёба остаётся отдельным доменом и не затрагивается. Streak-логика переезжает в ViewModel-combine и сохраняет математически идентичный результат для существующих пользователей.

---

*Документ составлен на основе анализа реального исходника v1: `data/db/Entities.kt`, `data/db/Daos.kt`, `ui/ZaryadViewModel.kt`, `data/repo/ZaryadRepository.kt`, `domain/Models.kt`, `widget/DayWidget.kt`, `.planning/codebase/CONCERNS.md`.*
