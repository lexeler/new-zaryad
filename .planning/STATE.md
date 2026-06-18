# STATE: Заряд

## Project Reference

See: `.planning/PROJECT.md` (updated 2026-06-18)

**Core value:** Трекер, который хочется открывать каждый день — быстрый, плавный, с характером, подстроенный под себя.
**Current milestone:** v2 (поверх отгруженной v1)
**Current focus:** Phase 1 — Фундамент: модель данных и миграция

## Mode

Автономное выполнение (YOLO / auto_advance). Прогресс персистится здесь и в `.planning/` — переживает лимит контекстного окна. Пользователь делегировал полностью; дёргать только при необходимости.

## Phases

| # | Phase | Status |
|---|-------|--------|
| 1 | Фундамент: модель данных и миграция | In Progress |
| 2 | «Сегодня» и управление привычками | Pending |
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

## Next Action

Phase 1: ввести Room v2 (HabitEntity + HabitEntryEntity), MIGRATION_1_2 (seed Зарядка/Зубы/Спорт, конвертация булевых столбцов, пересоздание day), exportSchema=true, DAO + репозиторий + ViewModel-flows, новые DataStore-ключи. Сверяться с `.planning/research/ARCHITECTURE.md` (авторитетный источник схемы и миграции).

---
*Last updated: 2026-06-18 after initialization*
