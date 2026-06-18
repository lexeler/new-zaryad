<!-- refreshed: 2026-06-18 -->
# Architecture

**Analysis Date:** 2026-06-18

## System Overview

```text
┌─────────────────────────────────────────────────────────────────────┐
│                        UI Layer (Compose)                           │
│  MainActivity → ZaryadRoot (ZaryadNav) → Tab Screens               │
│  `ui/ZaryadNav.kt`  `ui/screens/`  `ui/components/`                │
│                    ZaryadViewModel (single VM)                      │
│                    `ui/ZaryadViewModel.kt`                          │
└───────────────────────────┬─────────────────────────────────────────┘
                            │ StateFlow / Flow
                            ▼
┌─────────────────────────────────────────────────────────────────────┐
│                       Domain Layer                                  │
│   Extension properties on DayEntity (exerciseCount, isStreak…)     │
│   Pure streak computation functions                                 │
│   `domain/Models.kt`  `domain/Stats.kt`                            │
└───────────────────────────┬─────────────────────────────────────────┘
                            │ suspend / Flow
                            ▼
┌─────────────────────────────────────────────────────────────────────┐
│                       Data Layer                                    │
│  ZaryadRepository (facade)        SettingsRepository (DataStore)   │
│  `data/repo/ZaryadRepository.kt`  `data/prefs/SettingsRepository.kt`│
│                    ↓                              ↓                 │
│  ZaryadDatabase (Room)            DataStore<Preferences>            │
│  `data/db/ZaryadDatabase.kt`      (file: "settings")               │
│  DayDao / SubjectDao / StudyDao                                     │
│  `data/db/Daos.kt`                                                  │
└─────────────────────────────────────────────────────────────────────┘

Side components (reach into Graph directly):
  StudyTimerService   `timer/StudyTimerService.kt`   foreground service
  DayWidget           `widget/DayWidget.kt`           Glance widget
  ReminderScheduler   `reminder/ReminderScheduler.kt` AlarmManager helper
  CalendarPdf         `pdf/CalendarPdf.kt`            PDF export utility
```

## Component Responsibilities

| Component | Responsibility | File |
|-----------|----------------|------|
| `ZaryadApp` | Init Graph, seed subjects, subscribe widget refresh, schedule reminders | `ZaryadApp.kt` |
| `Graph` | Manual DI — singleton holder for `ZaryadRepository` and `SettingsRepository` | `Graph.kt` |
| `ZaryadDatabase` | Room database, double-checked singleton, three DAOs | `data/db/ZaryadDatabase.kt` |
| `DayDao` | CRUD + reactive queries for `day` table | `data/db/Daos.kt` |
| `SubjectDao` | CRUD + reactive queries for `subject` table | `data/db/Daos.kt` |
| `StudyDao` | Insert sessions + aggregation queries (totals, ranges) | `data/db/Daos.kt` |
| `ZaryadRepository` | Single data facade; wraps DAOs, fires `onChanged` hook on mutations | `data/repo/ZaryadRepository.kt` |
| `SettingsRepository` | DataStore-backed settings + timer start/subject persistence | `data/prefs/SettingsRepository.kt` |
| `ZaryadViewModel` | Single AndroidViewModel; exposes StateFlows; dispatches mutations via repo | `ui/ZaryadViewModel.kt` |
| `ZaryadRoot` / `ZaryadNav` | Bottom-nav shell; owns tab index and settings overlay state | `ui/ZaryadNav.kt` |
| `TodayScreen` | Habit toggles, rings, streak display | `ui/screens/TodayScreen.kt` |
| `StudyScreen` | Timer control, subject list, donut chart of today's study | `ui/screens/StudyScreen.kt` |
| `CalendarScreen` | Month calendar view, day detail, PDF export trigger | `ui/screens/CalendarScreen.kt` |
| `StatsScreen` | Weekly bar chart, all-time totals | `ui/screens/StatsScreen.kt` |
| `SettingsScreen` | Reminder toggles, time pickers, goal sliders | `ui/screens/SettingsScreen.kt` |
| `StudyTimerService` | Foreground service; persists `startMillis` to DataStore immediately; writes session to Room on stop | `timer/StudyTimerService.kt` |
| `DayWidget` | Glance widget; reads data one-shot from repo; updated via `onChanged` hook | `widget/DayWidget.kt` |
| `DayWidgetReceiver` | `GlanceAppWidgetReceiver` companion for widget system registration | `widget/DayWidget.kt` |
| `ReminderScheduler` | Schedules/cancels two daily `AlarmManager` wakeups (morning + evening) | `reminder/ReminderScheduler.kt` |
| `ReminderFireReceiver` | Non-exported; receives AlarmManager fire, shows notification, reschedules | `reminder/ReminderFireReceiver.kt` |
| `ReminderReceiver` | Exported; receives `BOOT_COMPLETED`, re-applies alarm schedule | `reminder/ReminderReceiver.kt` |
| `CalendarPdf` | Builds A4 PDF month calendar using `android.graphics.pdf.PdfDocument`; saves to Downloads | `pdf/CalendarPdf.kt` |

