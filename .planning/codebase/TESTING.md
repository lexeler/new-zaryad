# Testing Patterns

**Analysis Date:** 2026-06-18

## Current State: No Automated Tests

There are **no test sources** in this repository. The directories `app/src/test/` and `app/src/androidTest/` do not exist. `build.gradle.kts` contains zero test dependencies (`testImplementation`, `androidTestImplementation`).

Verification performed to date:
- Clean Gradle compile (output in `build1.log`, `build2.log`)
- `lintDebug` — 0 errors, 0 warnings (output in `lint.log`)
- Multi-agent adversarial code review (10 issues identified and fixed before the first APK build)

All correctness assurance has been manual and structural, not automated.

## Test Framework

**Runner:** None configured  
**Config:** None  
**Dependencies:** None in `app/build.gradle.kts`

```bash
# No test commands are currently available.
# To add unit tests, append to app/build.gradle.kts:
#   testImplementation("junit:junit:4.13.2")
#   testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
```

## Test File Organization

**Current:** No `test/` or `androidTest/` source sets exist.

**Conventional Android layout when tests are added:**
```
app/src/
├── main/java/com/lexeler/zaryad/   # production code
├── test/java/com/lexeler/zaryad/   # JVM unit tests (to be created)
└── androidTest/java/com/lexeler/zaryad/  # instrumented tests (to be created)
```

## Where Tests Would Be Most Valuable

The following areas carry non-trivial logic with no coverage. Priority order reflects likelihood of silent regression.

### 1. Streak Math — `domain/Stats.kt` (High priority)

`currentStreak(completeDays, today)` and `bestStreak(completeDays)` contain branching logic that is easy to break silently. Both are pure functions — no Android context required. JVM unit tests are trivial to add.

Key cases to cover:
- Empty set → streak = 0
- Single day = today → current streak = 1
- Gap: today not complete but yesterday is → current streak continues from yesterday
- Today complete, yesterday missing → current streak = 1
- Consecutive run broken by a gap in the middle → best streak stops at the gap
- All days consecutive → best streak = n

Example test shape (JUnit4 + no extra libraries):
```kotlin
class StatsTest {
    @Test fun emptySetReturnsZero() {
        assertEquals(0, currentStreak(emptySet(), today = 100L))
        assertEquals(0, bestStreak(emptyList()))
    }

    @Test fun streakContinuesThroughIncompleteToday() {
        // yesterday complete, today not yet — streak should still be 1
        val complete = setOf(99L)
        assertEquals(1, currentStreak(complete, today = 100L))
    }

    @Test fun gapBreaksBestStreak() {
        val complete = setOf(1L, 2L, 3L, 5L, 6L) // gap at 4
        assertEquals(3, bestStreak(complete))
    }
}
```

### 2. Calendar Grid Offset — `ui/screens/CalendarScreen.kt` (High priority)

The first-column offset formula `(first.dayOfWeek.value + 6) % 7` maps Java's `DayOfWeek.MONDAY=1` to column 0. Identical formula appears in `pdf/CalendarPdf.kt`. A regression here would silently shift every day in the grid by one or more columns.

This logic can be extracted to a pure function in `util/DateUtil.kt` and unit-tested:
```kotlin
// candidate extraction:
fun calendarStartCol(ym: YearMonth): Int =
    (ym.atDay(1).dayOfWeek.value + 6) % 7

class CalendarGridTest {
    @Test fun januaryStartsOnCorrectColumn() {
        // 2024-01-01 is Monday → column 0
        assertEquals(0, calendarStartCol(YearMonth.of(2024, 1)))
    }

    @Test fun marchStartsOnCorrectColumn() {
        // 2024-03-01 is Friday → column 4
        assertEquals(4, calendarStartCol(YearMonth.of(2024, 3)))
    }
}
```

### 3. PDF Day-Map Construction — `ui/screens/CalendarScreen.kt` (Medium priority)

The `pdfDays` map built in the "Download PDF" click handler:
```kotlin
val pdfDays = (1..len).associateWith { d ->
    val ed = month.atDay(d).toEpochDay()
    val de = dayMap[ed]
    PdfDay(de?.exerciseCount ?: 0, de?.sport == true, studyMap[ed] ?: 0)
}
```
An off-by-one or wrong `epochDay` key lookup would produce blank/wrong cells in the exported PDF. Extracting this to a testable function and asserting that day-1 maps correctly is straightforward without any Android dependencies.

### 4. Repository DAO Logic — `data/repo/ZaryadRepository.kt` (Medium priority)

`updateDay(epochDay, transform)` is the write path for all habit toggles. Its correctness depends on Room's `@Upsert` and the read-modify-write cycle. An instrumented Room test (`androidTest`) using an in-memory database would cover:
- Insert-on-first-write (row absent before `updateDay`)
- Round-trip: toggle morning exercise, verify `exMorning = true`
- Double-toggle: two `updateDay` calls return to original state
- `addSession` with `durationSec = 0` is a no-op (guarded in `ZaryadRepository.kt` line 101)
- `ensureSeeded` only inserts when `count() == 0` (idempotency)

Example instrumented test shape:
```kotlin
@RunWith(AndroidJUnit4::class)
class ZaryadRepositoryTest {
    private lateinit var db: ZaryadDatabase
    private lateinit var repo: ZaryadRepository

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, ZaryadDatabase::class.java)
            .allowMainThreadQueries().build()
        // construct repo with in-memory db
    }

    @After fun tearDown() { db.close() }

    @Test fun updateDayCreatesRowIfAbsent() = runTest {
        repo.updateDay(1000L) { it.copy(exMorning = true) }
        val day = db.dayDao().getOnce(1000L)
        assertTrue(day?.exMorning == true)
    }
}
```

### 5. `formatDuration` / `formatStopwatch` — `util/DateUtil.kt` (Low priority)

Pure functions, no Android context. Easy to cover boundary cases (0 sec, 59 sec, 60 sec, 3600 sec, > 3600 sec). Low risk of regression but zero cost to add.

### 6. `DayEntity` Extension Properties — `domain/Models.kt` (Low priority)

`exerciseCount`, `teethCount`, `isStreakComplete`, `anyDone(studySeconds)` — all computable from a `DayEntity` instance. Trivial to test, good as living documentation of the domain rules.

## Summary of Gaps

| Area | File | Test type | Priority |
|------|------|-----------|----------|
| Streak calculation | `domain/Stats.kt` | JVM unit | High |
| Calendar grid offset | `ui/screens/CalendarScreen.kt` | JVM unit (after extraction) | High |
| PDF day-map assembly | `ui/screens/CalendarScreen.kt` | JVM unit (after extraction) | Medium |
| Repository DAO round-trip | `data/repo/ZaryadRepository.kt` | Instrumented Room | Medium |
| Duration formatting | `util/DateUtil.kt` | JVM unit | Low |
| DayEntity extensions | `domain/Models.kt` | JVM unit | Low |

---

*Testing analysis: 2026-06-18*
