# External Integrations

**Analysis Date:** 2026-06-18

## Overview

Зaryad is a fully **offline** app. There are no network requests, no remote APIs, and no third-party SDKs. "Integrations" are on-device Android subsystems consumed by the app.

## APIs & External Services

None. No network permissions are declared in `app/src/main/AndroidManifest.xml`. No HTTP client or network library is present in `gradle/libs.versions.toml`.

## Data Storage

### Room SQLite Database

**Database name:** `zaryad.db` (created via `Room.databaseBuilder(..., "zaryad.db")`)

**Definition:** `app/src/main/java/com/lexeler/zaryad/data/db/ZaryadDatabase.kt`
- Singleton pattern with double-checked locking
- Schema version: 1; `exportSchema = false`
- Accessed exclusively via `Graph.repository` (`app/src/main/java/com/lexeler/zaryad/Graph.kt`)

**Tables (entities defined in `app/src/main/java/com/lexeler/zaryad/data/db/Entities.kt`):**

| Table | Entity Class | Purpose |
|-------|-------------|---------|
| `day` | `DayEntity` | Daily habit checkboxes: morning/evening exercise, teeth, sport, optional note; keyed by `epochDay` (Long) |
| `subject` | `SubjectEntity` | Study subjects with name, color, sort order, and archive flag |
| `study_session` | `StudySessionEntity` | Each timer stop creates one row: `subjectId`, `epochDay`, `startMillis`, `durationSec`; indexed on `epochDay` and `subjectId` |

**Projections:**
- `SubjectTotal` — aggregate `SUM(durationSec)` grouped by subject
- `DayTotal` — aggregate `SUM(durationSec)` grouped by epochDay

**DAOs (`app/src/main/java/com/lexeler/zaryad/data/db/Daos.kt`):**
- `DayDao` — upsert, observe single day, observe range, list complete days
- `SubjectDao` — insert, update, count, observe active/all
- `StudyDao` — insert session, observe totals for day/range/all-time, observe subject totals

**Repository layer:** `app/src/main/java/com/lexeler/zaryad/data/repo/ZaryadRepository.kt`
- Thin facade over all three DAOs
- Exposes Kotlin `Flow<T>` streams for reactive UI updates
- `onChanged` hook triggers Glance widget refresh after any mutation

### Preferences DataStore

