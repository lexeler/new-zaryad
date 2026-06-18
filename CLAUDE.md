<!-- GSD:project-start source:PROJECT.md -->
## Project

**Заряд**

«Заряд» — нативный Android-трекер привычек и учёбы (Kotlin, Jetpack Compose, всё офлайн, данные только на телефоне). v1 уже собрана и работает (привычки, таймер учёбы, календарь+PDF, статистика, виджет, напоминания). Этот milestone — **v2: сделать приложение живым, кастомизируемым и приятным**, в которое хочется заходить каждый день, а не «натволи сделанным» трекером.

**Core Value:** Трекер, который **хочется** открывать: быстро, плавно, с характером, и подстроенный под себя — свои привычки, нормальный фокус-таймер, виджет уровня Duolingo. Если всё остальное провалится — ежедневная отметка привычек и фокус-таймер должны быть быстрыми и приятными.

### Constraints

- **Tech stack**: Kotlin 2.2.x (закреплён — AGP 8.13.0 не пускает выше), Compose BOM 2025.10.01, Room 2.8.4, Glance 1.1.1, minSdk 26 / targetSdk 35, JDK 21 Temurin — менять только осознанно. Новые тяжёлые зависимости — без нужды не тащить.
- **Offline-only**: всё на устройстве, без сети.
- **Сборка**: только через локальный xray-прокси (DPI режет прямой Maven) — см. память про сборку.
- **Стиль кода**: без AI-следов, без Co-Authored-By в коммитах, без рекламной воды; UI и комментарии на русском.
- **Данные**: миграция данных v1 (фиксированные привычки) в обобщённую модель — **без потери истории**.
<!-- GSD:project-end -->

<!-- GSD:stack-start source:codebase/STACK.md -->
## Technology Stack

## Languages
- Kotlin 2.2.20 - All application source code (`app/src/main/java/com/lexeler/zaryad/`)
- XML - Android resource files (layouts, drawables, manifests) in `app/src/main/res/`
## Runtime
- Android SDK — minSdk 26 (Android 8.0 Oreo), targetSdk 35 (Android 15)
- JVM target: JVM 17 (set in both `compileOptions` and `kotlin.compilerOptions`)
- Gradle 8.14.3 (via Gradle Wrapper at `gradle/wrapper/gradle-wrapper.properties`)
- Lockfile: Not present (no `gradle.lockfile`)
## Frameworks
- Jetpack Compose BOM 2025.10.01 — entire UI layer; all screens are Composable functions
- Glance 1.1.1 (`androidx.glance:glance-appwidget`) — home screen app widget (`app/src/main/java/com/lexeler/zaryad/widget/DayWidget.kt`)
- Navigation Compose 2.9.5 (`androidx.navigation:navigation-compose`) — tab-based navigation in `app/src/main/java/com/lexeler/zaryad/ui/ZaryadNav.kt`
- Lifecycle 2.9.4 — ViewModel, StateFlow collection, `LifecycleResumeEffect`
- Android Gradle Plugin (AGP) 8.13.0 (`com.android.application`)
- KSP 2.2.20-2.0.4 (`com.google.devtools.ksp`) — annotation processing for Room DAO generation
- Kotlin Compose plugin 2.2.20 (`org.jetbrains.kotlin.plugin.compose`) — Compose compiler integration
## Key Dependencies
- Room 2.8.4 (`androidx.room`) — local SQLite persistence; database definition at `app/src/main/java/com/lexeler/zaryad/data/db/ZaryadDatabase.kt`
- DataStore Preferences 1.1.7 (`androidx.datastore:datastore-preferences`) — settings and active-timer state persistence (`app/src/main/java/com/lexeler/zaryad/data/prefs/SettingsRepository.kt`)
- Coroutines 1.10.2 (`org.jetbrains.kotlinx:kotlinx-coroutines-android`) — async IO throughout repositories and services
- `androidx.core:core-ktx` 1.16.0 — Kotlin extensions for Android APIs
- `androidx.activity:activity-compose` 1.10.1 — `ComponentActivity` + Compose integration, permission launchers
## Configuration
- No `.env` file or runtime secrets — app is fully offline with no external API keys
- Local Android SDK path: `sdk.dir=/home/lexeler/transcriber-app/.android-sdk` (declared in `local.properties`; the SDK is shared with the `transcriber-app` project)
- Version catalog: `gradle/libs.versions.toml` (all dependency and plugin versions in one place)
- Root build script: `build.gradle.kts`
- App module build script: `app/build.gradle.kts`
- Project settings: `settings.gradle.kts`
- JVM heap: `-Xmx2048m` (set in `gradle.properties`)
- Gradle build cache: enabled (`org.gradle.caching=true` in `gradle.properties`)
- Code style: official Kotlin style (`kotlin.code.style=official`)
- Repositories: Google Maven, Maven Central, Gradle Plugin Portal (configured in `settings.gradle.kts`; project repos disallowed via `FAIL_ON_PROJECT_REPOS`)
- ProGuard config: `app/proguard-rules.pro` (custom rules)
- Minification: disabled in release (`isMinifyEnabled = false`)
- versionCode: 1, versionName: "1.0"
- applicationId: `com.lexeler.zaryad`
## Platform Requirements
- JDK 21 Temurin (project targets JVM 17 bytecode, but Gradle toolchain is driven by host JDK; JDK 21 used locally)
- Android SDK at `/home/lexeler/transcriber-app/.android-sdk` (shared path via `local.properties`)
- Gradle 8.14.3
- Android 8.0+ (minSdk 26)
- Runs fully offline — no server, no network permissions declared
<!-- GSD:stack-end -->

