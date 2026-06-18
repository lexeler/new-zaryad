# FEATURES.md — Заряд v2 Feature Catalog

**Дата:** 2026-06-18  
**Источник:** анализ кодовой базы v1 + исследование конкурентов (Loop, HabitKit, Streaks, Habitica, Finch, Forest, Flow, Session)

---

## 1. Контекст и принципы отбора

Заряд — личный трекер на одного пользователя, нативный Android, 100% офлайн. Никакого облака, аккаунтов, соцфич. Оценка фич идёт по трём осям:

- **Стол-ставки** (table-stakes): без них приложение «неполноценное» — пользователь не поймёт, почему их нет
- **Дифференциаторы**: то, за что остаются, не скучают; «делайт»
- **Анти-фичи**: то, что раздражает пользователей в конкурентах или нарушает офлайн/приватность-принципы

Сложность оценена для **этой кодовой базы** (Room 2.8.4, Compose BOM 2025.10.01 ≈ Compose UI 1.9.x, Glance 1.1.1, minSdk 26).

---

## 2. Таблица фич

### 2.1 Table-stakes (базовые, без них неприемлемо)

| Фича | Откуда видно | Сложность | Файлы v1 |
|------|-------------|-----------|----------|
| Пользовательские привычки: добавить / редактировать / удалить / архивировать | Loop, HabitKit, почти все | Высокая — требует новой схемы БД + миграция | Entities.kt, DayEntity |
| Явный Start / Pause / Stop у таймера | #1 жалоба пользователя | Средняя — DataStore + Service refactor | StudyTimerService.kt |
| Выбор типа привычки (binary / multi-slot / counter / timed) | Loop, HabitKit | Средняя — новая колонка `habitType` в Habit entity | Entities.kt |
| Выбор расписания (ежедневно / дни недели / N раз в неделю) | Loop, HabitKit, Streaks | Средняя — `scheduleJson` или bitmask | Entities.kt |
| Индивидуальное напоминание для каждой привычки | Loop, Streaks | Средняя — ReminderScheduler refactor | ReminderScheduler.kt |
| Эмодзи и цвет для привычки | Loop, HabitKit | Низкая — UI пикер + колонки в Habit entity | — |
| Бэкап / экспорт данных в файл | HabitKit, уже в требованиях | Средняя — JSON + SAF, без новых зависимостей | — |
| Импорт данных из файла | HabitKit | Средняя — SAF file picker + Room transaction | — |
| Онбординг: первичная настройка привычек | Finch, Duolingo, HabitKit | Низкая-Средняя — HorizontalPager, 2–3 шага | ZaryadNav.kt |

### 2.2 Дифференциаторы (делают приложение живым)