## Pattern Overview

**Overall:** Single-module, single-Activity Jetpack Compose app with manual DI, unidirectional data flow (UDF).

**Key Characteristics:**
- All state flows downward from `ZaryadViewModel` as `StateFlow`; mutations flow upward as method calls on the VM.
- No navigation framework at the route level — tab switching is plain `rememberSaveable { mutableIntStateOf(0) }` in `ZaryadRoot`; Settings is an overlay flag (`showSettings`).
- No Hilt/Dagger — dependency injection is a hand-written `object Graph` initialized once in `ZaryadApp.onCreate()` with double-checked locking.
- All database and I/O work runs on `Dispatchers.IO`; UI observes via `collectAsStateWithLifecycle`.
- Timer state (startMillis, subjectId) is stored in DataStore so it survives process kill. Elapsed time = `System.currentTimeMillis() - startMillis`; the service only provides the persistent notification with chronometer.

## Layers

**Data Layer:**
- Purpose: Persistence, external I/O, raw entity types.
- Location: `app/src/main/java/com/lexeler/zaryad/data/`
- Contains: Room database + DAOs + entities (`data/db/`), DataStore settings + timer state (`data/prefs/`), repository facade (`data/repo/`).
- Depends on: Android framework (Room, DataStore, Context).
- Used by: `ZaryadViewModel`, `StudyTimerService`, `DayWidget`, `ReminderScheduler`.

**Domain Layer:**
- Purpose: Business logic decoupled from Android.
- Location: `app/src/main/java/com/lexeler/zaryad/domain/`
- Contains: Kotlin extension properties on `DayEntity` (`Models.kt`), pure streak calculation functions (`Stats.kt`), seeding constants (`DEFAULT_SUBJECTS`, `SUBJECT_PALETTE`).
- Depends on: Nothing except data entities (no Android imports in `Stats.kt`).
- Used by: `ZaryadViewModel`, `DayWidget`, Compose screens (via domain extension properties).

**UI Layer:**
- Purpose: Render state, handle user input, orchestrate navigation.
- Location: `app/src/main/java/com/lexeler/zaryad/ui/`
- Contains: `ZaryadViewModel`, `ZaryadNav` (shell + bottom bar), screen composables (`ui/screens/`), reusable components (`ui/components/`), theme (`ui/theme/`).
- Depends on: Domain layer (extension functions, streak helpers), `ZaryadViewModel` (StateFlows).
- Used by: `MainActivity`.

## Data Flow

### Habit Toggle (e.g., morning exercise)

1. User taps button in `TodayScreen` — calls `vm.toggleExerciseMorning()` (`ui/ZaryadViewModel.kt:129`)
2. VM calls `repo.updateDay(today) { it.copy(exMorning = !it.exMorning) }` (`data/repo/ZaryadRepository.kt:43`)
3. Repo reads current `DayEntity` from `DayDao`, upserts mutated copy, calls `notifyChanged()`
4. `notifyChanged()` fires `onChanged` lambda set in `ZaryadApp` → `DayWidget().updateAll(context)` refreshes widget
5. `DayDao.observe(epochDay)` Room Flow emits new value → `todayDay` StateFlow updates → Compose recompose

