# Codebase Structure

**Analysis Date:** 2026-06-18

## Directory Layout

```
zaryad/
├── app/
│   ├── build.gradle.kts                    # App-level build config, dependencies
│   └── src/main/
│       ├── AndroidManifest.xml             # App, Activity, Service, Receiver declarations
│       ├── java/com/lexeler/zaryad/
│       │   ├── ZaryadApp.kt                # Application class — Graph init, widget hook, reminders
│       │   ├── MainActivity.kt             # Single Activity entry point
│       │   ├── Graph.kt                    # Manual DI container (singleton)
│       │   ├── data/
│       │   │   ├── db/
│       │   │   │   ├── ZaryadDatabase.kt   # Room database definition + singleton factory
│       │   │   │   ├── Daos.kt             # DayDao, SubjectDao, StudyDao interfaces
│       │   │   │   └── Entities.kt         # DayEntity, SubjectEntity, StudySessionEntity, projections
│       │   │   ├── prefs/
│       │   │   │   └── SettingsRepository.kt  # DataStore settings + timer state
│       │   │   └── repo/
│       │   │       └── ZaryadRepository.kt    # Data facade; wraps DAOs; fires onChanged
│       │   ├── domain/
│       │   │   ├── Models.kt               # DayEntity extensions, DefaultSubject, SUBJECT_PALETTE
│       │   │   └── Stats.kt                # currentStreak(), bestStreak() — pure functions
│       │   ├── timer/
│       │   │   └── StudyTimerService.kt    # Foreground service; notification chronometer; session write
│       │   ├── widget/
│       │   │   └── DayWidget.kt            # GlanceAppWidget + Receiver + ToggleExerciseAction
│       │   ├── reminder/
│       │   │   ├── ReminderScheduler.kt    # AlarmManager scheduling logic
│       │   │   ├── ReminderFireReceiver.kt # Non-exported: show notification + reschedule
│       │   │   └── ReminderReceiver.kt     # Exported: BOOT_COMPLETED → re-apply schedule
│       │   ├── pdf/
│       │   │   └── CalendarPdf.kt          # Month calendar PDF export via PdfDocument API
│       │   ├── ui/
│       │   │   ├── ZaryadViewModel.kt      # Single AndroidViewModel; all StateFlows
│       │   │   ├── ZaryadNav.kt            # ZaryadRoot — Scaffold + bottom nav + settings overlay
│       │   │   ├── screens/
│       │   │   │   ├── TodayScreen.kt      # Habit toggles, rings, streak
│       │   │   │   ├── StudyScreen.kt      # Timer, subject chips, donut chart
│       │   │   │   ├── CalendarScreen.kt   # Month grid, day detail, PDF export
│       │   │   │   ├── StatsScreen.kt      # Weekly bar chart, all-time totals
│       │   │   │   └── SettingsScreen.kt   # Reminder settings, goal settings
│       │   │   ├── components/
│       │   │   │   ├── Charts.kt           # ActivityRings, StudyDonut, DonutSlice, bar chart primitives
│       │   │   │   └── Common.kt           # ZaryadCard, SectionTitle, HabitButton
│       │   │   └── theme/
│       │   │       ├── Theme.kt            # ZaryadTheme, color constants, darkColorScheme
│       │   │       └── Type.kt             # ZaryadTypography
│       │   └── util/
│       │       └── DateUtil.kt             # todayEpochDay, epochDayOf, formatDuration, formatStopwatch, monthTitle
│       └── res/
│           ├── drawable/                   # Vector icon XMLs (ic_today, ic_study, ic_calendar, ic_stats, ic_stop, ic_stat_zaryad)
│           ├── mipmap-anydpi-v26/          # Adaptive launcher icons
│           ├── values/
│           │   ├── strings.xml             # App name, notification channel names
│           │   ├── colors.xml              # Legacy XML colors (splash/theme compat)
│           │   └── themes.xml              # XML theme (splash screen only; Compose uses ZaryadTheme)
│           ├── values-night/               # Dark variant for XML theme
│           └── xml/
│               ├── day_widget_info.xml     # Widget metadata (size, update period)
│               ├── backup_rules.xml        # Android backup config
│               ├── data_extraction_rules.xml
│               └── file_paths.xml          # FileProvider paths (PDF share on API <29)
├── gradle/
│   └── wrapper/                            # Gradle wrapper
├── build.gradle.kts                        # Root build config, plugin version catalog
├── gradle/libs.versions.toml              # Version catalog for all dependencies
└── settings.gradle.kts                     # Module inclusion
```

