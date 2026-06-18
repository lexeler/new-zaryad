# Codebase Concerns

**Analysis Date:** 2026-06-18

---

## Critical Risk: No Runtime UAT

**Untested on any physical device or emulator:**
- Risk: All verification so far is compile + lint + adversarial code review only. No functional test has run on Android hardware.
- Files: entire `app/src/main/`
- Impact: Any runtime assumption (foreground service timing, Doze behavior, notification channels, widget rendering, Room on-device, PDF export to MediaStore) could fail silently or crash.
- Fix approach: sideload the debug APK via `adb install -r zaryad.apk` and manually exercise every screen, the timer flow, reminder firing, widget tap, and PDF export before any wider distribution.

---

## Test Coverage Gaps

**No automated tests exist:**
- What's not tested: everything — unit logic (`currentStreak`, `bestStreak`, `epochDayOf`, `formatDuration`), DAO queries, ViewModel state flows, service lifecycle.
- Files: no `app/src/test/` or `app/src/androidTest/` directory at all.
- Risk: Any refactor breaks silently. Pure-Kotlin domain functions in `domain/Stats.kt` and `domain/Models.kt` and `util/DateUtil.kt` are the lowest-cost starting point for JUnit tests.
- Priority: High for domain logic; Medium for DAO layer.

---

## Tech Debt

**FGS type `specialUse|dataSync` — Play Store blocker:**
- Issue: `android:foregroundServiceType="specialUse|dataSync"` in `app/src/main/AndroidManifest.xml:34`. The `specialUse` type requires a manual justification review by Google Play policy team before the app can be published.
- Files: `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/lexeler/zaryad/timer/StudyTimerService.kt:116-117`
- Impact: Fine for personal sideload. Blocked for Play Store unless the PROPERTY_SPECIAL_USE_FGS_SUBTYPE justification is accepted.
- Fix approach: Consider switching to `foregroundServiceType="dataSync"` only (used on API 26–33) and `specialUse` only on API 34+ where `dataSync` alone is not accepted for a stopwatch use-case; or file the Play policy justification.

**Debug-only signing — no release config:**
- Issue: `app/build.gradle.kts` has no `signingConfigs` block and `release` buildType has no signing config. Only the debug APK (`zaryad.apk` in repo root) exists.
- Files: `app/build.gradle.kts:22-29`
- Impact: Cannot produce a release build that survives app updates on a device; debug key changes between machines.
- Fix approach: Add a `signingConfigs.release` block referencing a keystore (keep keystore out of version control).

**ProGuard disabled for release:**
- Issue: `isMinifyEnabled = false` in the release build type.
- Files: `app/build.gradle.kts:25`
- Impact: Release APK includes full debug symbols and unused code. For a personal app this is low risk, but APK size is larger than needed.

**`exportSchema = false` on Room — no migration path:**
- Issue: `ZaryadDatabase.kt:11` disables schema export. No migration history is tracked and no `fallbackToDestructiveMigration()` is configured.
- Files: `app/src/main/java/com/lexeler/zaryad/data/db/ZaryadDatabase.kt`
- Impact: Any future schema change (new column, new table) requires either a manual migration (hard to write correctly without the schema JSON) or clearing the user's database.
- Fix approach: Set `exportSchema = true`, add `schemaLocation` to KSP args, commit generated schema JSON to version control.

**Build environment is fragile:**
- Issue: Direct Maven Central is blocked by DPI censorship. Gradle must use a local xray proxy configured via `systemProp.https.proxyHost` / `systemProp.https.proxyPort` in `~/.gradle/gradle.properties` (not in the repo). First-time build after proxy setup requires `--refresh-dependencies` to clear negative caches.
- Files: `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`
- Impact: The project cannot be built on a clean machine without manual proxy configuration. The build instructions in `README.md` also hardcode a machine-specific `JAVA_HOME` path (`/home/lexeler/transcriber-app/.jdk/jdk-21.0.11+10`).
- Fix approach: Document the proxy setup more explicitly; consider using a `gradle.properties` template in the repo. The `JAVA_HOME` in README should reference a portable location or a toolchain block in `build.gradle.kts`.

**Toolchain version ceiling:**
- Issue: Kotlin is pinned to 2.2.20 because AGP 8.13.0 caps it. Upgrading Kotlin requires bumping AGP first. Lint also warns that Kotlin 2.4.0 and AGP 8.13.0 → Gradle 8.14.5 updates are available.
- Files: `gradle/libs.versions.toml:1-4`, `gradle/wrapper/gradle-wrapper.properties`
- Impact: Falling behind on compiler features; AGP 8.13.0 will eventually leave the support window.
- Fix approach: Bump AGP first (to unlock a higher Kotlin ceiling), then update Kotlin and KSP together (KSP version must match Kotlin version exactly: `2.x.y-2.0.z` format).