**Store name:** `settings` (file: `settings.preferences_pb` in app's data directory)

**Definition:** `app/src/main/java/com/lexeler/zaryad/data/prefs/SettingsRepository.kt`
- Accessed via `Context.dataStore` extension property (`preferencesDataStore(name = "settings")`)

**Keys stored:**

| Key | Type | Default | Purpose |
|-----|------|---------|---------|
| `reminders_enabled` | Boolean | true | Master toggle for AlarmManager reminders |
| `morning_h` / `morning_m` | Int | 8 / 0 | Morning alarm time |
| `evening_h` / `evening_m` | Int | 21 / 30 | Evening alarm time |
| `daily_goal_min` | Int | 60 | Daily study goal (minutes) |
| `sport_weekly_goal` | Int | 3 | Weekly sport sessions goal |
| `timer_start_millis` | Long | 0 | Active timer start timestamp (survives process kill) |
| `timer_subject_id` | Long | -1 | Active timer's subject (survives process kill) |

## Authentication & Identity

None. No user accounts, no sign-in flow.

## Foreground Service — Study Timer

**Class:** `app/src/main/java/com/lexeler/zaryad/timer/StudyTimerService.kt`

**Declared in manifest** with `foregroundServiceType="specialUse|dataSync"`.

**Permissions required:**
- `android.permission.FOREGROUND_SERVICE`
- `android.permission.FOREGROUND_SERVICE_SPECIAL_USE`
- `android.permission.FOREGROUND_SERVICE_DATA_SYNC`

**Behavior:**
- Started via `ContextCompat.startForegroundService()` from `ZaryadViewModel.startTimer()`
- Calls `startForeground()` immediately before any IO to meet the 5-second ANR deadline
- Elapsed time computed as `now - startMillis`; no CPU polling in the background
- On `ACTION_STOP`: reads `startMillis` and `subjectId` from DataStore, writes a `StudySessionEntity` row to Room, clears DataStore timer keys, then stops itself
- Notification channel id: `study_timer` (IMPORTANCE_LOW, no badge, no sound)

## Notifications

Two notification channels:

### Timer channel (`study_timer`)
- Created by `StudyTimerService`
- IMPORTANCE_LOW (silent, no badge)
- Ongoing notification with live chronometer (`setUsesChronometer(true)`)
- Action button "Стоп" triggers `ACTION_STOP` via `PendingIntent`

### Reminders channel (`reminders`)
- Created by `ReminderFireReceiver` (`app/src/main/java/com/lexeler/zaryad/reminder/ReminderFireReceiver.kt`)
- IMPORTANCE_HIGH (heads-up)
- Morning notification ID: 2001; Evening notification ID: 2002

**Runtime permission:** `POST_NOTIFICATIONS` requested on first launch (Android 13+) via `ActivityResultContracts.RequestPermission()` in `ZaryadNav.kt`.

## AlarmManager — Daily Reminders

**Scheduler:** `app/src/main/java/com/lexeler/zaryad/reminder/ReminderScheduler.kt`

**API used:** `AlarmManager.setAndAllowWhileIdle()` — fires even in Doze mode

**Alarm type:** `RTC_WAKEUP`

**Receivers:**
- `ReminderFireReceiver` (unexported) — receives `com.lexeler.zaryad.reminder.FIRE`, shows notification, reschedules the same slot for the next day
- `ReminderReceiver` (exported) — receives `android.intent.action.BOOT_COMPLETED`, restores both alarms from DataStore settings after device reboot

**Permission:** `RECEIVE_BOOT_COMPLETED`

**Request codes:** 101 (morning), 102 (evening)

**Scheduling:** Alarms are re-applied from `ZaryadApp.onCreate()` at startup and whenever reminder settings change in `ZaryadViewModel.updateReminderSettings()`.

## Glance App Widget

**Widget class:** `app/src/main/java/com/lexeler/zaryad/widget/DayWidget.kt`

**Receiver:** `DayWidgetReceiver` (exported, responds to `android.appwidget.action.APPWIDGET_UPDATE`)

**Widget info XML:** `app/src/main/res/xml/day_widget_info.xml`

**Data flow:** On update, `DayWidget.provideGlance()` reads from `Graph.repository` (Room + DataStore) and renders current day's exercise count, study minutes, and streak counter.

**Update trigger:** `ZaryadRepository.onChanged` hook calls `DayWidget().updateAll(context)` after any Room write. Hook is wired in `ZaryadApp.onCreate()`.

**Interactive action:** `ToggleExerciseAction` (ActionCallback) toggles `exMorning` directly from the widget without opening the app.

## PDF Export — MediaStore Downloads

**Class:** `app/src/main/java/com/lexeler/zaryad/pdf/CalendarPdf.kt`

**API used:**
- `android.graphics.pdf.PdfDocument` — constructs a single A4 page (595×842pt) with Canvas drawing
- `MediaStore.Downloads` (API 29+) — inserts the PDF into the shared Downloads collection using `ContentResolver` with `IS_PENDING` flag; no storage permission needed on API 29+
- `Context.getExternalFilesDir(DIRECTORY_DOWNLOADS)` (API 26–28 fallback) — writes to app-scoped external storage; no runtime permission required

**Output filename pattern:** `zaryad_YYYY_MM.pdf`

**No permissions required** — MediaStore scoped storage access and app-scoped external files require no `WRITE_EXTERNAL_STORAGE` on minSdk 26+.

## Monitoring & Observability

**Error Tracking:** None — no Crashlytics, Sentry, or equivalent.

**Logs:** Standard `Exception` swallowing with `catch (_: Exception) {}` in fire-and-forget coroutines (timer service, PDF export). No structured logging framework.

## CI/CD & Deployment

**Hosting:** Local / sideload — `zaryad.apk` present at repo root (`/home/lexeler/zaryad/zaryad.apk`)

**CI Pipeline:** None — no GitHub Actions, Fastlane, or equivalent configured.

## Webhooks & Callbacks

**Incoming:** None.

**Outgoing:** None.

---

*Integration audit: 2026-06-18*
