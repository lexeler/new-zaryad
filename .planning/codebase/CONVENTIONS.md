# Coding Conventions

**Analysis Date:** 2026-06-18

## Language and Identifier Style

**Language in code:**
- All comments, KDoc/block comments, and UI-visible string literals are in Russian.
- Identifiers (class names, function names, variable names, constants) are in English.
- Locale constant `val RU: Locale = Locale("ru")` defined in `util/DateUtil.kt` and used everywhere dates/months are formatted for display.

**No AI-style traces:** No emoji in production code (one flame glyph in `TodayScreen.kt` and `StatsScreen.kt` is in user-facing badge strings, not code commentary). No "Заказчик"-style phrasing, no marketing copy in code. Commit messages and code comments are terse and technical in Russian prose.

## Naming Patterns

**Files:**
- Kotlin files match their primary class/object: `ZaryadDatabase.kt`, `ZaryadViewModel.kt`, `CalendarPdf.kt`.
- Screen composables: `*Screen.kt` (e.g., `TodayScreen.kt`, `StatsScreen.kt`).
- Entities and DAOs: `Entities.kt`, `Daos.kt` (plural, in the same `data/db/` package).
- Repository: `ZaryadRepository.kt`, `SettingsRepository.kt`.

**Functions and properties:**
- camelCase throughout: `todayEpochDay()`, `observeSubjects()`, `toggleExerciseMorning()`.
- Boolean toggles prefixed `toggle*`: `toggleExerciseMorning`, `toggleTeethEvening`, `toggleSport`.
- Flow-returning functions prefixed `observe*`: `observeDay(epochDay)`, `observeAllDays()`, `observeStudyTotalForDay(epochDay)`.
- Suspend one-shot reads suffixed `*Once`: `getDayOnce(epochDay)`, `completeDaysOnce()`, `totalForDayOnce(epochDay)`.
- Composable helpers that are private to a file are declared `private fun`.

**Classes / objects:**
- Entities: `*Entity` suffix — `DayEntity`, `SubjectEntity`, `StudySessionEntity`.
- DAOs: `*Dao` suffix — `DayDao`, `SubjectDao`, `StudyDao`.
- Projections (Room `data class` without `@Entity`): `SubjectTotal`, `DayTotal` — no suffix.
- ViewModel data classes: `StreakInfo`, `TimerUi` — plain, no suffix.
- Companion-object singletons: `Graph`, `CalendarPdf`, `ReminderScheduler` — plain `object`.

**Constants:**
- SCREAMING_SNAKE_CASE in `companion object` or top-level: `ACTION_START`, `EXTRA_START_MILLIS`, `CHANNEL_ID`, `PAGE_W`.
- Top-level `val` color constants: `Accent`, `BgColor`, `RingExercise` — PascalCase (matches Compose `Color` idiom).

## Color Storage

Colors are stored as ARGB `Int` (packed 32-bit), not as `androidx.compose.ui.graphics.Color`, in domain/data layers:
- `SubjectEntity.color: Int` (`data/db/Entities.kt`)
- `DEFAULT_SUBJECTS` and `SUBJECT_PALETTE` lists in `domain/Models.kt` use `0xFFxxxxxx.toInt()` literals.
- At the call site, wrap with `Color(s.color)` to obtain a Compose Color before passing to UI.

Theme-level named colors (`Accent`, `RingExercise`, etc.) are declared as `val Accent = Color(0xFFB5FF3A)` in `ui/theme/Theme.kt` and used directly in Compose composables.

## Architecture and DI

**Single-Activity Compose:**
- One `ComponentActivity` (`MainActivity.kt`) with `setContent { ZaryadTheme { ZaryadRoot(vm) } }`.
- Navigation is manual tab-switching via `rememberSaveable { mutableIntStateOf(0) }` inside `ZaryadRoot` (`ui/ZaryadNav.kt`). No Compose Navigation library graph is used; `androidx.navigation.compose` is in `build.gradle.kts` but navigation is handled by a `when(tab)` block.
- Settings is a full-screen overlay, not a destination: `showSettings: Boolean` state, `BackHandler` handles back press.

**Manual DI via `Graph` object:**
- `Graph.kt` is a process-scoped `object` with double-checked locking in `fun init(context: Context)`.
- Initialized in `ZaryadApp.onCreate()`, then referenced directly in `ZaryadViewModel`, `StudyTimerService`, `DayWidget`, and broadcast receivers.
- Always access through `Graph.repository` and `Graph.settings`; never instantiate `ZaryadRepository` or `SettingsRepository` elsewhere.
- Pattern:
  ```kotlin
  object Graph {
      lateinit var repository: ZaryadRepository
          private set
      @Volatile private var initialized = false
      fun init(context: Context) {
          if (initialized) return
          synchronized(this) { if (initialized) return; ...; initialized = true }
      }
  }
  ```