| Фича | Откуда видно | Сложность | Ценность |
|------|-------------|-----------|---------|
| Год-хитмап (GitHub-style) привычек и учёбы | HabitKit — их главная «вишня» | Средняя — Canvas 52×7 grid, чистый Compose | Очень высокая: мотивация не ломать цепочку |
| Плавное заполнение колец в активных кольцах (уже есть, усилить) | уже в v1, пользователю понравилось | Низкая — tween() уже есть в Charts.kt | Высокая |
| Маскот «Заряд» (молния) с настроением в виджете и на экране | Finch — pet engagement; Duolingo — Duo; запрошено | Высокая — нужен drawable artist или процедурный Compose | Высокая для retention |
| «Мягкая серия» вместо жёсткого обнуления (grace day) | Finch, Duolingo — compassionate tech | Низкая-Средняя — логика в Stats.kt | Средняя: снижает фрустрацию |
| Инсайты: «Лучший день для учёбы — вторник» | уникально среди бесплатных | Средняя — агрегатные SQL-запросы, текстовый рендер | Высокая при росте данных |
| Deep-dive по привычке: streak, % по дням недели, 30/90/365-спарклайн | Loop, HabitKit pro-tier | Средняя — Room queries + mini Canvas | Высокая |
| Deep-dive по предмету: история, лучший день, распределение по часам | уникально для учёбы | Средняя | Высокая для учёбы |
| «Праздник» закрытия дня: анимация + тактильный отклик | Finch, Duolingo party anim | Средняя — Compose Lottie / Canvas конфетти | Высокая для удержания |
| Виджет с прогресс-кольцами (Bitmap-draw для Glance) | Duolingo-style, запрошено | Высокая — Glance не Canvas; нужен Bitmap рендер | Высокая для retention |
| Несколько размеров виджета (2×2, 4×2, 4×1) | HabitKit, Loop | Средняя — SizeMode.Responsive в Glance 1.1.1 | Средняя |
| Быстрые действия из виджета (отметить привычку без открытия) | Loop widget | Средняя — ActionCallback per habit | Средняя |
| Акцентные темы (выбор цвета интерфейса, не только #B5FF3A) | персонализация запрошена | Низкая — DataStore ключ + dynamicColorScheme / custom | Средняя |
| Режим фокуса / Помодоро (интервалы Work/Break) | Forest, Flow, Session | Средняя — countdown timer + DataStore intervals; *не* заменяет стопвотч | Средняя |
| Haptic feedback при отметке привычки и по завершению дня | Android best practice 2025 | Низкая — LocalHapticFeedback.current.performHapticFeedback() | Средняя |
| Сохранить заметку к дню (уже есть поле `note` в DayEntity) | заложено в v1 | Низкая — просто UI | Низкая-Средняя |

### 2.3 Анти-фичи (не делать)

| Анти-фича | Причина |
|-----------|---------|
| Мгновенный старт таймера по тапу на предмет (v1 pattern) | #1 жалоба; нарушает намерение |
| Жёсткое обнуление серии без grace-day | Finch показал: пользователи бросают приложение после первого пропуска |
| Streak shame notifications («ты пропустил N дней!») | Anti-pattern; Finch, Duolingo сознательно смягчают |
| Социальные фичи, лидерборды, shareable stats | Out of scope; Privacy-first принцип проекта |
| Облачный бэкап / аккаунты | Out of scope; принципиально офлайн |
| Микро-транзакции или paywall | Personal sideload |
| Сложная кастомизация виджета через отдельный экран | Glance имеет строгие ограничения; лучше умный фиксированный набор размеров |
| Gamification RPG-уровня (Habitica-style XP, квесты) | Overload для личного трекера; маскот достаточен |
| Автоматическое отслеживание через сенсоры (шаги, ЧСС) | Требует Health Connect + разрешений; усложняет; privacy |
| Встроенный браузер, сторонние SDK аналитики | Privacy; офлайн |

---

## 3. Таксономия типов привычек

Четыре типа покрывают 95%+ реальных кейсов пользователей. Тип хранится как `enum` в `HabitEntity.type`.

### 3.1 Binary (галочка)

```
BINARY — привычка выполнена / не выполнена один раз в день
```

**Примеры:** «Помедитировал», «Прочитал 10 страниц», «Был на спорте»  
**Хранение в HabitEntry:** `value = 0 или 1` (Long)  
**UI:** одна кнопка-тоггл с заполнением кольца 0→1 за 900 мс  
**Серия:** день засчитан, если `value == 1`  
**Аналог v1:** `sport` в DayEntity

---

### 3.2 Multi-slot (несколько слотов в день)

```
MULTI_SLOT — N слотов, каждый помечается отдельно; дата + слот идентифицируют запись
```

**Примеры:** «Выпить таблетки» (утром + вечером), «Зарядка» (утром + вечером), «Зубы» (утром + вечером)  
**Конфигурация:** `slotCount: Int` (2–6), `slotLabels: List<String>` (["Утром","Вечером"] или ["1","2","3"])  
**Хранение в HabitEntry:** одна запись на слот → `slotIndex: Int` (0-based) + `value = 0|1`. Либо один битовый packed Int.  
**Предпочтительный подход:** `value` = битовая маска (слот 0 = бит 0, слот 1 = бит 1). Максимум 6 слотов ≈ 6 бит. Хранить как `Long` в `HabitEntry.value`.  
**Кольцо:** `filled_slots / total_slots`  
**Серия:** день засчитан, если все слоты заполнены (`value.countOneBits() == slotCount`)  
**Аналог v1:** `exMorning + exEvening` в DayEntity  

---

### 3.3 Numeric count (счётчик с целью)

```
COUNTER — целочисленный счётчик с ежедневной целью; тап = +1, долгий тап = -1 или -N
```

**Примеры:** «Стаканы воды, цель 8», «Приседания, цель 50», «Страниц книги, цель 10»  
**Конфигурация:** `targetValue: Int`, `unit: String?` (необязательно, например «стаканов»), `countStep: Int = 1`  
**Хранение в HabitEntry:** `value` = текущее значение счётчика (Long)  
**Кольцо:** `min(value / targetValue, 1f)`  
**Серия:** день засчитан, если `value >= targetValue`  
**UX:** крупная цифра с +/- кнопками; анимация инкремента через `animateIntAsState()`  

---

### 3.4 Timed (по времени)

```
TIMED — привычка засчитана, если за день набрано >= targetMinutes минут
```

Два суб-режима:

**a) Linked (привязан к учёбе):** `linkedSubjectId != null`. Цель — набрать `targetMinutes` по конкретному предмету. Данные берутся из таблицы `study_session` — отдельно вводить ничего не нужно.

**b) Standalone:** отдельный простой таймер (без FGS). Например, «Медитация, 15 мин». Нажал Старт → накапливает elapsed локально в ViewModel через `nowMillis` тикер; Стоп → записывает в HabitEntry.value в секундах. Нет уведомления, нет фонового выживания — для коротких сессий (< 1 ч) это нормально.

**Хранение в HabitEntry:** `value` = накопленные секунды (Long)  
**Кольцо:** `min(value.toFloat() / (targetMinutes * 60), 1f)`  
**Серия:** день засчитан, если `value >= targetMinutes * 60`  

---

### Хранение конфигурации типа

Избегать отдельной таблицы для конфигурации. Вместо этого — JSON-поле `typeConfig` в `HabitEntity`:

```kotlin
@Entity(tableName = "habit")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String = "",          // одиночный эмодзи или пустая строка
    val color: Int,                  // ARGB
    val type: HabitType,             // enum: BINARY / MULTI_SLOT / COUNTER / TIMED
    val typeConfig: String = "{}",   // JSON: slotCount, targetValue, unit, linkedSubjectId, …
    val scheduleType: ScheduleType,  // enum: EVERY_DAY / WEEKDAYS / N_PER_WEEK / SLOTS
    val scheduleConfig: String = "{}",// JSON: weekdayBitmask, nPerWeek, morningSlot, eveningSlot
    val reminderMillis: Long = -1L,  // время дня в мс от полуночи, -1 = нет
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    val createdEpochDay: Long,
)
```

Конфиг сериализовать через `kotlinx.serialization` (`@Serializable` data classes) или вручную через `org.json.JSONObject` (уже в SDK, ноль зависимостей). Выбор в пользу `org.json.JSONObject` — нет новой зависимости.

---

## 4. Варианты расписания

### 4.1 Every day (каждый день)

```
EVERY_DAY — привычка отображается каждый день без исключений
```
scheduleConfig: `{}`  
Серия: любой пропущенный день разрывает серию (если не grace-day).

---

### 4.2 Specific weekdays (конкретные дни недели)

