# Workup — Project Guide & Agent Handoff

Workup is a local-only Android (Jetpack Compose, Kotlin, SQLite) exercise tracker (`com.workup.app`) designed around **autonomy-supportive psychological and behavioural principles** and a **bold 2000s physical-object kinetic UI**.

> Use the installed `impeccable` skill (`.agents/skills/impeccable/SKILL.md`) for UI/UX changes, layout work, and visual polish.

---

## 1. Non-Negotiable Psychological & Behavioural Requirements

Treat these as strict product requirements — reject or redesign any feature that conflicts with them:

- **No diagnoses or assumptions:** Never diagnose the user or assume ADHD, autism, PDA, or any other condition in copy, docs, or logic.
- **Autonomy first:** The user controls what and when they exercise, can change/abandon sessions without justification, and always has options to do something different, rest, or leave the app.
- **Zero guilt, streaks, or punishment:** NEVER implement streaks, streak resets, missed-day warnings, inactivity penalties, negative progress indicators, "overdue/missed/failed/incomplete" labels, "days since last workout" reminders, unfavourable past comparisons, or guilt-based copy.
- **Zero coercive accountability:** No compulsory daily targets, mandatory schedules, minimum durations, forced skip explanations, or escalating notifications.
- **Low-friction start:** Immediately accessible Start button (`GO FOR A WALK`), optional `5-MIN WALK` starter (asks *"Want to keep going?"* at most once, never mandatory), stop anytime and record actual duration (even 40s or 2 min is a valid session).
- **Home activity choices:** Treadmill walking (hero card), Weight training, Mobility and stretching, Rest, and Decide later.
- **Flexible optional goals:** Range or open targets, pause/edit/delete without justification, never pass/fail, disableable entirely without touching workout history.
- **Cumulative progress only:** Historical progress never disappears; rest days never hurt metrics; no missed-day calendars or red inactivity states.
- **Notifications off by default:** Explicit opt-in only, neutral copy (*"Fancy a walk today?"*), never repeated on the same day if ignored, never mentions inactivity or missed goals.
- **Physical safety & recovery:** Support adjustable treadmill speed/incline, upper/lower/full/custom resistance sessions, recovery notes after recent lifting, NEVER auto-increase weights or reps, and provide a calm `UNWELL?` safety check-in advising stopping and seeking medical guidance when needed.
- **Tone:** Friendly, casual, matter-of-fact, non-judgmental. Avoid hype/corporate praise (*"You crushed it!"*, *"Unstoppable!"*, *"Back on track!"*).
- **Privacy & local-only storage:** 100% local SQLite (`workup_local.db`), no account, **no `INTERNET` permission** in `AndroidManifest.xml`, local JSON/CSV export, and complete local wipe.

---

## 2. Committed User Decisions & UI Rules

- **No mascot / Kibo right now:** The user explicitly removed Kibo, the mascot room, and cosmetic rewards (*"I'll decide on character execution later"*). Do **not** re-add mascot features unless asked.
- **2000s kinetic physical-object UI:** Elements move in and out like physical hardware objects (inspired by Wipeout / PSP / Dreamcast and `gamelib`). All animations disable cleanly via the `KINETIC`/`STATIC` toggle (`LocalAnimationsEnabled`).
- **Tab title stinger:** 5-part mechanical stinger (`CutInTransitionOverlay` in `KineticMotion.kt`) with an opaque high-contrast backing card that glides in from left and whips off-screen right.
- **Zero filler text & minimal scrolling:** *"Every piece of text must fight tooth and nail to be on screen."* No eyebrows/kickers, no grey filler subtitles, no nested cards. Every top-level tab (`01 MOVE`, `02 LOG`, `03 GOALS`, `04 SETUP`) fits cleanly on one screen and pushes into dedicated nested sub-scenes (`WorkupSubScene`) with sticky bottom action bars and full Android `BackHandler` support.
- **Strict WCAG 2.1 contrast across all 3 themes:** **Paper Mint**, **Kinetic Classic**, and **Cyber Slate** — all color pairs are enforced by `ThemeContrastAuditTest.kt` (currently 117 pairs). Any new color token must be added to `KineticPalette` and verified in `ThemeContrastAuditTest.kt`.

---

## 3. Current Architecture & File Map

- **Domain (`app/src/main/kotlin/com/workup/app/domain/`)**
  - `Models.kt` — Core models, `ExerciseDifficulty` (`BEGINNER`/`INTERMEDIATE`/`ADVANCED`), `ExerciseDefinition.resolvedTutorialUrl()`, `CumulativeProgress` (including `muscleGroupSets`, `recentPulsePoints`, per-modality `PeriodBucket`), `UserPreferences`, `WorkupExportBundle`.
  - `WorkupCopy.kt` — Centralized neutral/friendly copy catalog (checked by automated tone tests).
  - `AutonomyEngine.kt` — Absence-agnostic greeting, recovery notes, dismissible suggestions, non-escalating notification gating, non-bumping starting sets.
  - `ProgressCalculator.kt` — Cumulative totals, PRs, muscle-group set aggregation, session pulse points, weekly/monthly buckets, descriptive goal references.
