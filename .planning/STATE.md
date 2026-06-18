# STATE: Заряд

## Project Reference

See: `.planning/PROJECT.md` (updated 2026-06-18)

**Core value:** Трекер, который хочется открывать каждый день — быстрый, плавный, с характером, подстроенный под себя.
**Current milestone:** v2 (поверх отгруженной v1)
**Current focus:** Phase 3 — Фокус-таймер по-человечески

## Mode

Автономное выполнение (YOLO / auto_advance). Прогресс персистится здесь и в `.planning/` — переживает лимит контекстного окна. Пользователь делегировал полностью; дёргать только при необходимости.

## Phases

| # | Phase | Status |
|---|-------|--------|
| 1 | Фундамент: модель данных и миграция | Completed |
| 2 | «Сегодня» и управление привычками | Completed |
| 3 | Фокус-таймер по-человечески | Pending |
| 4 | Делайт: движение и маскот | Pending |
| 5 | Богатый виджет | Pending |
| 6 | Нескучная статистика | Pending |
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

- **2026-06-18** — v1 отгружена (собирается, lint 0, адверсариальное ревью 10 фиксов; на устройстве не запускалась).
- **2026-06-18** — Инициализирован GSD-проект v2: git init + базовый коммит, карта кодабазы (7 доков), config YOLO, PROJECT.md, исследование v2 (5 доков), REQUIREMENTS (42), ROADMAP (8 фаз). Старт Фазы 1.
- **2026-06-18** — Фазы 1+2 завершены. Room v2: HabitEntity + HabitEntryEntity (PK habitId+epochDay+slot, FK CASCADE), DayEntity урезан до {epochDay, note}, MIGRATION_1_2 (seed Зарядка=1/Зубы=2/Спорт=3, конвертация 5 булевых столбцов в habit_entry, пересоздание day), exportSchema=true → app/schemas/2.json закоммичен. Репозиторий/ViewModel: habit/entry flows + атомарный toggle + ensureHabitsSeeded. UI: TodayScreen полностью динамический, CounterRow, HabitsScreen (CRUD: имя/эмодзи/цвет/тип/слоты/цель/расписание/серия). Адаптированы Calendar+PDF (раскраска по streak-слотам), Stats (per-habit %), Widget (generic). assembleDebug зелёный (APK ~14.1 МБ). Серия математически идентична v1 (streakWeight только у Зарядки).

## Next Action

Phase 3 — Фокус-таймер по-человечески: ввести состояния таймера IDLE→CONFIRM→RUNNING→PAUSED→STOP, кнопки Старт/Пауза/Стоп, DataStore-ключи TIMER_PAUSED_ELAPSED_SEC/TIMER_STATE, ACTION_PAUSE/ACTION_RESUME в StudyTimerService, переработка StudyScreen. Привычки/учёба-домен не трогать сверх необходимого. Сверяться с `.planning/research/FEATURES.md` §5.

---
*Last updated: 2026-06-18 after Phase 1+2 (модель привычек, миграция, динамический «Сегодня», CRUD)*