<!-- GSD:conventions-start source:CONVENTIONS.md -->
## Conventions

## Language and Identifier Style
- All comments, KDoc/block comments, and UI-visible string literals are in Russian.
- Identifiers (class names, function names, variable names, constants) are in English.
- Locale constant `val RU: Locale = Locale("ru")` defined in `util/DateUtil.kt` and used everywhere dates/months are formatted for display.
## Naming Patterns
- Kotlin files match their primary class/object: `ZaryadDatabase.kt`, `ZaryadViewModel.kt`, `CalendarPdf.kt`.
- Screen composables: `*Screen.kt` (e.g., `TodayScreen.kt`, `StatsScreen.kt`).
- Entities and DAOs: `Entities.kt`, `Daos.kt` (plural, in the same `data/db/` package).
- Repository: `ZaryadRepository.kt`, `SettingsRepository.kt`.
- camelCase throughout: `todayEpochDay()`, `observeSubjects()`, `toggleExerciseMorning()`.
- Boolean toggles prefixed `toggle*`: `toggleExerciseMorning`, `toggleTeethEvening`, `toggleSport`.
- Flow-returning functions prefixed `observe*`: `observeDay(epochDay)`, `observeAllDays()`, `observeStudyTotalForDay(epochDay)`.
- Suspend one-shot reads suffixed `*Once`: `getDayOnce(epochDay)`, `completeDaysOnce()`, `totalForDayOnce(epochDay)`.
- Composable helpers that are private to a file are declared `private fun`.
- Entities: `*Entity` suffix — `DayEntity`, `SubjectEntity`, `StudySessionEntity`.
- DAOs: `*Dao` suffix — `DayDao`, `SubjectDao`, `StudyDao`.
- Projections (Room `data class` without `@Entity`): `SubjectTotal`, `DayTotal` — no suffix.
- ViewModel data classes: `StreakInfo`, `TimerUi` — plain, no suffix.
- Companion-object singletons: `Graph`, `CalendarPdf`, `ReminderScheduler` — plain `object`.
- SCREAMING_SNAKE_CASE in `companion object` or top-level: `ACTION_START`, `EXTRA_START_MILLIS`, `CHANNEL_ID`, `PAGE_W`.
- Top-level `val` color constants: `Accent`, `BgColor`, `RingExercise` — PascalCase (matches Compose `Color` idiom).
## Color Storage
- `SubjectEntity.color: Int` (`data/db/Entities.kt`)
- `DEFAULT_SUBJECTS` and `SUBJECT_PALETTE` lists in `domain/Models.kt` use `0xFFxxxxxx.toInt()` literals.
- At the call site, wrap with `Color(s.color)` to obtain a Compose Color before passing to UI.
## Architecture and DI
- One `ComponentActivity` (`MainActivity.kt`) with `setContent { ZaryadTheme { ZaryadRoot(vm) } }`.
- Navigation is manual tab-switching via `rememberSaveable { mutableIntStateOf(0) }` inside `ZaryadRoot` (`ui/ZaryadNav.kt`). No Compose Navigation library graph is used; `androidx.navigation.compose` is in `build.gradle.kts` but navigation is handled by a `when(tab)` block.
- Settings is a full-screen overlay, not a destination: `showSettings: Boolean` state, `BackHandler` handles back press.
- `Graph.kt` is a process-scoped `object` with double-checked locking in `fun init(context: Context)`.
- Initialized in `ZaryadApp.onCreate()`, then referenced directly in `ZaryadViewModel`, `StudyTimerService`, `DayWidget`, and broadcast receivers.
- Always access through `Graph.repository` and `Graph.settings`; never instantiate `ZaryadRepository` or `SettingsRepository` elsewhere.
- Pattern:
## Compose Patterns
## Material3 Dark Theme
- `MaterialTheme.colorScheme.background` — the app-wide bg (`0xFF0B0E13`)
- `MaterialTheme.colorScheme.surface` — card bg (`0xFF151A21`)
- `MaterialTheme.colorScheme.surfaceVariant` — raised surface (`0xFF1E2530`)
- `MaterialTheme.colorScheme.primary` — accent (`0xFFB5FF3A`)
- `MaterialTheme.colorScheme.onSurfaceVariant` — secondary text
## No Material Icons Dependency
- `ic_today.xml`, `ic_study.xml`, `ic_calendar.xml`, `ic_stats.xml` — bottom nav tabs
- `ic_settings.xml`, `ic_stop.xml`, `ic_stat_zaryad.xml` — UI and notification icons
## Custom Canvas Charts (`ui/components/Charts.kt`)
- Concentric progress arcs (Apple Watch style). `rings[0]` is outermost.
- `RingSpec(progress: Float, color: Color)` as input data class.
- Each ring is individually animated via `animateFloatAsState(tween(900))`.
- Inset computed as `stroke/2 + index * (stroke + gap)`.
- Pie/donut distribution chart. Center slot is a `@Composable () -> Unit` lambda.
- `DonutSlice(label, value, color)` as input.
- Entry animation: single `animateFloatAsState` gating all sweepAngles via `360f * frac * anim`.
- Empty state: single grey arc drawn when `total <= 0f`.
- Rounded-rectangle bar chart, bar width = `slot * 0.5f`, slot = `width / n`.
- `BarSpec(label, value, highlight)` as input.
- Fill uses `Brush.verticalGradient` fading from `barColor` to `barColor.copy(alpha=0.45f)`.
- Animation: `LaunchedEffect(bars) { play = true }` then `animateFloatAsState(tween(700))` scaling height.
## Repository and Data Layer Patterns
## Error Handling
## Function and Module Design
## Import Organization
<!-- GSD:conventions-end -->