```
WEEKDAYS — бitmask дней (Monday=1, Tuesday=2, Wednesday=4, …, Sunday=64)
```
scheduleConfig: `{"mask": 42}` (понедельник + среда + пятница = 1+4+8 = ... зависит от нумерации)  
Используем `java.time.DayOfWeek.value` (1=Mon, 7=Sun) → бит = `1 shl (dayOfWeek.value - 1)`.  
Серия: пропуск в non-scheduled день НЕ разрывает серию.

---

### 4.3 N times per week (N раз в неделю)

```
N_PER_WEEK — нужно выполнить N раз за любую calendar week (Пн–Вс)
```
scheduleConfig: `{"n": 3}`  
**Хранение:** обычные HabitEntry по дням. Заполненность считается за ISO-неделю через SQL: `SUM(value > 0) WHERE weekOfYear = X GROUP BY weekOfYear`.  
**Серия на уровне «неделя»:** текущая цепочка завершённых ISO-недель.  
Это отличается от day-streak — реализовать как отдельную функцию `weekStreak(entries, n, today)` в `domain/Stats.kt`.

---

### 4.4 Morning + Evening slots (явные временные слоты)

Реализуется как **MULTI_SLOT** с `slotCount=2, slotLabels=["Утром","Вечером"]`. Расписание EVERY_DAY или WEEKDAYS.  
Опционально: напоминание #1 утром (reminderMorningMillis) и напоминание #2 вечером (reminderEveningMillis) — два отдельных alarm в ReminderScheduler.

---

## 5. Фокус-таймер: дизайн Start / Pause / Stop

### 5.1 Проблема v1

В v1 тап на предмет немедленно вызывает `StudyTimerService.start()` — нет подтверждения, нет паузы, случайный старт.

### 5.2 Новая модель состояний

```
IDLE → [tap subject chip] → CONFIRM (показать крупный таймер + START) →
[START] → RUNNING →
[PAUSE] → PAUSED →
[RESUME] → RUNNING →
[STOP] → записать сессию → IDLE
```

CONFIRM — промежуточное состояние: предмет выбран, но FGS ещё не запущен. Это позволяет отменить случайный тап.

### 5.3 Хранение паузы

Текущий подход `elapsed = now - startMillis` надёжен и переживает kill. Для паузы добавить два новых DataStore-ключа:

```kotlin
val TIMER_PAUSED_ELAPSED_SEC = longPreferencesKey("timer_paused_elapsed_sec")
// Хранит накопленные секунды в момент паузы. 0L = таймер не на паузе.
```

Логика:
- **Running:** `elapsed = (now - startMillis) / 1000 + pausedElapsedSec`
- **При паузе:** сохранить `pausedElapsedSec = currentElapsed`; остановить FGS foreground (но не убивать сервис) или показать «на паузе» уведомление
- **При продолжении:** `startMillis = System.currentTimeMillis()`; `startForeground()` заново; elapsed снова считается от нового `startMillis` плюс `pausedElapsedSec`
- **При стопе:** `totalSec = pausedElapsedSec + (if running: (now - startMillis) / 1000 else 0)`

Изменения в **StudyTimerService:**
- Добавить `ACTION_PAUSE` и `ACTION_RESUME`
- При `PAUSE`: обновить уведомление на «⏸ Пауза · {subjectName}», сохранить `pausedElapsedSec`, вызвать `ServiceCompat.stopForeground(STOP_FOREGROUND_DETACH)` — уведомление остаётся, FGS badge снимается (API 24+)
- При `RESUME`: пересчитать `startMillis`, поднять foreground заново
- `TIMER_PAUSED_ELAPSED_SEC` сбросить в 0 при `STOP`

### 5.4 UI таймера

**TimerCard (в StudyScreen):**
```
┌─────────────────────────────┐
│  Математика           [✕]  │  ← выбранный предмет + кнопка отмены
│                             │
│       00:07:42              │  ← крупный текст 56sp, анимированный
│                             │
│   [  ПАУЗА  ]  [  СТОП  ]  │  ← кнопки появляются при RUNNING
│                             │
│   или [  СТАРТ  ]           │  ← кнопка при CONFIRM/PAUSED
└─────────────────────────────┘
```

Выбор предмета показывать только когда `timerState == IDLE`. При `RUNNING/PAUSED` — только управление текущей сессией.

**Помодоро-режим (опционально, средняя сложность):**  
Настройка в SettingsScreen: `pomodoroEnabled: Boolean`, `focusMin: Int` (25 по умолчанию), `breakMin: Int` (5). При включении таймер считается вниз от `focusMin * 60`. По завершении — haptic + уведомление «Пора отдохнуть». Переключение Work↔Break автоматическое или по кнопке. Сессия в Room записывается только для Work-интервалов.

---

## 6. Статистика: нескучный дизайн

### 6.1 Год-хитмап

**Что:** 52-колоночная, 7-строчная сетка ячеек (одна ячейка = один день). Цвет = интенсивность (3–5 уровней от «нет активности» до «всё выполнено»).  
**Для привычек:** цвет = `completedHabits / totalScheduledHabits` в этот день.  
**Для учёбы:** цвет = `min(studyMinutes / dailyGoalMin, 1f)`.  

**Реализация: чистый Canvas** (рекомендуется, без новых зависимостей):

```kotlin
@Composable
fun YearHeatmap(
    data: Map<Long, Float>,       // epochDay → intensity [0f..1f]
    startEpochDay: Long,          // первый день года (или 365 дней назад)
    today: Long,
    baseColor: Color,
    modifier: Modifier = Modifier,
)
```

52 колонки × 7 строк ≈ 364 ячейки. Размер ячейки 12–14dp с 2dp gap. Общая ширина ~728dp — нужен горизонтальный скролл (`Modifier.horizontalScroll()`). Правая часть = текущая неделя. Подписи месяцев над столбцами (через `drawIntoCanvas {}` + `drawText()`).