---

## Known Bugs / Fragile Logic

**Widget button only toggles `exMorning`, not `exEvening`:**
- Symptoms: Tapping "+ Зарядка" on the home-screen widget toggles the morning exercise flag only, regardless of whether morning has already been done. Evening exercise is never settable from the widget.
- Files: `app/src/main/java/com/lexeler/zaryad/widget/DayWidget.kt:69-76`
- Trigger: Tap the widget button when morning is already `true` — it silently un-does morning. The label says "Зарядка ✓" but tapping again clears it.
- Workaround: None from the widget; use the main app to set evening exercise.

**`updateDay` has a read-modify-write race (no Room transaction):**
- Symptoms: If two habit buttons are tapped very quickly (unlikely but possible), one `updateDay` call could read stale state and overwrite a concurrent write.
- Files: `app/src/main/java/com/lexeler/zaryad/data/repo/ZaryadRepository.kt:43-46`
- Trigger: Rapid consecutive taps on different habit buttons while the DB write for the first tap is still in flight.
- Fix approach: Wrap the read+upsert in a Room `@Transaction` function on the DAO, or use a serialized `Mutex` in the repository.

**Timer session silently dropped if subject state is corrupt:**
- Symptoms: In `StudyTimerService.stopAndSave()`, the condition `if (start > 0 && subjectId >= 0)` means that if `TIMER_START` is positive but `TIMER_SUBJECT` was cleared from DataStore (e.g., by a concurrent `clearTimer` call or a DataStore corruption), the entire study session is silently discarded with no user feedback.
- Files: `app/src/main/java/com/lexeler/zaryad/timer/StudyTimerService.kt:91-106`
- Exception block on line 85 also silently swallows all exceptions during `setTimer`, so if DataStore write fails, the start time is never persisted and `stopAndSave` will find `start == 0`.

**Streak rule is hardcoded (both exercises = complete day):**
- Issue: `val DayEntity.isStreakComplete: Boolean get() = exMorning && exEvening` in `domain/Models.kt:14-15`. The streak definition is baked into code with no way for the user to configure it (e.g., "count the day if I did morning only").
- Files: `app/src/main/java/com/lexeler/zaryad/domain/Models.kt:14-15`
- Impact: A user who did one exercise but not the other gets no streak credit. This is intentional design but inflexible; any future change to the rule requires a code change and could retroactively alter historical streaks.

**Stale timer restored from cloud backup:**
- Issue: `backup_rules.xml` and `data_extraction_rules.xml` both include `datastore/`. DataStore holds `TIMER_START` and `TIMER_SUBJECT`. Restoring a backup from days/weeks ago will restore a stale `TIMER_START`, causing the app to show a timer that has been "running" for days.
- Files: `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml`
- Trigger: Reinstall app and restore from Google Backup.
- Fix approach: Exclude `datastore/settings` from backup, or add startup logic in `ZaryadApp` that validates `TIMER_START` is within a reasonable threshold (e.g., < 24 h ago) and clears it otherwise.

**`exPct` calculation in StatsScreen uses only days with DB rows:**
- Issue: `StatsScreen.kt:76`: `span` is computed as `today - recent.minOf { it.epochDay } + 1`, which is the range from the first *recorded* day to today. Days with no activity have no DB row, so `recent` only contains days where something was touched. If a user started using the app 30 days ago but only has entries for 10 days, the denominator is 10 days × 2, not 30 × 2, inflating the percentage.
- Files: `app/src/main/java/com/lexeler/zaryad/ui/screens/StatsScreen.kt:76-77`
- Impact: Cosmetic — overstated completion percentage for new users.

---

## Performance Bottlenecks

**`observeAllDays()` loaded for streak computation:**
- Issue: `ZaryadViewModel.kt:82-85` combines `repo.observeAllDays()` (a full table scan emitting on every DB change) with `_today` to compute streak. As the user's history grows over months/years, this flow re-emits the entire `DayEntity` list on every single habit toggle.
- Files: `app/src/main/java/com/lexeler/zaryad/ui/ZaryadViewModel.kt:82-85`, `app/src/main/java/com/lexeler/zaryad/data/db/Daos.kt:23`
- Impact: Low today (personal app, likely < 1000 rows ever). Mitigation if needed: use `completeDaysOnce()` in a dedicated flow query instead.

**Widget `updateAll` triggered on every `notifyChanged()` call:**
- Issue: `ZaryadApp.kt:20-22` calls `DayWidget().updateAll(applicationContext)` for every habit toggle, every study session save, and every subject change. Each call re-runs `DayWidget.provideGlance()` which hits Room and DataStore.
- Files: `app/src/main/java/com/lexeler/zaryad/ZaryadApp.kt:20-22`, `app/src/main/java/com/lexeler/zaryad/widget/DayWidget.kt:48-63`
- Impact: Acceptable for low write frequency; becomes noisy only if notifications fire rapidly.