### Study Timer Start

1. User taps subject chip in `StudyScreen` → `vm.startTimer(subject)` (`ui/ZaryadViewModel.kt:145`)
2. VM calls `StudyTimerService.start(context, subjectId, subjectName, System.currentTimeMillis())` (`timer/StudyTimerService.kt:45`)
3. Service calls `startForeground` immediately (no I/O) with notification using `setUsesChronometer(true)`
4. Asynchronously, service writes `startMillis` + `subjectId` to DataStore via `Graph.settings.setTimer()`
5. `SettingsRepository.timerStart` Flow emits → `ZaryadViewModel.timer` StateFlow updates → `StudyScreen` shows running state

### Study Timer Stop

1. User taps "Стоп" notification action or button in `StudyScreen` → `vm.stopTimer()` → `StudyTimerService.stop(context)`
2. Service reads `startMillis` + `subjectId` from DataStore
3. Calls `repo.addSession(subjectId, start, elapsed)` → inserts `StudySessionEntity` into Room
4. `repo.notifyChanged()` triggers widget update
5. `Graph.settings.clearTimer()` sets `TIMER_START = 0L`
6. `timerStart` Flow emits 0 → `timer` StateFlow goes to `running = false`
7. `StudyDao` Flow queries update → `todayStudySeconds` / `todaySubjectTotals` StateFlows recompose screen

### Reminder Alarm Cycle

1. `ZaryadApp.onCreate` → `ReminderScheduler.applyFromSettings(context)` schedules two `AlarmManager.setAndAllowWhileIdle` wakeups
2. At trigger time: `ReminderFireReceiver.onReceive` fires (non-exported), shows notification, calls `ReminderScheduler.rescheduleSlot` for next day
3. On device reboot: `ReminderReceiver.onReceive` fires (`BOOT_COMPLETED`, exported), re-applies full schedule

**State Management:**
- UI state: `StateFlow`s in `ZaryadViewModel` (subscribed with `SharingStarted.WhileSubscribed(5000)`)
- Persistent app state: Room database (`zaryad.db`) + DataStore (`settings`)
- Transient UI state (tab index, dialogs): `rememberSaveable` in Compose

## Key Abstractions

**`Graph` (Manual DI container):**
- Purpose: Provides process-scoped singletons without a DI framework.
- File: `Graph.kt`
- Pattern: `object` with `lateinit var` fields, double-checked locking in `init(context)`. Any component (service, widget, receiver) calls `Graph.init(context)` before using `Graph.repository` or `Graph.settings`.

**`ZaryadRepository` (Data facade):**
- Purpose: Single access point for all persistence; hides DAO details; owns `onChanged` callback hook.
- File: `data/repo/ZaryadRepository.kt`
- Pattern: Thin wrapper — delegates directly to DAOs; adds seeding and `notifyChanged()` side-effect on write operations.

**`ZaryadViewModel` (UI state owner):**
- Purpose: Bridges data layer to Compose UI; owns all `StateFlow`s consumed by screens.
- File: `ui/ZaryadViewModel.kt`
- Pattern: Single `AndroidViewModel` for the entire app (not per-screen). All screens receive it as a parameter from `ZaryadRoot`.

**`onChanged` hook (Widget update trigger):**
- Purpose: Notify `DayWidget` to refresh whenever data changes, without coupling the repo to Android widget APIs.
- Set in: `ZaryadApp.kt:20` — `Graph.repository.onChanged = { scope.launch { DayWidget().updateAll(applicationContext) } }`
- Fires on: `repo.updateDay()` and `repo.addSession()`.

## Entry Points

**`ZaryadApp.onCreate`:**
- Location: `ZaryadApp.kt`
- Triggers: App process start.
- Responsibilities: Initialize `Graph`, seed default subjects if first run, schedule reminders, wire `onChanged` → widget refresh.

**`MainActivity.onCreate`:**
- Location: `MainActivity.kt`
- Triggers: Launcher intent; also reopened from timer notification tap.
- Responsibilities: Enable edge-to-edge, create `ZaryadViewModel`, host `ZaryadRoot` inside `ZaryadTheme`.