- **Data (`app/src/main/kotlin/com/workup/app/data/`)**
  - `DefaultExercises.kt` — 30 curated resistance exercises spanning all 7 muscle groups & 3 difficulty ratings, each with a verified live YouTube Short (`ATHLEAN-X™` & form specialists) + 3 starter routines.
  - `WorkupStorage.kt` — `WorkupStorage` interface + `InMemoryWorkupStorage` for JVM tests.
  - `WorkupDatabaseHelper.kt` — Local ACID SQLite (`DB_VERSION = 2` with non-destructive built-in exercise sync on upgrade, `ignoreUnknownKeys = true`).
  - `WorkupRepository.kt` — StateFlow snapshot, personalisation memory (never auto-increases weight/reps), JSON/CSV export, full local wipe.
- **Notifications (`app/src/main/kotlin/com/workup/app/notifications/`)**
  - `GentleNotificationScheduler.kt` — Opt-in AlarmManager/BroadcastReceiver neutral check-ins (disabled by default).
- **UI (`app/src/main/kotlin/com/workup/app/ui/` & `MainActivity.kt`)**
  - `MainActivity.kt` — App shell, top bar, status banner, `MainStageKey` animated tab/sub-scene router, `BackHandler`, SAF JSON/CSV export, external YouTube `ACTION_VIEW` tutorial launcher.
  - `WorkupViewModel.kt` — `WorkupTab` (`HOME`, `PROGRESS`, `GOALS`, `SETTINGS`), `WorkupSubScene` back stack, session ticker, active draft persistence, goal/routine/exercise/settings actions.
  - `theme/KineticTheme.kt` & `theme/Type.kt` — 3 themes + bundled 2000s fonts (`Dela Gothic One`, `Anton`, `Inter Tight`, `JetBrains Mono`, `Saira Condensed` in `app/src/main/res/font/`).
  - `kinetic/KineticMotion.kt` — `PhysicalSlab`, `KineticStageBackdrop`, 5-part `CutInTransitionOverlay`.
  - `kinetic/KineticPrimitives.kt` — `KineticButton`, `PowerStartButton`, `KineticChip`, `SegmentedGauge`, `KineticStripeRule`, `KineticSectionHeader`, `KineticBottomDock`, `SubSceneHeader`, `KineticNavRow`, `SubSceneStickyFooter`, `DifficultyBadge`, `YoutubeTutorialButton`.
  - `kinetic/KineticVisualizations.kt` — 2000s Canvas telemetry instruments for `LOG`: `OrbitalTelemetryDeck` (36-tick orbital tachometer + stepped LED channels + hardware lamps), `EqualizerTrendChart` (stacked vertical LED equalizer + graduated ruler), `MuscleRadarWeb` (7-axis heptagonal muscle spiderweb radar + sonar sweep), `TelemetryPulseScope` (12-session pulse oscilloscope).
  - `screens/HomeScreen.kt` — Zero-scroll Home hub.
  - `screens/WorkoutsScenes.kt` — `LogWalkScene`, `WeightStartScene`, `WorkoutsHubScene`, `RoutineBuilderScene`, `ExerciseLibraryScene`, `CustomExerciseScene`.
  - `screens/ProgressScreen.kt` — Zero-scroll 2000s visual `LOG` cockpit + `HistoryScene` + `RecordsScene`.
  - `screens/GoalsScreen.kt` — Zero-scroll `GoalsScreen` + `GoalEditorScene`.
  - `screens/SettingsScreen.kt` — Zero-scroll `SettingsScreen` + `PreferencesScene`, `NotificationsScene`, `PrivacyDataScene`.
  - `screens/ActiveSessionScreen.kt` — Live walk/lift/mobility tracker with sticky save bar, `PickExerciseScene`, and `SafetyCheckScene`.
- **Tests**
  - `app/src/test/kotlin/com/workup/app/AcceptanceRequirementsTest.kt` — 20 JVM unit tests covering behavioural acceptance criteria, tone compliance, recovery, privacy, sub-scene navigation, 30-exercise catalog, and telemetry aggregation.
  - `app/src/test/kotlin/com/workup/app/ThemeContrastAuditTest.kt` — 117 WCAG 2.1 contrast assertions across all 3 themes.
  - `app/src/androidTest/kotlin/com/workup/app/WorkupInstrumentedTest.kt` — 6 on-device SQLite + Compose UI tests.

---

## 4. Building & Testing

- **Target / Compile SDK:** Android API 36 (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`), AGP `9.0.1`, Kotlin `2.3.10`, JDK 17.
- **Fast JVM tests (no emulator required — ideal in Cloud Remote Agents):**
  ```bash
  ./gradlew testDebugUnitTest
  ```
- **Full debug APK + Android Lint (verify 0 non-dependency warnings in `app/build/reports/lint-results-debug.xml`):**
  ```bash
  ./gradlew testDebugUnitTest assembleDebug lintDebug
  ```
- **On-device instrumented tests (when an Android emulator/device is connected):**
  ```bash
  ./gradlew connectedDebugAndroidTest
  ```