## Compose Patterns

**State collection:**
Always use `collectAsStateWithLifecycle()` (from `androidx.lifecycle.compose`) — never `collectAsState()`:
```kotlin
val day by vm.todayDay.collectAsStateWithLifecycle()
val streak by vm.streak.collectAsStateWithLifecycle()
```

**StateFlow exposure from ViewModel:**
All public state is `StateFlow<T>`. Flows are constructed with `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)`. The constant `5_000` ms is stored as:
```kotlin
private val started = SharingStarted.WhileSubscribed(5_000)
```
Used uniformly across `ZaryadViewModel.kt` for all `stateIn` calls except `nowMillis`, which uses `WhileSubscribed(1000)` to drop the ticker sooner.

**Derived flows:**
Complex state derived with `combine(...)` or `flatMapLatest { ... }` directly in the ViewModel, never in composables:
```kotlin
val streak: StateFlow<StreakInfo> =
    combine(repo.observeAllDays(), _today) { days, today ->
        val complete = days.filter { it.isStreakComplete }.map { it.epochDay }.toSet()
        StreakInfo(currentStreak(complete, today), bestStreak(complete))
    }.stateIn(viewModelScope, started, StreakInfo(0, 0))
```

**Composable screen signature:**
All screen composables accept `vm: ZaryadViewModel` and `modifier: Modifier = Modifier` as parameters; internal composables accept only data + callbacks, not the ViewModel. Private helper composables are `@Composable private fun`.

**rememberSaveable for transient UI state:**
Dialog visibility, selected tab, selected day, current calendar month — all held with `rememberSaveable` where the value must survive rotation:
```kotlin
var selectedDay by rememberSaveable { mutableStateOf<Long?>(null) }
var month by rememberSaveable(stateSaver = monthSaver) { mutableStateOf(YearMonth.now()) }
```
Custom `Saver<YearMonth, Int>` defined inline in `CalendarScreen.kt` for `YearMonth`.

**Lifecycle-aware side effects:**
`LifecycleResumeEffect(Unit)` used in `ZaryadRoot` to call `vm.refreshToday()` on every resume (handles midnight date rollover). `LaunchedEffect(Unit)` used for one-shot permission requests.

## Material3 Dark Theme

**Single static dark scheme:**
No dynamic color, no light variant. One `darkColorScheme(...)` block in `ui/theme/Theme.kt` named `ZaryadColors`, wrapped by `ZaryadTheme`:
```kotlin
@Composable
fun ZaryadTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ZaryadColors, typography = ZaryadTypography, content = content)
}
```

**Token usage in composables:**
Always reference `MaterialTheme.colorScheme.*` tokens rather than raw color literals:
- `MaterialTheme.colorScheme.background` — the app-wide bg (`0xFF0B0E13`)
- `MaterialTheme.colorScheme.surface` — card bg (`0xFF151A21`)
- `MaterialTheme.colorScheme.surfaceVariant` — raised surface (`0xFF1E2530`)
- `MaterialTheme.colorScheme.primary` — accent (`0xFFB5FF3A`)
- `MaterialTheme.colorScheme.onSurfaceVariant` — secondary text

Named color constants (`Accent`, `RingExercise`, `RingStudy`, `RingTeeth`, `SportColor`, `Sad`) are imported directly from `ui/theme/Theme.kt` for cases where a color carries semantic meaning beyond what M3 tokens express (ring-specific colors, stop-red `Sad`).

**Typography:**
Custom `ZaryadTypography` in `ui/theme/Type.kt` — only the roles actually used are defined (7 roles). System font, no custom typeface.

## No Material Icons Dependency

`androidx.compose.material:material-icons-*` is not in `build.gradle.kts`. All icons are custom vector drawables in `app/src/main/res/drawable/`:
- `ic_today.xml`, `ic_study.xml`, `ic_calendar.xml`, `ic_stats.xml` — bottom nav tabs
- `ic_settings.xml`, `ic_stop.xml`, `ic_stat_zaryad.xml` — UI and notification icons

Load icons with `painterResource(R.drawable.ic_*)`, not `Icons.Default.*`.