**Альтернатива:** `com.kizitonwose.calendar:compose:2.9.x` — `HeatMapCalendar()`. Текущая BOM 2025.10.01 ≈ Compose UI 1.9.x, что соответствует версии библиотеки `2.9.x` (таблица совместимости kizitonwose: UI 1.9.x → lib 2.9.x). Если обновить BOM до 2026.06.00 (Compose UI 1.10.x), использовать `2.10.1`. Это внешняя зависимость ~200–300 KB, оправдана только если DIY хитмап не устраивает.

**Рекомендация:** DIY Canvas хитмап — ~150 LOC в Charts.kt, полный контроль над внешним видом, ноль новых зависимостей.

### 6.2 Deep-dive по привычке

Отдельный экран (или BottomSheet) открывается по тапу на привычку в StatsScreen:

```
HabitDetailScreen(habitId: Long)
├── Streak-карточка: текущая серия / рекорд
├── Completion rate по дням недели (7 столбцов, % за всё время)
├── Год-хитмап конкретной привычки
├── Мини-спарклайн за последние 30 дней
└── Fact-карточки: «Выполнено X раз всего», «Лучший месяц», «Среднее за неделю»
```

Новые DAO-запросы:
```sql
-- % выполнения по дню недели
SELECT (epochDay % 7) AS weekday, 
       COUNT(*) AS completed, 
       COUNT(*) * 1.0 / total_scheduled AS rate
FROM habit_entry WHERE habitId = :id AND value > 0
GROUP BY weekday

-- ежедневно за год
SELECT epochDay, value FROM habit_entry 
WHERE habitId = :id AND epochDay BETWEEN :start AND :end
```

### 6.3 Deep-dive по предмету учёбы

```
SubjectDetailScreen(subjectId: Long)
├── Всего часов (lifetime)
├── Год-хитмап
├── Топ-5 дней по времени
├── Лучший день недели (пн–вс)
└── Разбивка по месяцам (bar chart, last 12 months)
```

Новый DAO-запрос:
```sql
SELECT epochDay, SUM(durationSec) AS totalSec
FROM study_session WHERE subjectId = :id 
AND epochDay BETWEEN :from AND :to
GROUP BY epochDay ORDER BY epochDay
```

### 6.4 Инсайты (insights panel)

Автогенерируемые текстовые карточки в StatsScreen:

| Инсайт | SQL | Порог показа |
|--------|-----|-------------|
| «Лучший день для учёбы — вторник» | SUM(durationSec) GROUP BY weekday | >= 14 дней данных |
| «Зарядку ты делаешь чаще утром (83%)» | COUNT MORNING vs EVENING в habit_entry | >= 10 дней |
| «На этой неделе рекорд — X часов» | SUM текущей недели > all previous weeks | всегда |
| «Серия без пропуска: X дней» | currentStreak(today) | >= 5 дней |
| «Спорт: X раз в этом месяце, цель Y» | COUNT дней с sport в текущем месяце | всегда |

Инсайты рендерятся как горизонтальный `LazyRow` с карточками. Реализация: чистый Kotlin в `domain/Stats.kt` — `fun computeInsights(days: List<DayEntity>, entries: List<HabitEntry>, today: Long): List<Insight>`. Без дополнительных зависимостей.

### 6.5 Серия: «мягкая» vs жёсткая

Loop использует **habit score** (экспоненциальное сглаживание) — сложно объяснить пользователю. Finch и Duolingo используют **grace day** (один пропуск не разрывает серию, но можно использовать только раз в N дней).

**Рекомендация для Заряда:** опционально. Добавить в Settings: «Один пропуск в неделю не ломает серию». Флаг `graceDayEnabled: Boolean` в `Settings`. Логика в `currentStreak()` в `domain/Stats.kt`. Реализация: если пропущенный день — единственный в промежутке (окружён заполненными или является вчерашним/позавчерашним), не сбрасывать счётчик.

---

## 7. Виджет: Duolingo-level

### 7.1 Ограничения Glance 1.1.1

Glance не поддерживает `Canvas` напрямую. Кольца и кастомная графика рисуются через **Bitmap** на `android.graphics.Canvas`, затем передаются в `androidx.glance.ImageProvider(bitmap)`.

### 7.2 Размеры и контент

| Размер | Контент |
|--------|---------|
| 2×2 (80×80dp) | Маскот + цифра streak + одно кольцо прогресса дня |
| 4×2 (320×80dp) | Маскот + streak + 3 кольца (зарядка / учёба / зубы) + дата |
| 4×1 (320×40dp) | Только текст: «🔥 N» + прогресс «X/Y привычек сегодня» + кнопка первой незаполненной привычки |

Реализация в DayWidget.kt:
```kotlin
override val sizeMode = SizeMode.Responsive(
    setOf(
        DpSize(80.dp, 80.dp),
        DpSize(320.dp, 80.dp),
        DpSize(320.dp, 40.dp),
    )
)
```

### 7.3 Кольца в виджете

```kotlin
fun drawHabitRingsBitmap(rings: List<Pair<Float,Int>>, sizePx: Int): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    // рисовать концентрические дуги android.graphics.Paint + canvas.drawArc()
    return bmp
}
```

Bitmap кешировать между обновлениями (пересчитывать только при изменении значений).

### 7.4 Маскот в виджете

Простейший вариант без художника: **процедурный SVG-based Drawable** — молния (уже есть `ic_stat_zaryad`) с изменяемым цветом глаз (happy / sad / neutral) через `DrawableCompat.setTint` или через два vector drawable (`mascot_happy.xml`, `mascot_sad.xml`). Настроение: если прогресс дня > 50% → happy, иначе → neutral/sad.

### 7.5 Быстрые действия из виджета

```kotlin
class ToggleHabitAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val habitId = parameters[habitIdKey] ?: return
        Graph.init(context)
        // toggle первого незаполненного слота/значения
        Graph.repository.toggleHabit(habitId, todayEpochDay())
        DayWidget().update(context, glanceId)
    }
}
```