---

## Fragile Areas

**`ReminderFireReceiver` coroutine scope is untracked:**
- Files: `app/src/main/java/com/lexeler/zaryad/reminder/ReminderFireReceiver.kt:26`
- Why fragile: `CoroutineScope(Dispatchers.Default).launch { ... }` creates an orphaned scope. While `goAsync()` keeps the receiver alive until `pending.finish()` is called in the `finally` block, the scope itself has no parent and is never cancelled explicitly. A crash inside `rescheduleSlot` would still call `finally` (correct), but the scope leaks if the coroutine is somehow suspended indefinitely.
- Same pattern in `ReminderReceiver.kt:16`.

**`Graph` singleton holds `applicationContext`-backed objects in `lateinit` statics — StaticFieldLeak:**
- Files: `app/src/main/java/com/lexeler/zaryad/Graph.kt:12-13`
- Why fragile: Lint warns `StaticFieldLeak` because `SettingsRepository` stores a `Context` reference in a static (`object`) field. Although the context stored is `applicationContext` (safe), lint cannot verify this, and any future change to pass an Activity context would be a real leak.
- Safe modification: No change needed for applicationContext usage; be careful never to pass an Activity context to `Graph.init()`.

**`file_paths.xml` is declared but has no `FileProvider` in the manifest:**
- Files: `app/src/main/res/xml/file_paths.xml`
- Why fragile: Lint flags it as `UnusedResources`. No `<provider android:name="androidx.core.content.FileProvider">` is registered in `AndroidManifest.xml`. On API 26–28, `CalendarPdf.kt:176` uses `Uri.fromFile(file)` which requires a FileProvider on API 24+ to be shared with other apps. Since `Uri.fromFile` is used here only to return the URI internally (not shared via Intent), it may work, but if a future change tries to share the PDF URI externally, it will throw `FileUriExposedException`.
- Fix approach: Either register a FileProvider and reference `file_paths.xml`, or remove `file_paths.xml` entirely.

---

## Security Considerations

**No security concerns applicable:**
- The app has no network access, no user authentication, no sensitive data beyond personal habit records, and all data stays on-device.
- `android:allowBackup="true"` means habit data and settings are included in Google Backup (see stale timer concern above). This is a privacy consideration, not a security risk.

---

## Dependencies at Risk

**`targetSdk = 35` while API 36 is the current stable — lint OldTargetApi:**
- Risk: Google Play will eventually require `targetSdk >= 36` for new app submissions.
- Files: `app/build.gradle.kts:17`

**Multiple dependencies have available updates (from lint `GradleDependency` / `NewerVersionAvailable`):**
- `androidx.compose:compose-bom` 2025.10.01 → 2026.06.00
- `androidx.lifecycle:*` 2.9.4 → 2.11.0
- `androidx.activity:activity-compose` 1.10.1 → 1.13.0
- `androidx.core:core-ktx` 1.16.0 → 1.19.0
- `kotlinx-coroutines-android` 1.10.2 → 1.11.0
- Kotlin 2.2.20 → 2.4.0 (requires AGP bump first)
- Files: `gradle/libs.versions.toml`
- Impact: Low immediate risk; these are all backwards-compatible. Update in batch after physical device validation.

---

## Missing Critical Features

**No notification-permission rationale or fallback UI:**
- Problem: `ZaryadNav.kt:54-68` silently requests `POST_NOTIFICATIONS` once. If denied, reminders are permanently disabled with no in-app explanation or path to re-enable via Settings.
- Blocks: Users who deny notifications on first launch will never see reminders.

**No delete/edit for study sessions:**
- Problem: A study session saved to `study_session` table cannot be corrected or deleted from the UI. If the timer was accidentally left running, there is no way to remove the inflated session short of clearing the app's data.
- Files: `app/src/main/java/com/lexeler/zaryad/data/db/Daos.kt` (no `delete` method on `StudyDao`)

**Reminder alarms are not re-scheduled after a battery optimizer kill:**
- Problem: `setAndAllowWhileIdle` alarms (used in `ReminderScheduler.kt:49`) survive Doze cycles but are cancelled if the system kills the process and the next `BOOT_COMPLETED` hasn't fired yet. On aggressive OEM ROMs (Xiaomi, Huawei, Samsung), background app termination can silently drop the pending alarms without a reboot event.
- Files: `app/src/main/java/com/lexeler/zaryad/reminder/ReminderScheduler.kt:49`
- Mitigation documented in `README.md` as a manual step (disable battery optimization for the app).

---

*Concerns audit: 2026-06-18*