**`StudyTimerService.onStartCommand`:**
- Location: `timer/StudyTimerService.kt`
- Triggers: `StudyTimerService.start()` / `StudyTimerService.stop()` companion helpers.
- Responsibilities: Raise/dismiss foreground notification; persist/clear timer state; write session to Room on stop.

**`DayWidget.provideGlance`:**
- Location: `widget/DayWidget.kt`
- Triggers: `DayWidget().updateAll(context)` called from `onChanged`, or system-scheduled widget refresh.
- Responsibilities: One-shot read of today's data from repo, render Glance composable.

**`ReminderReceiver.onReceive`:**
- Location: `reminder/ReminderReceiver.kt`
- Triggers: `BOOT_COMPLETED` broadcast.
- Responsibilities: Re-apply alarm schedule from DataStore settings.

**`ReminderFireReceiver.onReceive`:**
- Location: `reminder/ReminderFireReceiver.kt`
- Triggers: AlarmManager wakeup (non-exported, `ACTION_FIRE`).
- Responsibilities: Show reminder notification; reschedule next day's alarm.

## Architectural Constraints

- **Single ViewModel:** One `ZaryadViewModel` instance serves all four tab screens plus the settings overlay. Add state to this VM — do not create per-screen ViewModels.
- **Graph init idempotency:** `Graph.init(context)` is safe to call multiple times (double-checked lock + `initialized` flag). Services and receivers must call it before accessing `Graph.repository` or `Graph.settings` since they may start in a fresh process.
- **FGS start deadline:** `StudyTimerService` calls `startForeground` before any I/O (DataStore write is in a separate coroutine launched after). Do not add blocking calls before `startForegroundCompat()`.
- **DataStore as timer source of truth:** Timer elapsed is always computed as `now - startMillis` from DataStore, never accumulated in memory. This design survives process kill.
- **`onChanged` fires on main writes only:** `ZaryadRepository.notifyChanged()` is called only from `updateDay` and `addSession`. Adding new write operations must also call `notifyChanged()` if they affect widget-visible data.
- **No Navigation Compose routes:** Navigation is index-based (`tabIndex`) with a `showSettings` flag overlay. Adding a new screen requires adding a `Tab` entry and a `when` branch in `ZaryadRoot`.
- **Coroutine scope in `ZaryadApp`:** The app-level `CoroutineScope(SupervisorJob() + Dispatchers.IO)` in `ZaryadApp` is not cancelled — it lives for the process lifetime. Side effects (widget updates, reminder scheduling) run there.

## Error Handling

**Strategy:** Silent catch-and-ignore for non-critical background paths; UI mutations are fire-and-forget coroutines in `viewModelScope`.

**Patterns:**
- `StudyTimerService.stopAndSave`: `try { ... } catch (_: Exception) { }` — if DataStore/Room read fails, session is silently dropped.
- `CalendarPdf.exportMonth`: returns `Uri?` — null signals failure; callers (screen) show an error toast or do nothing.
- `ZaryadViewModel` action methods: `viewModelScope.launch { repo.xxx() }` — exceptions propagate to `SupervisorJob` and are silently discarded (no global error handler).
- `ReminderFireReceiver` / `ReminderReceiver`: `try { } finally { pending.finish() }` — ensures `goAsync` token is always released.

## Cross-Cutting Concerns

**Logging:** None — no logging framework present.
**Validation:** Inline guards (`if (name.isBlank()) return`, `if (durationSec <= 0) return` in `ZaryadRepository.addSession`).
**Permissions:** `POST_NOTIFICATIONS` requested at runtime in `ZaryadRoot` on first resume (API 33+). `RECEIVE_BOOT_COMPLETED` and foreground service permissions declared in manifest.
**Theming:** Single dark theme only — `ZaryadTheme` wraps a hard-coded `darkColorScheme`; no light theme variant. Accent color `#B5FF3A` (neon green) used throughout including widget and PDF.

---

*Architecture analysis: 2026-06-18*