Ограничение: Glance ActionCallback не может принять произвольные параметры от UI — нужно использовать `ActionParameters.Key<Long>` и передавать `habitId` через `actionRunCallback<ToggleHabitAction>(ActionParameters.builder().put(habitIdKey, habit.id).build())`.

---

## 8. Персонализация

### 8.1 Акцентный цвет

Добавить `Settings.accentColor: Int` (по умолчанию `0xFFB5FF3A`). В `ZaryadTheme` использовать `MaterialTheme.colorScheme.primary` вместо хардкода `Accent`. Пикер: горизонтальный `LazyRow` из 8–10 предустановленных цветов + «свой» через `ColorDialog`.

Предустановленные: `#B5FF3A` (нео-зелёный, текущий), `#FF6B6B` (красный), `#4ECDC4` (бирюза), `#FFE66D` (жёлтый), `#A8E6CF` (мятный), `#FF8B94` (коралл), `#6C5CE7` (фиолетовый), `#00CEC9` (морской).

### 8.2 Маскот «Заряд»

Минимальный MVP: два vector drawable (`mascot_happy.xml` и `mascot_sad.xml`) — молния с двумя точками-глазами, нарисованная геометрически через `<path>`. Не требует дизайнера; Compose-программист справится через `android.graphics.Path` или XML vector.

Показывать маскота:
- В виджете (описано выше)
- На TodayScreen: плавающий маскот над кольцами с анимацией bounce (`InfiniteTransition` + `translationY`)
- На экране завершения дня (все привычки выполнены): анимированный «happy jump»

### 8.3 Темп/тема оформления

Фиксированный dark theme (уже есть, пользователю норм). Добавить только выбор акцентного цвета (п. 8.1). Не делать light theme в v2 — усложняет поддержку без очевидной ценности для one-person app.

---

## 9. Онбординг

### 9.1 Структура (3 экрана)

**Экран 1: Приветствие**
- Маскот + «Привет! Я Заряд.»
- Короткое объяснение: «Отмечай привычки, следи за учёбой»
- Кнопка «Начать»

**Экран 2: Выбор стартовых привычек**
- Список из 6–8 предустановленных привычек (чекбоксы):
  - 🏃 Зарядка (multi-slot, утром + вечером)
  - 🦷 Зубы (multi-slot, утром + вечером)
  - 🏋️ Спорт (binary, 3x/week)
  - 💊 Таблетки (multi-slot, утром + вечером)
  - 💧 Вода (counter, цель 8)
  - 📖 Чтение (binary, ежедневно)
  - 🧘 Медитация (timed, 10 мин)
- Кнопка «+ Своя привычка» (opens quick add)
- Кнопка «Готово»

**Экран 3: Напоминания**
- Тумблер «Утреннее напоминание» + TimePicker
- Тумблер «Вечернее напоминание» + TimePicker
- Кнопка «Погнали»

### 9.2 Реализация

- `HorizontalPager` из `androidx.compose.foundation.pager` (уже в Compose BOM, никаких новых deps)
- Флаг `onboardingComplete: Boolean` в DataStore / Settings
- Проверка в `ZaryadRoot`: если `!settings.onboardingComplete && habits.isEmpty()` → показать OnboardingScreen поверх основного контента (аналог текущего `showSettings` overlay)
- После онбординга: создать выбранные Habit-записи в Room, применить настройки напоминаний

---

## 10. Бэкап, экспорт, импорт

### 10.1 Формат файла

JSON с версией схемы. Имя файла: `zaryad_backup_YYYY-MM-DD.json`.

```json
{
  "schemaVersion": 2,
  "exportedAt": "2026-06-18T15:30:00",
  "habits": [
    {"id":1,"name":"Зарядка","emoji":"🏃","color":-5242880,"type":"MULTI_SLOT",
     "typeConfig":{"slotCount":2,"slotLabels":["Утром","Вечером"]},
     "scheduleType":"EVERY_DAY","scheduleConfig":{},"archived":false,"createdEpochDay":19900}
  ],
  "habitEntries": [
    {"habitId":1,"epochDay":19900,"value":3}
  ],
  "subjects": [
    {"id":1,"name":"Математика","color":-5816814,"sortOrder":0,"archived":false}
  ],
  "studySessions": [
    {"id":1,"subjectId":1,"epochDay":19900,"startMillis":1718700000000,"durationSec":1800}
  ],
  "legacyDays": []
}
```

### 10.2 Экспорт (Write)

1. Собрать все данные из Room через `suspend fun` в `ZaryadRepository`
2. Сериализовать в JSON через `org.json.JSONObject` / `JSONArray` (в Android SDK, ноль новых deps)
3. Записать в `Downloads` через `MediaStore.Downloads` API (API 29+) или `Environment.getExternalStoragePublicDirectory(DIRECTORY_DOWNLOADS)` (API 26–28, уже в minSdk)
4. Вернуть `Uri` для отображения Toast / Share

```kotlin
// В ZaryadRepository:
suspend fun exportToJson(): String
// В SettingsScreen или BackupScreen:
val createDoc = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("application/json")
) { uri -> uri?.let { vm.exportTo(it) } }
```

SAF `CreateDocument` — самый чистый способ, не требует `WRITE_EXTERNAL_STORAGE` (deprecated API 29+). Работает с API 21+.

### 10.3 Импорт (Read + Merge)

1. SAF `OpenDocument("application/json")` → получить Uri
2. Читать через `ContentResolver.openInputStream(uri)`
3. Парсить JSON → validate `schemaVersion`
4. **Стратегия:** full replace с подтверждением диалога («Это заменит все текущие данные»). Merge-логика сложна и опасна — для личного трекера не нужна.
5. Выполнить в одной Room `@Transaction`