<!-- GSD:architecture-start source:ARCHITECTURE.md -->
## Architecture

## System Overview
```text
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
- All state flows downward from `ZaryadViewModel` as `StateFlow`; mutations flow upward as method calls on the VM.
- No navigation framework at the route level — tab switching is plain `rememberSaveable { mutableIntStateOf(0) }` in `ZaryadRoot`; Settings is an overlay flag (`showSettings`).
- No Hilt/Dagger — dependency injection is a hand-written `object Graph` initialized once in `ZaryadApp.onCreate()` with double-checked locking.
- All database and I/O work runs on `Dispatchers.IO`; UI observes via `collectAsStateWithLifecycle`.
- Timer state (startMillis, subjectId) is stored in DataStore so it survives process kill. Elapsed time = `System.currentTimeMillis() - startMillis`; the service only provides the persistent notification with chronometer.
## Layers
- Purpose: Persistence, external I/O, raw entity types.
- Location: `app/src/main/java/com/lexeler/zaryad/data/`
- Contains: Room database + DAOs + entities (`data/db/`), DataStore settings + timer state (`data/prefs/`), repository facade (`data/repo/`).
- Depends on: Android framework (Room, DataStore, Context).
- Used by: `ZaryadViewModel`, `StudyTimerService`, `DayWidget`, `ReminderScheduler`.
- Purpose: Business logic decoupled from Android.
- Location: `app/src/main/java/com/lexeler/zaryad/domain/`
- Contains: Kotlin extension properties on `DayEntity` (`Models.kt`), pure streak calculation functions (`Stats.kt`), seeding constants (`DEFAULT_SUBJECTS`, `SUBJECT_PALETTE`).
- Depends on: Nothing except data entities (no Android imports in `Stats.kt`).
- Used by: `ZaryadViewModel`, `DayWidget`, Compose screens (via domain extension properties).
- Purpose: Render state, handle user input, orchestrate navigation.
- Location: `app/src/main/java/com/lexeler/zaryad/ui/`
- Contains: `ZaryadViewModel`, `ZaryadNav` (shell + bottom bar), screen composables (`ui/screens/`), reusable components (`ui/components/`), theme (`ui/theme/`).
- Depends on: Domain layer (extension functions, streak helpers), `ZaryadViewModel` (StateFlows).
- Used by: `MainActivity`.
## Data Flow
### Habit Toggle (e.g., morning exercise)
### Study Timer Start
### Study Timer Stop
### Reminder Alarm Cycle
- UI state: `StateFlow`s in `ZaryadViewModel` (subscribed with `SharingStarted.WhileSubscribed(5000)`)
- Persistent app state: Room database (`zaryad.db`) + DataStore (`settings`)
- Transient UI state (tab index, dialogs): `rememberSaveable` in Compose
## Key Abstractions
- Purpose: Provides process-scoped singletons without a DI framework.
- File: `Graph.kt`
- Pattern: `object` with `lateinit var` fields, double-checked locking in `init(context)`. Any component (service, widget, receiver) calls `Graph.init(context)` before using `Graph.repository` or `Graph.settings`.
- Purpose: Single access point for all persistence; hides DAO details; owns `onChanged` callback hook.
- File: `data/repo/ZaryadRepository.kt`
- Pattern: Thin wrapper — delegates directly to DAOs; adds seeding and `notifyChanged()` side-effect on write operations.
- Purpose: Bridges data layer to Compose UI; owns all `StateFlow`s consumed by screens.
- File: `ui/ZaryadViewModel.kt`
- Pattern: Single `AndroidViewModel` for the entire app (not per-screen). All screens receive it as a parameter from `ZaryadRoot`.
- Purpose: Notify `DayWidget` to refresh whenever data changes, without coupling the repo to Android widget APIs.
- Set in: `ZaryadApp.kt:20` — `Graph.repository.onChanged = { scope.launch { DayWidget().updateAll(applicationContext) } }`
- Fires on: `repo.updateDay()` and `repo.addSession()`.
## Entry Points
- Location: `ZaryadApp.kt`
- Triggers: App process start.
- Responsibilities: Initialize `Graph`, seed default subjects if first run, schedule reminders, wire `onChanged` → widget refresh.
- Location: `MainActivity.kt`
- Triggers: Launcher intent; also reopened from timer notification tap.
- Responsibilities: Enable edge-to-edge, create `ZaryadViewModel`, host `ZaryadRoot` inside `ZaryadTheme`.
- Location: `timer/StudyTimerService.kt`
- Triggers: `StudyTimerService.start()` / `StudyTimerService.stop()` companion helpers.
- Responsibilities: Raise/dismiss foreground notification; persist/clear timer state; write session to Room on stop.
- Location: `widget/DayWidget.kt`
- Triggers: `DayWidget().updateAll(context)` called from `onChanged`, or system-scheduled widget refresh.
- Responsibilities: One-shot read of today's data from repo, render Glance composable.
- Location: `reminder/ReminderReceiver.kt`
- Triggers: `BOOT_COMPLETED` broadcast.
- Responsibilities: Re-apply alarm schedule from DataStore settings.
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
- `StudyTimerService.stopAndSave`: `try { ... } catch (_: Exception) { }` — if DataStore/Room read fails, session is silently dropped.
- `CalendarPdf.exportMonth`: returns `Uri?` — null signals failure; callers (screen) show an error toast or do nothing.
- `ZaryadViewModel` action methods: `viewModelScope.launch { repo.xxx() }` — exceptions propagate to `SupervisorJob` and are silently discarded (no global error handler).
- `ReminderFireReceiver` / `ReminderReceiver`: `try { } finally { pending.finish() }` — ensures `goAsync` token is always released.
## Cross-Cutting Concerns
<!-- GSD:architecture-end -->

<!-- GSD:skills-start source:skills/ -->
## Project Skills

No project skills found. Add skills to any of: `.claude/skills/`, `.agents/skills/`, `.cursor/skills/`, `.github/skills/`, or `.codex/skills/` with a `SKILL.md` index file.
<!-- GSD:skills-end -->

<!-- GSD:workflow-start source:GSD defaults -->
## GSD Workflow Enforcement

Before using Edit, Write, or other file-changing tools, start work through a GSD command so planning artifacts and execution context stay in sync.

Use these entry points:
- `/gsd-quick` for small fixes, doc updates, and ad-hoc tasks
- `/gsd-debug` for investigation and bug fixing
- `/gsd-execute-phase` for planned phase work

**АВТОРИЗАЦИЯ (v2 milestone):** Пользователь явно разрешил АВТОНОМНОЕ прямое выполнение (см. `.planning/STATE.md` → Mode: YOLO / auto_advance). Прямые Edit/Write/commit разрешены; агенты фаз НЕ должны отказываться или перенаправлять на `gsd-execute-phase`. Обязательное условие: после каждой фазы обновлять `.planning/STATE.md` (статус, лог, Next Action), чтобы прогресс персистился и переживал сброс контекста.
<!-- GSD:workflow-end -->



<!-- GSD:profile-start -->
## Developer Profile

> Profile not yet configured. Run `/gsd-profile-user` to generate your developer profile.
> This section is managed by `generate-claude-profile` -- do not edit manually.
<!-- GSD:profile-end -->