## Custom Canvas Charts (`ui/components/Charts.kt`)

Three Chart composables, all using `androidx.compose.foundation.Canvas` directly:

**`ActivityRings(rings, modifier, strokeWidth, gap, trackColor)`**
- Concentric progress arcs (Apple Watch style). `rings[0]` is outermost.
- `RingSpec(progress: Float, color: Color)` as input data class.
- Each ring is individually animated via `animateFloatAsState(tween(900))`.
- Inset computed as `stroke/2 + index * (stroke + gap)`.

**`StudyDonut(slices, modifier, strokeWidth, emptyColor, center)`**
- Pie/donut distribution chart. Center slot is a `@Composable () -> Unit` lambda.
- `DonutSlice(label, value, color)` as input.
- Entry animation: single `animateFloatAsState` gating all sweepAngles via `360f * frac * anim`.
- Empty state: single grey arc drawn when `total <= 0f`.

**`WeeklyBars(bars, modifier, barColor, trackColor)`**
- Rounded-rectangle bar chart, bar width = `slot * 0.5f`, slot = `width / n`.
- `BarSpec(label, value, highlight)` as input.
- Fill uses `Brush.verticalGradient` fading from `barColor` to `barColor.copy(alpha=0.45f)`.
- Animation: `LaunchedEffect(bars) { play = true }` then `animateFloatAsState(tween(700))` scaling height.

## Repository and Data Layer Patterns

**Upsert for day data:**
`DayDao` uses `@Upsert` for all day writes. `ZaryadRepository.updateDay(epochDay, transform)` reads the current row (or constructs `DayEntity(epochDay)` if absent), applies the transform, then upserts:
```kotlin
suspend fun updateDay(epochDay: Long, transform: (DayEntity) -> DayEntity) {
    val cur = dayDao.getOnce(epochDay) ?: DayEntity(epochDay)
    dayDao.upsert(transform(cur))
    notifyChanged()
}
```

**Widget invalidation hook:**
`ZaryadRepository.onChanged: (() -> Unit)?` — set in `ZaryadApp` to trigger `DayWidget().updateAll(context)`. Callers invoke `notifyChanged()` after writes that affect widget data.

**Settings persistence:**
`DataStore<Preferences>` via `preferencesDataStore(name = "settings")` extension in `SettingsRepository.kt`. Timer state (`timer_start_millis`, `timer_subject_id`) is stored in the same DataStore so it survives process kill.

## Error Handling

**Silent catch in services and async paths:**
`try { ... } catch (_: Exception) { }` — empty catches are intentional for non-critical async I/O (timer persist, widget update). Variables named `_` signal explicitly ignored exceptions.

**Guard clauses in ViewModel actions:**
```kotlin
fun addSubject(name: String) {
    if (name.isBlank()) return
    viewModelScope.launch { repo.addSubject(name) }
}
```

**Null coalescing at repository boundary:**
DAOs return nullable types; the repository layer always converts to non-null before exposing to the ViewModel (e.g., `dayDao.getOnce(epochDay) ?: DayEntity(epochDay)`).

**PDF export returns `Uri?`:**
`CalendarPdf.exportMonth()` wraps the entire build+save in `try { ... } catch (e: Exception) { null }`. The caller (CalendarScreen) checks for null and shows a Toast.

## Function and Module Design

**ViewModel actions launch on `viewModelScope`:**
All mutating operations are `fun name() { viewModelScope.launch { ... } }`. No suspend functions are exposed on the ViewModel.

**Domain logic in top-level functions:**
Streak calculations (`currentStreak`, `bestStreak`) live in `domain/Stats.kt` as pure free functions taking only collections of `Long`. Extension properties on `DayEntity` (`exerciseCount`, `isStreakComplete`, etc.) live in `domain/Models.kt`.

**Services use own `CoroutineScope`:**
`StudyTimerService` creates `CoroutineScope(SupervisorJob() + Dispatchers.IO)` and cancels it in `onDestroy()`. Broadcast receivers use `goAsync()` + `CoroutineScope(Dispatchers.Default)`.

## Import Organization

1. Android/Java stdlib
2. `androidx.*` (alphabetical within)
3. `kotlinx.*`
4. Local `com.lexeler.zaryad.*`

No wildcard imports. File-level opt-ins declared with `@file:OptIn(...)` when needed (e.g., `ExperimentalCoroutinesApi`, `ExperimentalMaterial3Api`, `ExperimentalLayoutApi`).

---

*Convention analysis: 2026-06-18*