## Directory Purposes

**`data/db/`:**
- Purpose: All Room persistence — database, DAOs, entity/projection data classes.
- Key files: `ZaryadDatabase.kt` (singleton), `Daos.kt` (all three DAO interfaces in one file), `Entities.kt` (all entities + projection classes).

**`data/prefs/`:**
- Purpose: DataStore-backed settings and active timer state.
- Key files: `SettingsRepository.kt` — contains the `Settings` data class, all preference keys, and timer start/subject fields.

**`data/repo/`:**
- Purpose: Single repository class that acts as the sole data access facade for the rest of the app.
- Key files: `ZaryadRepository.kt`.

**`domain/`:**
- Purpose: Pure business logic, seeding data, and extension properties. No Android dependencies in `Stats.kt`.
- Key files: `Models.kt` (extensions on `DayEntity`, constants), `Stats.kt` (streak math).

**`timer/`:**
- Purpose: Foreground service for study timer.
- Key files: `StudyTimerService.kt` — contains companion `start`/`stop` helpers used from VM.

**`widget/`:**
- Purpose: Home screen Glance widget.
- Key files: `DayWidget.kt` — contains `DayWidget`, `DayWidgetReceiver`, `ToggleExerciseAction`, and `WidgetContent` composable all in one file.

**`reminder/`:**
- Purpose: AlarmManager-based daily reminders.
- Key files: `ReminderScheduler.kt` (scheduling logic), `ReminderFireReceiver.kt` (alarm handler), `ReminderReceiver.kt` (boot handler).

**`pdf/`:**
- Purpose: PDF calendar export.
- Key files: `CalendarPdf.kt` — stateless `object` with `exportMonth()` as the sole public API.

**`ui/`:**
- Purpose: All Compose UI — ViewModel, navigation shell, screens, reusable components, theme.
- Key files: `ZaryadViewModel.kt`, `ZaryadNav.kt`.

**`ui/screens/`:**
- Purpose: One file per tab screen plus SettingsScreen.
- Adding a new screen: create `ui/screens/NewScreen.kt` and add an entry in `ZaryadNav.kt`.

**`ui/components/`:**
- Purpose: Shared composable primitives used across multiple screens.
- `Charts.kt`: canvas-based chart components (`ActivityRings`, `StudyDonut`, bar chart).
- `Common.kt`: layout/structural components (`ZaryadCard`, `SectionTitle`, `HabitButton`).

**`ui/theme/`:**
- Purpose: Material3 dark color scheme and typography. Single dark theme only — no light variant.

**`util/`:**
- Purpose: Pure date/time utilities with no Android or domain dependencies.
- Key file: `DateUtil.kt` — `todayEpochDay()`, `epochDayOf(millis)`, `formatDuration()`, `formatStopwatch()`, `monthTitle()`.

## Key File Locations

**Entry Points:**
- `ZaryadApp.kt`: Application class, process startup.
- `MainActivity.kt`: Activity entry; hosts `ZaryadRoot`.
- `AndroidManifest.xml`: Component declarations, permissions.

**Dependency Injection:**
- `Graph.kt`: All singleton wiring; the only place to add new process-scoped dependencies.

**Data Contracts:**
- `data/db/Entities.kt`: All database entities and SQL projection classes.
- `data/prefs/SettingsRepository.kt`: `Settings` data class (all user-configurable fields).
- `domain/Models.kt`: Business-layer extension properties on `DayEntity`; `DEFAULT_SUBJECTS`; `SUBJECT_PALETTE`.

**UI State:**
- `ui/ZaryadViewModel.kt`: All `StateFlow`s exposed to Compose; all user action methods.

**Navigation:**
- `ui/ZaryadNav.kt`: `Tab` enum (add tabs here), `ZaryadRoot` composable.

**Theme:**
- `ui/theme/Theme.kt`: Color constants and `ZaryadTheme`; edit here for brand color changes.

**Utilities:**
- `util/DateUtil.kt`: Date helpers shared by domain, UI, and PDF.

## Naming Conventions

