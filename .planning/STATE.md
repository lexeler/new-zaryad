# STATE: Заряд

## Project Reference

See: `.planning/PROJECT.md` (updated 2026-06-18)

**Core value:** Трекер, который хочется открывать каждый день — быстрый, плавный, с характером, подстроенный под себя.
**Current milestone:** v2 (поверх отгруженной v1)
**Current focus:** Phase 7 — Персонализация, онбординг, бэкап (Фазы 1–6 завершены)

## Mode

Автономное выполнение (YOLO / auto_advance). Прогресс персистится здесь и в `.planning/` — переживает лимит контекстного окна. Пользователь делегировал полностью; дёргать только при необходимости.

## Phases

| # | Phase | Status |
|---|-------|--------|
| 1 | Фундамент: модель данных и миграция | Completed |
| 2 | «Сегодня» и управление привычками | Completed |
| 3 | Фокус-таймер по-человечески | Completed |
| 4 | Делайт: движение и маскот | Completed |
| 5 | Богатый виджет | Completed |
| 6 | Нескучная статистика | Completed |
| 7 | Персонализация, онбординг, бэкап | Pending |
| 8 | Устройство-UAT и полировка | Pending |

## Key References

- Roadmap: `.planning/ROADMAP.md`
- Requirements: `.planning/REQUIREMENTS.md`
- Research: `.planning/research/` (FEATURES, ARCHITECTURE, WIDGET, DESIGN, SUMMARY)
- Codebase map: `.planning/codebase/`
- Build notes: `README.md` + память `project_zaryad_build` (DPI/прокси, негативный кеш Gradle)

## Build Command

```
JAVA_HOME=/home/lexeler/transcriber-app/.jdk/jdk-21.0.11+10 \
/home/lexeler/zaryad/gradlew -p /home/lexeler/zaryad :app:assembleDebug --no-daemon --max-workers=2
```
Прокси Gradle: `~/.gradle/gradle.properties` (systemProp → xray 127.0.0.1:10809). Новые зависимости (напр. Konfetti в Фазе 4) могут потребовать `--refresh-dependencies` в цикле.

## Progress Log