```kotlin
@Transaction
suspend fun importFromBackup(backup: BackupData) {
    // 1. Очистить все таблицы
    // 2. Вставить habits, habitEntries, subjects, studySessions
}
```

Проверка целостности: если `schemaVersion > CURRENT_SCHEMA`, отказать с понятным сообщением.

### 10.4 Исключить DataStore из Google Backup

Исправить уже задокументированную проблему (CONCERNS.md): в `backup_rules.xml` исключить `datastore/settings`:
```xml
<exclude domain="file" path="datastore/settings"/>
```
Это предотвращает восстановление стало таймера из облака.

---

## 11. Схема базы данных v2

### 11.1 Новые таблицы

```kotlin
// Привычка (пользовательская или мигрированная из v1)
@Entity(tableName = "habit")
data class HabitEntity(...)

// Запись выполнения привычки за день
@Entity(
    tableName = "habit_entry",
    indices = [Index("habitId"), Index("epochDay")],
    primaryKeys = ["habitId", "epochDay"],  // составной PK: одна запись на (habit, day)
)
data class HabitEntryEntity(
    val habitId: Long,
    val epochDay: Long,
    val value: Long = 0L,   // тип-зависимо: 0/1 для binary; bitfield для multi-slot; count для counter; seconds для timed
    val note: String? = null,
)
```

`DayEntity` остаётся в БД для совместимости с CalendarScreen и PDF, но в v2 новые привычки пишутся только в `habit_entry`. Миграция: создать 3 HabitEntity (Зарядка/Зубы/Спорт) и перенести значения из `DayEntity.exMorning` и т.д. в `habit_entry` через SQL в Migration.

### 11.2 Стратегия миграции Room

**Критично:** сначала включить `exportSchema = true` и `schemaLocation` в `app/build.gradle.kts`:
```kotlin
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
```
Добавить `/schemas/` в `.gitignore` или коммитить — зависит от предпочтений. Рекомендуется коммитить для истории.

**Версия БД:** `ZaryadDatabase` сейчас `version = 1`. Переход на `version = 2`.

```kotlin
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. Создать таблицу habit
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS habit (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                name TEXT NOT NULL,
                emoji TEXT NOT NULL DEFAULT '',
                color INTEGER NOT NULL,
                type TEXT NOT NULL,
                typeConfig TEXT NOT NULL DEFAULT '{}',
                scheduleType TEXT NOT NULL,
                scheduleConfig TEXT NOT NULL DEFAULT '{}',
                reminderMillis INTEGER NOT NULL DEFAULT -1,
                sortOrder INTEGER NOT NULL DEFAULT 0,
                archived INTEGER NOT NULL DEFAULT 0,
                createdEpochDay INTEGER NOT NULL DEFAULT 0
            )
        """)
        // 2. Создать таблицу habit_entry
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS habit_entry (
                habitId INTEGER NOT NULL,
                epochDay INTEGER NOT NULL,
                value INTEGER NOT NULL DEFAULT 0,
                note TEXT,
                PRIMARY KEY(habitId, epochDay)
            )
        """)
        // 3. Seed трёх привычек из v1
        db.execSQL("""
            INSERT INTO habit (id, name, emoji, color, type, typeConfig, scheduleType, scheduleConfig, createdEpochDay)
            VALUES
              (1, 'Зарядка', '🏃', -5242880, 'MULTI_SLOT', '{"slotCount":2,"slotLabels":["Утром","Вечером"]}', 'EVERY_DAY', '{}', 0),
              (2, 'Зубы', '🦷',  -5816814, 'MULTI_SLOT', '{"slotCount":2,"slotLabels":["Утром","Вечером"]}', 'EVERY_DAY', '{}', 0),
              (3, 'Спорт', '🏋️', -16716835, 'BINARY',     '{}',                                                'N_PER_WEEK', '{"n":3}',   0)
        """)
        // 4. Перенести данные из DayEntity
        db.execSQL("""
            INSERT OR IGNORE INTO habit_entry (habitId, epochDay, value)
            SELECT 1, epochDay,
                   (CASE WHEN exMorning = 1 THEN 1 ELSE 0 END) |
                   (CASE WHEN exEvening = 1 THEN 2 ELSE 0 END)
            FROM day
            WHERE exMorning = 1 OR exEvening = 1
        """)
        db.execSQL("""
            INSERT OR IGNORE INTO habit_entry (habitId, epochDay, value)
            SELECT 2, epochDay,
                   (CASE WHEN teethMorning = 1 THEN 1 ELSE 0 END) |
                   (CASE WHEN teethEvening = 1 THEN 2 ELSE 0 END)
            FROM day
            WHERE teethMorning = 1 OR teethEvening = 1
        """)
        db.execSQL("""
            INSERT OR IGNORE INTO habit_entry (habitId, epochDay, value)
            SELECT 3, epochDay, 1 FROM day WHERE sport = 1
        """)
        // 5. Создать индексы
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_habit_entry_habitId ON habit_entry(habitId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_habit_entry_epochDay ON habit_entry(epochDay)")
    }
}
```

`DayEntity` сохранить (не дропать) — используется в CalendarScreen, PDF, поле `note`.

### 11.3 Новые DAO

```kotlin
@Dao interface HabitDao {
    @Query("SELECT * FROM habit WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<HabitEntity>>

    @Upsert suspend fun upsert(habit: HabitEntity): Long
    
    @Query("UPDATE habit SET archived = 1 WHERE id = :id")
    suspend fun archive(id: Long)
}

@Dao interface HabitEntryDao {
    @Query("SELECT * FROM habit_entry WHERE epochDay = :epochDay")
    fun observeForDay(epochDay: Long): Flow<List<HabitEntryEntity>>

    @Query("SELECT * FROM habit_entry WHERE habitId = :habitId AND epochDay BETWEEN :from AND :to ORDER BY epochDay")
    fun observeRange(habitId: Long, from: Long, to: Long): Flow<List<HabitEntryEntity>>

    @Query("SELECT epochDay, value FROM habit_entry WHERE habitId = :habitId ORDER BY epochDay")
    suspend fun getAllForHabit(habitId: Long): List<HabitEntryEntity>

    @Upsert suspend fun upsert(entry: HabitEntryEntity)
}
```

