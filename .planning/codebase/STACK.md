# Technology Stack

**Analysis Date:** 2026-06-18

## Languages

**Primary:**
- Kotlin 2.2.20 - All application source code (`app/src/main/java/com/lexeler/zaryad/`)

**Secondary:**
- XML - Android resource files (layouts, drawables, manifests) in `app/src/main/res/`

## Runtime

**Environment:**
- Android SDK — minSdk 26 (Android 8.0 Oreo), targetSdk 35 (Android 15)
- JVM target: JVM 17 (set in both `compileOptions` and `kotlin.compilerOptions`)

**Package Manager:**
- Gradle 8.14.3 (via Gradle Wrapper at `gradle/wrapper/gradle-wrapper.properties`)
- Lockfile: Not present (no `gradle.lockfile`)

## Frameworks

**Core:**
- Jetpack Compose BOM 2025.10.01 — entire UI layer; all screens are Composable functions
  - `androidx.compose.ui:ui` — Compose foundation
  - `androidx.compose.ui:ui-graphics` — Compose graphics
  - `androidx.compose.material3:material3` — Material3 design system; dark theme used throughout

**Widget:**
- Glance 1.1.1 (`androidx.glance:glance-appwidget`) — home screen app widget (`app/src/main/java/com/lexeler/zaryad/widget/DayWidget.kt`)

**Navigation:**
- Navigation Compose 2.9.5 (`androidx.navigation:navigation-compose`) — tab-based navigation in `app/src/main/java/com/lexeler/zaryad/ui/ZaryadNav.kt`

**Lifecycle:**
- Lifecycle 2.9.4 — ViewModel, StateFlow collection, `LifecycleResumeEffect`
  - `lifecycle-runtime-ktx`
  - `lifecycle-runtime-compose`
  - `lifecycle-viewmodel-compose`

**Build/Dev:**
- Android Gradle Plugin (AGP) 8.13.0 (`com.android.application`)
- KSP 2.2.20-2.0.4 (`com.google.devtools.ksp`) — annotation processing for Room DAO generation
- Kotlin Compose plugin 2.2.20 (`org.jetbrains.kotlin.plugin.compose`) — Compose compiler integration

## Key Dependencies

**Critical:**
- Room 2.8.4 (`androidx.room`) — local SQLite persistence; database definition at `app/src/main/java/com/lexeler/zaryad/data/db/ZaryadDatabase.kt`
  - `room-runtime` + `room-ktx` at runtime; `room-compiler` via KSP
- DataStore Preferences 1.1.7 (`androidx.datastore:datastore-preferences`) — settings and active-timer state persistence (`app/src/main/java/com/lexeler/zaryad/data/prefs/SettingsRepository.kt`)
- Coroutines 1.10.2 (`org.jetbrains.kotlinx:kotlinx-coroutines-android`) — async IO throughout repositories and services

**Infrastructure:**
- `androidx.core:core-ktx` 1.16.0 — Kotlin extensions for Android APIs
- `androidx.activity:activity-compose` 1.10.1 — `ComponentActivity` + Compose integration, permission launchers

## Configuration

**Environment:**
- No `.env` file or runtime secrets — app is fully offline with no external API keys
- Local Android SDK path: `sdk.dir=/home/lexeler/transcriber-app/.android-sdk` (declared in `local.properties`; the SDK is shared with the `transcriber-app` project)

**Build:**
- Version catalog: `gradle/libs.versions.toml` (all dependency and plugin versions in one place)
- Root build script: `build.gradle.kts`
- App module build script: `app/build.gradle.kts`
- Project settings: `settings.gradle.kts`
- JVM heap: `-Xmx2048m` (set in `gradle.properties`)
- Gradle build cache: enabled (`org.gradle.caching=true` in `gradle.properties`)
- Code style: official Kotlin style (`kotlin.code.style=official`)
- Repositories: Google Maven, Maven Central, Gradle Plugin Portal (configured in `settings.gradle.kts`; project repos disallowed via `FAIL_ON_PROJECT_REPOS`)

**Release:**
- ProGuard config: `app/proguard-rules.pro` (custom rules)
- Minification: disabled in release (`isMinifyEnabled = false`)
- versionCode: 1, versionName: "1.0"
- applicationId: `com.lexeler.zaryad`

## Platform Requirements

**Development:**
- JDK 21 Temurin (project targets JVM 17 bytecode, but Gradle toolchain is driven by host JDK; JDK 21 used locally)
- Android SDK at `/home/lexeler/transcriber-app/.android-sdk` (shared path via `local.properties`)
- Gradle 8.14.3

**Production:**
- Android 8.0+ (minSdk 26)
- Runs fully offline — no server, no network permissions declared

---

*Stack analysis: 2026-06-18*