- **2026-06-18** — Фаза 6 завершена (STATS-01..05). Статистика переработана в «листабельную». DAO+репозиторий: `observeHabitDailyCompletion(habitId,from,to)` и `observeSubjectDailyTotalsInRange(subjectId,from,to)` для deep-dive за год. `domain/Insights.kt` (чистый, без Android): weekdayAverages/bestWeekday/habitWeekdayRates + studyInsights/habitInsights с порогами (≥4 активных дней), RU-названия дней. `ui/components/Charts.kt`: `YearHeatmap` (GitHub-style, колонки=недели/строки=дни, ступенчатая интенсивность, горизонтальный скролл с автопрокруткой к «сегодня», подписи месяцев через rememberTextMeasurer/drawText) + `Sparkline`. VM: `yearStudyDaily`/`yearHabitCompletion` (363-дн. окно) + фабрики `habitYearCompletion`/`subjectYearDaily`. StatsScreen: добавлены секции Инсайты, Год учёбы, Год привычек; deep-dive как локальный overlay (BackHandler) — тап по привычке → серия/рекорд/отметки, факты, год-хитмап, бары по дням недели, спарклайн-тренд; тап по предмету → часы/активные дни, год-хитмап, бары по месяцам и по дням недели, лучшие дни. STATS-05 подтверждён: чтение только из habit_entry/study_session (булевы поля day остались лишь в MIGRATION_1_2 над старой схемой). assembleDebug + lintDebug зелёные (APK ~15 МБ). `DayOfWeek.entries`→`values()` для Java-enum совместимости.
- **2026-06-18** — Фаза 5 завершена (WIDGET-01..05). Виджет переписан с текстового на богатый Glance-виджет. `WidgetBitmaps.kt`: кольца (renderRingsBitmap — концентрические дуги, та же модель, что ActivityRings: rings[0] внешнее, glow под закрытым) и маскот (renderMascotBitmap — молния с лицом, та же геометрия и мимика, что Mascot.kt, маппинг всех 6 настроений MascotMood, цвет тела от accent) рисуются в `Bitmap` через android.graphics.Canvas (Glance не умеет Canvas/анимации) и отдаются в `ImageProvider(bitmap)`, рендер «с запасом» 104dp/72dp × density. `WidgetColors.kt`: токены-зеркало темы. `DayWidget.kt`: SizeMode.Responsive 3 размера (140×110 / 270×110 / 270×240), диспетчеризация по LocalSize; данные считаются в provideGlance (entries/habits/study/streak/accentForKey по настройке) — кольца = до 2 BOOLEAN-привычек + учёба, mood = moodForState(streak, allRingsClosed, daysMissed) идентично VM. Быстрые действия: generic `ToggleHabitSlotAction` (habitId+slot через ActionParameters) по слотам первой BOOLEAN-привычки → toggleHabitSlot → мгновенный update(glanceId) + onChanged→updateAll. Смена дня: DayWidgetReceiver.onReceive ловит DATE_CHANGED/TIME_SET/TIMEZONE_CHANGED (goAsync+updateAll, в манифесте) + updateAll на старте процесса. Репозиторий: выделен `completeStreakDaysOnce()` (переиспользован currentStreakOnce + маскот). assembleDebug + lintDebug зелёные (APK ~14 МБ). Удалён старый ToggleExerciseAction.
- **2026-06-18** — v1 отгружена (собирается, lint 0, адверсариальное ревью 10 фиксов; на устройстве не запускалась).
- **2026-06-18** — Инициализирован GSD-проект v2: git init + базовый коммит, карта кодабазы (7 доков), config YOLO, PROJECT.md, исследование v2 (5 доков), REQUIREMENTS (42), ROADMAP (8 фаз). Старт Фазы 1.
- **2026-06-18** — Фазы 1+2 завершены. Room v2: HabitEntity + HabitEntryEntity (PK habitId+epochDay+slot, FK CASCADE), DayEntity урезан до {epochDay, note}, MIGRATION_1_2 (seed Зарядка=1/Зубы=2/Спорт=3, конвертация 5 булевых столбцов в habit_entry, пересоздание day), exportSchema=true → app/schemas/2.json закоммичен. Репозиторий/ViewModel: habit/entry flows + атомарный toggle + ensureHabitsSeeded. UI: TodayScreen полностью динамический, CounterRow, HabitsScreen (CRUD: имя/эмодзи/цвет/тип/слоты/цель/расписание/серия). Адаптированы Calendar+PDF (раскраска по streak-слотам), Stats (per-habit %), Widget (generic). assembleDebug зелёный (APK ~14.1 МБ). Серия математически идентична v1 (streakWeight только у Зарядки).
- **2026-06-18** — Фаза 4 завершена (MOTION-01..06, MASCOT-01..04, THEME-01/02). Кольца переведены на пружину с двухфазным рывком к 0.5→цель, glow под закрытым кольцом, callback onRingMilestone(0.5/1.0) → хаптик (CLOCK_TICK / CONFIRM с fallback VIRTUAL_KEY на API<30); API колец обратно совместим (Today/Study). HabitButton: scale-pop через graphicsLayer + animateColorAsState + draw-in галочка (dashPathEffect) + хаптик. AnimatedCounter (animateIntAsState) для стрика/счётчиков/центра кольца; StaggeredItem (60мс×index) для списка привычек; AnimatedContent (направленный слайд 1/4 + fade) для табов. Маскот «Заряд» (Mascot.kt, только Canvas): MascotMood {CHARGED/GOOD/IDLE/SLIPPING/DRAINED/CELEBRATING} + moodForState + daysMissed в domain; pulse/bounce/wobble/ZZZ через graphicsLayer (без рекомпозиции на кадр); mascotMood выводится в VM из серии+закрытия дня+пропусков; маскот с фразой-без-укора на TodayScreen, mood-aware StreakChip, EmptyStateMascot. Празднование: DayCompleteCelebration (Konfetti-взрыв + CELEBRATING-карточка + двойной хаптик, автозакрытие 4с), триггер по allRingsClosedToday, защита «один раз за день» через персист celebratedEpochDay в DataStore (переживает рестарт). 5 акцентных тем (lime/electric/plasma/solar/pulse) — AccentTheme в Theme.kt, ZaryadTheme(accent), MainActivity собирает ACCENT из настроек, свотчи-пикер в Настройках; default = Lime. Konfetti 2.0.5 добавлен (скачался с первого раза через прокси). assembleDebug зелёный (APK ~14 МБ).
- **2026-06-18** — Фаза 3 завершена (TIMER-01..07). Конечный автомат таймера IDLE→CONFIRM→RUNNING→PAUSED→IDLE: тап по предмету ведёт в CONFIRM (без старта FGS), явные Старт/Пауза/Продолжить/Стоп. DataStore: TIMER_PAUSED_ELAPSED_SEC + TIMER_STATE, полное время = pausedElapsedSec + (now − startMillis). StudyTimerService: ACTION_PAUSE/ACTION_RESUME, на паузе FGS не снимается (перестройка уведомления, без хронометра, кнопки Продолжить/Стоп), абсолютный startMillis в intent → redelivery после kill без потери времени; сверка состояния при старте процесса (reconcileTimer). StudyScreen переработан: выбор предмета только в IDLE (TIMER-05), крупный таймер в кольце (моноширинные цифры) + Пауза/Стоп / Продолжить/Стоп. Помодоро — настройки + цель/подсказка перерыва на экране таймера (без замены секундомера). assembleDebug зелёный (APK ~14.8 МБ).

## Next Action

Phase 7 — Персонализация, онбординг, бэкап (ONBOARD-01..04, BACKUP-01..04, THEME-03). Первый запуск → онбординг (выбор стартовых привычек + настройки напоминаний; флаг «онбординг пройден» в DataStore). Per-habit напоминания (расширить HabitEntity временем/днями + ReminderScheduler на привычку, либо отдельная таблица). Экспорт/импорт всех данных в читаемый JSON (версионированный, отклонять несовместимую версию с понятным сообщением) — привычки, записи, предметы, сессии, заметки, настройки. Мягкая серия (grace) — THEME-03. Сверяться с `.planning/research/` (ARCHITECTURE/FEATURES) и REQUIREMENTS. Room exportSchema уже включён; при изменении схемы — миграция + новый `app/schemas/3.json`.

---
*Last updated: 2026-06-18 after Phase 6 (год-хитмап GitHub-style + deep-dive по привычке/предмету + автоинсайты)*