**Files:**
- Kotlin source: `PascalCase.kt` matching the primary class/object name.
- One primary class per file; exception: `Daos.kt` (all DAOs), `Entities.kt` (all entities), `DayWidget.kt` (widget + receiver + action).
- Screens: `<Name>Screen.kt` (e.g., `TodayScreen.kt`).
- Drawable resources: `ic_<name>.xml` (icons), `ic_stat_<name>.xml` (notification small icon).

**Packages:**
- Sub-packages use lowercase: `data.db`, `data.prefs`, `data.repo`, `domain`, `timer`, `widget`, `reminder`, `pdf`, `ui`, `ui.screens`, `ui.components`, `ui.theme`, `util`.

**Classes:**
- Room entities: `<Name>Entity` (e.g., `DayEntity`, `SubjectEntity`).
- Room projections: `<Name>Total` (e.g., `DayTotal`, `SubjectTotal`).
- Room DAOs: `<Name>Dao` (e.g., `DayDao`).
- Repositories: `<Name>Repository` (e.g., `ZaryadRepository`, `SettingsRepository`).
- BroadcastReceivers: `<Purpose>Receiver` (e.g., `ReminderReceiver`, `ReminderFireReceiver`).
- Glance ActionCallback: `<Action>Action` (e.g., `ToggleExerciseAction`).

**Compose functions:**
- Screens: `@Composable fun <Name>Screen(vm: ZaryadViewModel, modifier: Modifier = Modifier)`.
- Reusable components: `@Composable fun <Name>(...)` in `ui/components/`.
- Private composables inside a file: prefix with `private`.

**StateFlows in ViewModel:**
- Backing `MutableStateFlow`: `private val _<name>`.
- Public `StateFlow`: `val <name>` (e.g., `_today` / `today`). Most StateFlows are created directly via `stateIn` without a separate mutable backing field.

## Where to Add New Code

**New habit field (tracked per day):**
1. Add column to `DayEntity` in `data/db/Entities.kt` (with default value for migration safety).
2. Increment `ZaryadDatabase` version and add a `Migration` if needed.
3. Add toggle action to `ZaryadViewModel.kt`.
4. Update `domain/Models.kt` if domain logic is needed (e.g., for streak or `anyDone`).
5. Add UI in `ui/screens/TodayScreen.kt`.

**New study-related query:**
1. Add `@Query` to `StudyDao` in `data/db/Daos.kt`.
2. Expose via `ZaryadRepository.kt`.
3. Add `StateFlow` in `ZaryadViewModel.kt` using `stateIn(viewModelScope, started, ...)`.

**New screen/tab:**
1. Create `ui/screens/<Name>Screen.kt`.
2. Add entry to `Tab` enum in `ui/ZaryadNav.kt`.
3. Add `when` branch in `ZaryadRoot` body.
4. Add icon drawable in `app/src/main/res/drawable/`.

**New reusable Compose component:**
- Pure visual/layout primitive → `ui/components/Common.kt`.
- Chart/canvas component → `ui/components/Charts.kt`.

**New background task (service/receiver):**
1. Create class in appropriate sub-package (`timer/`, `reminder/`, or a new one).
2. Register in `AndroidManifest.xml`.
3. Call `Graph.init(context)` before accessing `Graph.repository` or `Graph.settings`.

**New user setting:**
1. Add field to `Settings` data class in `data/prefs/SettingsRepository.kt`.
2. Add `PreferencesKey` constant and update `map()` and `update()` in `SettingsRepository`.
3. Add UI control in `ui/screens/SettingsScreen.kt`.
4. Expose via `vm.settings` StateFlow (already collected in screens that need it).

**New process-scoped singleton:**
- Add `lateinit var` field to `Graph.kt` and initialize in `Graph.init()`.

## Special Directories

**`.planning/`:**
- Purpose: GSD planning documents.
- Generated: No (hand-authored + tool-written).
- Committed: Yes.

**`app/build/`:**
- Purpose: Gradle build outputs (APK, intermediates, generated Room code).
- Generated: Yes.
- Committed: No (in `.gitignore`).

**`gradle/`:**
- Purpose: Gradle wrapper scripts and version catalog (`libs.versions.toml`).
- Committed: Yes.

---

*Structure analysis: 2026-06-18*