---

## 12. Новые DataStore-ключи (дополнение к v1)

```kotlin
// Таймер (добавить к существующим)
val TIMER_PAUSED_ELAPSED_SEC = longPreferencesKey("timer_paused_elapsed_sec")  // 0 = не на паузе
val TIMER_STATE = stringPreferencesKey("timer_state")  // "IDLE" | "RUNNING" | "PAUSED" | "CONFIRM"

// Настройки
val ACCENT_COLOR = intPreferencesKey("accent_color")          // ARGB Int
val GRACE_DAY_ENABLED = booleanPreferencesKey("grace_day")    // false по умолчанию
val POMODORO_ENABLED = booleanPreferencesKey("pomodoro_mode") // false
val POMODORO_FOCUS_MIN = intPreferencesKey("pomodoro_focus")  // 25
val POMODORO_BREAK_MIN = intPreferencesKey("pomodoro_break")  // 5
val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
```

---

## 13. Матрица приоритетов и сложности

| Фича | Приоритет | Сложность | Фаза рекомендована |
|------|-----------|-----------|---------------------|
| Миграция БД + Habit/HabitEntry entities | P0 — всё зависит от этого | Высокая | 1 |
| Новые DAOs + Repository методы | P0 | Средняя | 1 |
| TodayScreen: рендер пользовательских привычек | P0 | Средняя | 1 |
| Таймер: Start/Pause/Stop | P0 — главная жалоба | Средняя | 2 |
| Онбординг | P1 | Средняя | 2 |
| Создание/редактирование/удаление привычек | P0 | Средняя | 2 |
| Год-хитмап | P1 | Средняя | 3 |
| Deep-dive по привычке | P1 | Средняя | 3 |
| Маскот-drawable | P1 | Средняя | 3 |
| Виджет с кольцами (Bitmap draw) | P1 | Высокая | 3 |
| Бэкап/экспорт/импорт | P1 | Средняя | 4 |
| Акцентный цвет | P2 | Низкая | 4 |
| Haptic feedback | P2 | Низкая | 4 |
| Инсайты | P2 | Средняя | 4 |
| Помодоро | P3 | Средняя | 5 (опционально) |
| Deep-dive по предмету | P2 | Средняя | 4 |
| «Мягкая серия» (grace day) | P2 | Низкая | 4 |
| Конфетти / анимация закрытия дня | P2 | Средняя | 4 |
| Несколько размеров виджета | P3 | Средняя | 5 |

---

## 14. Конкретные рекомендации по файлам

### data/db/Entities.kt
- Добавить `HabitEntity`, `HabitEntryEntity`
- Добавить `enum class HabitType { BINARY, MULTI_SLOT, COUNTER, TIMED }` и `enum class ScheduleType { EVERY_DAY, WEEKDAYS, N_PER_WEEK }`
- Не удалять `DayEntity` — используется в CalendarScreen и PDF

### data/db/Daos.kt
- Добавить `HabitDao` и `HabitEntryDao`
- В `DayDao` добавить `@Query("SELECT * FROM day WHERE epochDay = :epochDay") fun observeOnce(epochDay: Long): Flow<DayEntity?>`

### data/db/ZaryadDatabase.kt
- Версия → 2
- `exportSchema = true` + ksp arg в build.gradle.kts
- Добавить `MIGRATION_1_2`, передать в `.addMigrations(MIGRATION_1_2)`
- Добавить `abstract fun habitDao(): HabitDao` и `abstract fun habitEntryDao(): HabitEntryDao`

### data/prefs/SettingsRepository.kt
- Добавить новые PreferencesKey (п.12)
- Добавить `TIMER_PAUSED_ELAPSED_SEC`, `TIMER_STATE`
- `Settings` data class: добавить `accentColor`, `graceDayEnabled`, `pomodoroEnabled`, `pomodoroFocusMin`, `pomodoroBreakMin`, `onboardingComplete`

### timer/StudyTimerService.kt
- Добавить `ACTION_PAUSE`, `ACTION_RESUME`
- При паузе: `TIMER_PAUSED_ELAPSED_SEC = elapsed; TIMER_STATE = PAUSED; ServiceCompat.stopForeground(STOP_FOREGROUND_DETACH)` + обновить уведомление
- При возобновлении: записать новый `TIMER_START = now`, поднять foreground заново
- `TimerUi` data class: добавить `paused: Boolean`, `pausedElapsedSec: Long`

### domain/Stats.kt
- Добавить `fun weekStreak(entries: Map<Long,Boolean>, nPerWeek: Int, today: Long): Int`
- Добавить `fun currentStreakWithGrace(complete: Set<Long>, today: Long): Int` (версия с grace-day)
- Добавить `fun computeInsights(...)` (когда накопится достаточно данных)

### domain/Models.kt
- Убрать хардкод расширений `isStreakComplete`, `exerciseCount`, `teethCount` из `DayEntity` (они станут obsolete после v2)  
  **Осторожно:** не удалять сразу — CalendarScreen и Widget всё ещё могут их использовать во время переходного периода. Пометить `@Deprecated`.

### ui/ZaryadViewModel.kt
- Добавить `habits: StateFlow<List<HabitEntity>>`
- Добавить `todayEntries: StateFlow<List<HabitEntryEntity>>`
- Добавить `fun toggleHabitEntry(habitId: Long, slotIndex: Int = 0)`
- Добавить `fun incrementHabitEntry(habitId: Long, delta: Int = 1)`
- Добавить `fun pauseTimer()`, `fun resumeTimer()`
- `timer: StateFlow<TimerUi>` расширить: добавить `state: TimerState` вместо `running: Boolean`

### ui/screens/TodayScreen.kt
- Рефакторить: вместо хардкода Зарядка/Зубы/Спорт — `LazyColumn` или `Column` по `habits`
- Кольца в ActivityRings: динамически строить из активных привычек (max 4 кольца, остальные коллапсировать)
- Добавить `greeting()` с маскотом

### ui/screens/StudyScreen.kt
- Добавить `TimerState` в `when`-ветки
- При `IDLE`: показать выбор предмета
- При `CONFIRM` (предмет выбран, таймер не запущен): показать Subject + кнопку START
- При `RUNNING`: крупный таймер + ПАУЗА + СТОП
- При `PAUSED`: таймер заморожен + ПРОДОЛЖИТЬ + СТОП

### ui/screens/StatsScreen.kt
- Добавить `YearHeatmap` (Canvas, описан в п.6.1)
- Добавить горизонтальный `LazyRow` инсайтов
- Сделать привычки и предметы кликабельными → открывать deep-dive (BottomSheet или новый экран)

### ui/components/Charts.kt
- Добавить `YearHeatmap` composable (~150 LOC)
- Добавить `SparkLine` — мини-линия/столбики за 30 дней
- Добавить `WeekdayBar` — 7 столбцов по дням недели

### widget/DayWidget.kt
- Добавить `sizeMode = SizeMode.Responsive(...)` с тремя DpSize
- Добавить `drawHabitRingsBitmap()` утилиту
- Добавить `ToggleHabitAction` с `ActionParameters.Key<Long>` для habitId
- Исправить существующий баг: toggle должен заполнять первый незанятый слот, а не всегда `exMorning`

### reminder/ReminderScheduler.kt
- Рефакторить для поддержки per-habit напоминаний
- Хранить alarm IDs: `ALARM_BASE_ID + habitId * 2 + slotIndex`
- `applyFromHabits(context, habits: List<HabitEntity>)` вместо хардкода двух будильников

---

## 15. Зависимости: что добавлять / не добавлять

| Либа | Вердикт | Причина |
|------|---------|---------|
| `org.json.JSONObject` | Использовать (уже в SDK) | Для typeConfig, scheduleConfig, backup JSON |
| `kotlinx.serialization` | Не нужна | org.json достаточен; лишний runtime |
| `com.kizitonwose.calendar:compose:2.9.x` | Опционально | Хитмап через Canvas DIY проще и без зависимости |
| Lottie | Не нужна | Маскот-анимация через Compose `InfiniteTransition` достаточна |
| Coil/Glide | Не нужна | Все ресурсы локальные (drawable XML) |
| WorkManager | Не нужна | Reminder через AlarmManager уже работает; FGS таймер не изменится |
| Hilt/Dagger | Не нужна | Graph.kt достаточен для single-module app |
| Room 2.9.x | Полезно, но не критично | Bugfixes; нужен AGP bump; не блокирует v2 |

**Итог**: v2 реализуется без новых зависимостей. `org.json.JSONObject` уже в Android SDK. Единственное потенциальное добавление — `kizitonwose/Calendar` для хитмапа, но рекомендован DIY Canvas.

---

## 16. Риски и подводные камни

1. **Миграция Room без `exportSchema`**: в v1 `exportSchema = false`, schema JSON не сохранён. Перед написанием MIGRATION_1_2 необходимо вручную восстановить DDL из `Entities.kt` — или использовать `fallbackToDestructiveMigration()` для dev-сборок (только!) и ручную миграцию для prod.

2. **Обновление виджета при добавлении Habit**: `onChanged` сейчас только в `updateDay()` и `addSession()`. При добавлении `toggleHabitEntry()` обязательно вызвать `notifyChanged()` — иначе виджет не обновится.

3. **FGS при паузе**: `ServiceCompat.stopForeground(STOP_FOREGROUND_DETACH)` убирает тип FGS, но уведомление остаётся. На API 34+ это изменит `foregroundServiceType` — нужно проверить, что не вызывает исключение при повторном `startForeground` без переподнятия сервиса. Безопаснее: при паузе просто обновить содержимое уведомления (добавить «⏸») и оставить FGS запущенным.

4. **Streak для N_PER_WEEK**: week-based streak несовместима с day-streak. Не смешивать в одном счётчике — хранить отдельно.

5. **Составной Primary Key в `habit_entry`**: `(habitId, epochDay)` — правильно для BINARY/COUNTER/TIMED. Для MULTI_SLOT это упаковка всех слотов в одно поле value (bitmask) — надо быть последовательным и не создавать несколько записей на (habit, day). Документировать соглашение в комментарии к entity.

6. **`Timer_state` в DataStore vs памяти**: добавление `TIMER_STATE` в DataStore создаёт ещё одну точку desync с реальным состоянием Service. Упростить: `TIMER_STATE` хранить только в DataStore как source-of-truth; Service читает его при старте.

7. **Bitmap в Glance**: Bitmap для колец пересоздаётся при каждом `provideGlance`. Если `provideGlance` вызывается часто (каждое `onChanged`), это создаёт ~10 KB аллокаций. Приемлемо для личного приложения, но стоит кешировать: рассчитать hash входных значений, пересоздавать только при изменении.

---

*Feature research: 2026-06-18*  
*Исследованы: Loop Habit Tracker, HabitKit, Streaks, Habitica, Finch, Forest, Flow, Pomodoro apps.*  
*Кодовая база: Room 2.8.4, Compose BOM 2025.10.01 (≈ Compose UI 1.9.x), Glance 1.1.1, Kotlin 2.2.20, minSdk 26.*
