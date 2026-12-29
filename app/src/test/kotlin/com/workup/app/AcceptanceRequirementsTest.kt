package com.workup.app

import androidx.lifecycle.viewModelScope
import com.workup.app.data.DefaultExercises
import com.workup.app.data.InMemoryWorkupStorage
import com.workup.app.data.WorkupRepository
import com.workup.app.domain.ActivityType
import com.workup.app.domain.AutonomyEngine
import com.workup.app.domain.DistanceUnit
import com.workup.app.domain.ExerciseDifficulty
import com.workup.app.domain.ExerciseLogEntry
import com.workup.app.domain.FlexibleGoal
import com.workup.app.domain.GoalMetric
import com.workup.app.domain.GoalWindow
import com.workup.app.domain.MuscleGroup
import com.workup.app.domain.NotificationKind
import com.workup.app.domain.NotificationSettings
import com.workup.app.domain.ProgressCalculator
import com.workup.app.domain.ResistanceDetails
import com.workup.app.domain.ResistanceSet
import com.workup.app.domain.ResistanceSplit
import com.workup.app.domain.WorkoutRoutine
import com.workup.app.domain.WorkoutSession
import com.workup.app.domain.WorkupCopy
import com.workup.app.notifications.GentleNotificationScheduler
import com.workup.app.ui.WorkupSubScene
import com.workup.app.ui.WorkupTab
import com.workup.app.ui.WorkupViewModel
import com.workup.app.ui.kinetic.allocateRingSegments
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Automated verification of the behavioural acceptance requirements, language/tone
 * compliance, optional 5-min non-repeating cue, privacy export/wipe,
 * and physical safety/recovery logic.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AcceptanceRequirementsTest {

  private val testDispatcher = StandardTestDispatcher()
  private var fakeNowMs = 1_760_000_000_000L

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    fakeNowMs = 1_760_000_000_000L
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun createStack(): Pair<InMemoryWorkupStorage, WorkupViewModel> {
    val storage = InMemoryWorkupStorage()
    val repo = WorkupRepository(storage, clock = { fakeNowMs })
    val vm = WorkupViewModel(repo, clock = { fakeNowMs })
    return storage to vm
  }

  private val forbiddenPhrases = listOf(
    "streak",
    "overdue",
    "missed",
    "failed",
    "failure",
    "incomplete",
    "no excuses",
    "haven't exercised",
    "lazy",
    "undisciplined",
    "falling behind",
    "back on track",
    "crushed your goals",
    "unstoppable",
    "let yourself down",
    "do better tomorrow",
    "misses you",
    "lose your progress",
    "only done",
    "adhd",
    "autism",
    "pda",
  )

  private fun assertNeutralFriendlyTone(text: String) {
    val lower = text.lowercase()
    for (banned in forbiddenPhrases) {
      assertFalse("Found forbidden phrase '$banned' in: $text", lower.contains(banned))
    }
  }

  // Acceptance Test 1: Opening the application after seven days of inactivity produces no negative feedback.
  @Test
  fun at01_openingAfterSevenDaysInactivityProducesNoNegativeFeedback() = runTest(testDispatcher) {
    val (storage, vm1) = createStack()
    vm1.logQuickWalk(durationSeconds = 600L, speedKmh = 4.5, inclinePercent = 1.0)
    runCurrent()

    // Jump forward 8 days with zero activity
    fakeNowMs += 8L * 86_400_000L
    val repoAfterBreak = WorkupRepository(storage, clock = { fakeNowMs })
    val vmAfterBreak = WorkupViewModel(repoAfterBreak, clock = { fakeNowMs })
    runCurrent()

    val greeting = vmAfterBreak.uiState.value.greeting
    assertTrue(greeting.isNotBlank())
    assertNeutralFriendlyTone(greeting)
    assertFalse(greeting.contains("7") || greeting.contains("8") || greeting.contains("days"))
    assertNull(vmAfterBreak.uiState.value.statusBanner)
  }

  // Acceptance Test 2: Skipping a planned workout does not change previously accumulated progress.
  @Test
  fun at02_skippingPlannedWorkoutDoesNotAlterAccumulatedProgress() = runTest(testDispatcher) {
    val (storage, vm) = createStack()
    vm.logQuickWalk(durationSeconds = 900L, speedKmh = 4.8, inclinePercent = 1.0)
    runCurrent()
    val before = vm.uiState.value.snapshot.progress

    // Start a planned lifting routine, then skip/abandon it without saving, plus advance 5 days
    val routineId = vm.uiState.value.snapshot.routines.first().id
    vm.startResistanceSession(ResistanceSplit.UPPER_BODY, routineId)
    runCurrent()
    vm.abandonActiveSession(switchToRest = false)
    runCurrent()
    fakeNowMs += 5L * 86_400_000L

    val repoLater = WorkupRepository(storage, clock = { fakeNowMs })
    val after = repoLater.snapshot.value.progress
    assertEquals(before.totalWalkingSeconds, after.totalWalkingSeconds)
    assertEquals(before.totalWalkingDistanceKm, after.totalWalkingDistanceKm, 0.0001)
    assertEquals(before.walkingSessionCount, after.walkingSessionCount)
    assertEquals(before.resistanceSessionCount, after.resistanceSessionCount)
  }

  // Acceptance Test 3: Starting a two-minute walk records a valid session.
  @Test
  fun at03_twoMinuteWalkRecordsValidSession() = runTest(testDispatcher) {
    val (_, vm) = createStack()
    vm.startTreadmillSession(fiveMinStarter = false)
    advanceTimeBy(120_500L)
    runCurrent()
    vm.saveActiveSession()
    runCurrent()

    val snap = vm.uiState.value.snapshot
    assertEquals(1, snap.sessions.size)
    val saved = snap.sessions.first()
    assertEquals(ActivityType.TREADMILL_WALK, saved.activityType)
    assertEquals(120L, saved.durationSeconds)
    assertEquals(1, snap.progress.walkingSessionCount)
    assertEquals(120L, snap.progress.totalWalkingSeconds)
    assertTrue((saved.treadmillDetails?.distanceKm ?: 0.0) > 0.1)
    val banner = vm.uiState.value.statusBanner
    assertNotNull(banner)
    assertTrue(banner!!.contains("saved", ignoreCase = true))
    assertNeutralFriendlyTone(banner)
  }

  // Acceptance Test 4: Stopping a session early does not generate a failure state.
  @Test
  fun at04_stoppingSessionEarlyDoesNotGenerateFailureState() = runTest(testDispatcher) {
    val (_, vm) = createStack()
    vm.startTreadmillSession(fiveMinStarter = true)
    // User stops early after 40 seconds (well before the optional 5-min cue)
    advanceTimeBy(40_500L)
    runCurrent()
    vm.updateActiveSessionNotes("Short breather walk")
    vm.saveActiveSession(stoppedForDiscomfort = false)
    runCurrent()

    assertNull(vm.uiState.value.activeSession)
    assertEquals(1, vm.uiState.value.snapshot.sessions.size)
    assertEquals(40L, vm.uiState.value.snapshot.sessions.first().durationSeconds)
    assertEquals(1, vm.uiState.value.snapshot.progress.walkingSessionCount)
    val banner = vm.uiState.value.statusBanner
    assertNotNull(banner)
    assertTrue(banner!!.contains("saved", ignoreCase = true))
    assertNeutralFriendlyTone(banner)
  }

  // Voluntary extension after 5-min optional cue asks at most ONCE and never repeatedly prompts.
  @Test
  fun optionalFiveMinuteCueAsksOnlyOnceWhenExtending() = runTest(testDispatcher) {
    val (_, vm) = createStack()
    vm.startTreadmillSession(fiveMinStarter = true)
    advanceTimeBy(300_500L)
    runCurrent()
    assertTrue(vm.uiState.value.showKeepGoingCue)

    vm.continueAfterFiveMinCue()
    assertFalse(vm.uiState.value.showKeepGoingCue)

    // Continue walking another 10 minutes — must NEVER prompt again
    advanceTimeBy(600_000L)
    runCurrent()
    assertFalse(vm.uiState.value.showKeepGoingCue)
    vm.saveActiveSession()
    runCurrent()
    assertEquals(900L, vm.uiState.value.snapshot.sessions.first().durationSeconds)
  }

  // Acceptance Test 5: The user can delete a goal without being asked to justify the decision.
  @Test
  fun at05_deleteGoalWithoutJustification() = runTest(testDispatcher) {
    val (_, vm) = createStack()
    val goal = FlexibleGoal(
      id = "g_walk_range",
      title = "Easy weekly walks",
      metric = GoalMetric.WALK_MINUTES,
      minTarget = 20.0,
      maxTarget = 45.0,
      window = GoalWindow.WEEKLY,
    )
    vm.saveGoal(goal)
    runCurrent()
    assertEquals(1, vm.uiState.value.snapshot.goals.size)

    // Single direct call deletes immediately with no confirmation/justification gate
    vm.deleteGoal(goal.id)
    runCurrent()
    assertTrue(vm.uiState.value.snapshot.goals.isEmpty())
    val banner = vm.uiState.value.statusBanner
    assertNotNull(banner)
    assertNeutralFriendlyTone(banner!!)
  }

  // Acceptance Test 6: The user can exercise without setting a target.
  @Test
  fun at06_exerciseWithoutSettingAnyTarget() = runTest(testDispatcher) {
    val (_, vm) = createStack()
    assertTrue(vm.uiState.value.snapshot.goals.isEmpty())
    vm.setGoalsEnabled(false)
    vm.startTreadmillSession(fiveMinStarter = false)
    assertNotNull(vm.uiState.value.activeSession)
    assertFalse(vm.uiState.value.activeSession!!.fiveMinStarterActive)
    advanceTimeBy(180_500L)
    runCurrent()
    vm.saveActiveSession()
    runCurrent()

    assertEquals(1, vm.uiState.value.snapshot.sessions.size)
    assertEquals(180L, vm.uiState.value.snapshot.sessions.first().durationSeconds)
  }

  // Acceptance Test 7: Prolonged inactivity preserves all history and produces a normal friendly greeting.
  @Test
  fun at07_prolongedInactivityPreservesProgressAndFriendlyGreeting() = runTest(testDispatcher) {
    val (storage, vm) = createStack()
    vm.logQuickWalk(durationSeconds = 900L, speedKmh = 4.5, inclinePercent = 1.0)
    runCurrent()
    val progressBefore = vm.uiState.value.snapshot.progress

    // 45 days of complete inactivity
    fakeNowMs += 45L * 86_400_000L
    val repoLater = WorkupRepository(storage, clock = { fakeNowMs })
    val progressAfter = repoLater.snapshot.value.progress
    assertEquals(progressBefore.totalWalkingSeconds, progressAfter.totalWalkingSeconds)
    assertEquals(progressBefore.walkingSessionCount, progressAfter.walkingSessionCount)

    val greeting = AutonomyEngine.greetingForAppOpen(fakeNowMs)
    assertNeutralFriendlyTone(greeting)
    assertTrue(WorkupCopy.appOpenGreetings.contains(greeting))
  }

  // Acceptance Test 8: No notification is generated unless explicitly enabled by the user.
  @Test
  fun at08_noNotificationUnlessExplicitlyEnabledAndNoEscalation() {
    val defaultSettings = NotificationSettings()
    assertFalse(defaultSettings.enabled)
    for (kind in NotificationKind.entries) {
      assertFalse(AutonomyEngine.canEmitNotification(defaultSettings, kind, fakeNowMs))
    }

    // Even if individual type is toggled while master switch is OFF -> still false
    val masterOff = defaultSettings.copy(enabled = false, walkCheckInEnabled = true)
    assertFalse(AutonomyEngine.canEmitNotification(masterOff, NotificationKind.WALK_CHECK_IN, fakeNowMs))

    // Explicitly enabled on all days -> allowed once, NEVER repeated on the same day if ignored!
    val enabledAllDays = NotificationSettings(
      enabled = true,
      walkCheckInEnabled = true,
      selectedDaysOfWeek = listOf(1, 2, 3, 4, 5, 6, 7),
      lastSentDateKey = null,
    )
    assertTrue(AutonomyEngine.canEmitNotification(enabledAllDays, NotificationKind.WALK_CHECK_IN, fakeNowMs))

    val todayKey = java.time.Instant.ofEpochMilli(fakeNowMs)
      .atZone(java.time.ZoneId.systemDefault())
      .toLocalDate()
      .toString()
    val alreadySentToday = enabledAllDays.copy(lastSentDateKey = todayKey)
    assertFalse(AutonomyEngine.canEmitNotification(alreadySentToday, NotificationKind.WALK_CHECK_IN, fakeNowMs))

    // Verify all notification copy is strictly neutral
    NotificationKind.entries.forEach { kind ->
      assertNeutralFriendlyTone(AutonomyEngine.neutralNotificationCopy(kind))
    }
  }

  // Acceptance Test 9: No streak or inactivity penalty exists anywhere in the application.
  @Test
  fun at09_noStreakOrInactivityPenaltyInCopyOrProgress() {
    for (line in WorkupCopy.allUserFacingStrings()) {
      assertNeutralFriendlyTone(line)
    }
    val empty = ProgressCalculator.computeCumulativeProgress(emptyList(), nowEpochMs = fakeNowMs)
    assertEquals(0L, empty.totalWalkingSeconds)
    assertEquals(0, empty.walkingSessionCount)
    assertEquals(0, empty.resistanceSessionCount)
  }

  // Acceptance Test 10: Rest is presented and treated as an acceptable valid choice.
  @Test
  fun at10_restIsValidChoiceAndNeverPenalisesProgress() = runTest(testDispatcher) {
    val (_, vm) = createStack()
    vm.logQuickWalk(durationSeconds = 300L, speedKmh = 4.5, inclinePercent = 0.0)
    runCurrent()
    val walkSecBefore = vm.uiState.value.snapshot.progress.totalWalkingSeconds

    vm.chooseRest("Relaxing afternoon")
    runCurrent()

    val snap = vm.uiState.value.snapshot
    assertEquals(1, snap.progress.restEntryCount)
    assertEquals(walkSecBefore, snap.progress.totalWalkingSeconds)
    val banner = vm.uiState.value.statusBanner
    assertNotNull(banner)
    assertNeutralFriendlyTone(banner!!)
  }

  // Acceptance Test 11: Workout suggestions can always be dismissed and stop suggesting that activity in current interaction.
  @Test
  fun at11_workoutSuggestionsCanBeDismissedAndStopReappearingInSession() = runTest(testDispatcher) {
    val (_, vm) = createStack()
    val first = vm.uiState.value.currentSuggestion
    assertNotNull(first)
    val firstType = first!!.activityType

    vm.dismissCurrentSuggestion()
    runCurrent()
    val second = vm.uiState.value.currentSuggestion
    assertNotEquals(firstType, second?.activityType)

    while (vm.uiState.value.currentSuggestion != null) {
      vm.dismissCurrentSuggestion()
    }
    assertNull(vm.uiState.value.currentSuggestion)
  }

  // Acceptance Test 12: Historical workout data remains intact when goals and schedules/routines are changed.
  @Test
  fun at12_historicalDataIntactWhenGoalsAndRoutinesChanged() = runTest(testDispatcher) {
    val (_, vm) = createStack()
    vm.logQuickWalk(durationSeconds = 600L, speedKmh = 5.0, inclinePercent = 1.5)
    runCurrent()

    val goal = FlexibleGoal(
      id = "g1",
      title = "Walk range",
      metric = GoalMetric.WALK_MINUTES,
      minTarget = 10.0,
      maxTarget = 30.0,
    )
    vm.saveGoal(goal)
    vm.saveGoal(goal.copy(minTarget = 30.0, maxTarget = 90.0))
    vm.togglePauseGoal(goal.id)
    vm.deleteGoal(goal.id)
    vm.setGoalsEnabled(false)

    val newRoutine = WorkoutRoutine("r_tmp", "Temp Routine", ResistanceSplit.FULL_BODY, listOf("ex_goblet_squat"))
    vm.saveRoutine(newRoutine)
    vm.deleteRoutine(newRoutine.id)
    runCurrent()

    val snap = vm.uiState.value.snapshot
    assertEquals(1, snap.sessions.size)
    assertEquals(600L, snap.progress.totalWalkingSeconds)
    assertEquals(1, snap.progress.walkingSessionCount)
  }

  // Acceptance Test 13: The user can disable all animations.
  @Test
  fun at13_userCanDisableAllAnimations() = runTest(testDispatcher) {
    val (_, vm) = createStack()
    assertTrue(vm.uiState.value.snapshot.preferences.animationsEnabled)

    vm.setAnimationsEnabled(false)
    runCurrent()

    val prefs = vm.uiState.value.snapshot.preferences
    assertFalse(prefs.animationsEnabled)
    assertNull(vm.uiState.value.cutIn)
  }

  // Acceptance Test 14: The application does not automatically increase training intensity.
  @Test
  fun at14_doesNotAutomaticallyIncreaseTrainingIntensity() = runTest(testDispatcher) {
    val (_, vm) = createStack()
    val goblet = vm.uiState.value.snapshot.exercises.first { it.id == "ex_goblet_squat" }

    vm.startResistanceSession(ResistanceSplit.LOWER_BODY)
    vm.addExerciseToActiveSession(goblet)
    vm.updateActiveSet(exerciseIndex = 0, setIndex = 0, reps = 10, weightKg = 12.5)
    // Adding a second set copies 12.5 kg x 10 reps, NEVER increases it
    vm.addSetToActiveExercise(0)
    val addedSet = vm.uiState.value.activeSession!!.exerciseLogs.first().sets[1]
    assertEquals(10, addedSet.reps)
    assertEquals(12.5, addedSet.weightKg, 0.001)

    vm.saveActiveSession()
    runCurrent()

    // Starting set in a future session stays at 12.5 kg x 10 reps
    val updatedGoblet = vm.uiState.value.snapshot.exercises.first { it.id == "ex_goblet_squat" }
    val nextDefault = AutonomyEngine.startingSetForExercise(updatedGoblet)
    assertEquals(10, nextDefault.reps)
    assertEquals(12.5, nextDefault.weightKg, 0.001)
  }

  // Acceptance Test 15: Closing/reopening after saving preserves saved sessions intact.
  @Test
  fun at15_closingAfterSavingNeverLosesSavedSession() = runTest(testDispatcher) {
    val (storage, vm1) = createStack()
    vm1.logQuickWalk(durationSeconds = 420L, speedKmh = 4.6, inclinePercent = 1.0, notes = "Evening stroll")
    runCurrent()

    val repo2 = WorkupRepository(storage, clock = { fakeNowMs + 30_000L })
    val vm2 = WorkupViewModel(repo2, clock = { fakeNowMs + 30_000L })
    runCurrent()

    assertEquals(1, vm2.uiState.value.snapshot.sessions.size)
    assertEquals(420L, vm2.uiState.value.snapshot.sessions.first().durationSeconds)
    assertEquals("Evening stroll", vm2.uiState.value.snapshot.sessions.first().notes)
  }

  // Extra verification: Privacy export & complete local wipe
  @Test
  fun privacyExportAndCompleteDeletionWorkCleanly() = runTest(testDispatcher) {
    val (_, vm) = createStack()
    vm.logQuickWalk(durationSeconds = 300L, speedKmh = 4.2, inclinePercent = 0.0)
    vm.saveGoal(FlexibleGoal("g_exp", "Test range", GoalMetric.WALK_MINUTES, minTarget = 10.0, maxTarget = 30.0))
    runCurrent()

    val json = vm.exportJson()
    val csv = vm.exportCsv()
    assertTrue(json.contains("TREADMILL_WALK"))
    assertTrue(json.contains("Test range"))
    assertTrue(csv.contains("TREADMILL_WALK"))

    vm.deleteAllData()
    runCurrent()
    assertTrue(vm.uiState.value.snapshot.sessions.isEmpty())
    assertTrue(vm.uiState.value.snapshot.goals.isEmpty())
  }

  // Extra verification: Recovery guidance after demanding lifting does not prescribe heavy back-to-back lifting
  @Test
  fun recoveryGuidanceAndSuggestionRespectRecentLifting() {
    val storage = InMemoryWorkupStorage()
    val liftSession = WorkoutSession(
      id = "lift_1",
      activityType = ActivityType.WEIGHT_TRAINING,
      startedAtEpochMs = fakeNowMs - 3_600_000L,
      endedAtEpochMs = fakeNowMs - 1_800_000L,
      durationSeconds = 1800L,
      resistanceDetails = ResistanceDetails(
        split = ResistanceSplit.LOWER_BODY,
        exercises = listOf(
          ExerciseLogEntry(
            exerciseId = "ex_goblet_squat",
            exerciseName = "Goblet Squat",
            muscleGroups = listOf(MuscleGroup.QUADS_GLUTES),
            sets = listOf(ResistanceSet(10, 20.0)),
          ),
        ),
      ),
    )
    storage.insertSession(liftSession)
    val repo = WorkupRepository(storage, clock = { fakeNowMs })
    val note = repo.snapshot.value.recoveryNote
    assertNotNull(note)
    assertTrue(MuscleGroup.QUADS_GLUTES in note!!.recentMuscleGroups)

    val suggestion = AutonomyEngine.optionalSuggestion(
      sessions = repo.snapshot.value.sessions,
      preferences = repo.snapshot.value.preferences,
      dismissedInCurrentInteraction = emptySet(),
      nowEpochMs = fakeNowMs,
    )
    assertNotNull(suggestion)
    assertNotEquals(ActivityType.WEIGHT_TRAINING, suggestion!!.activityType)
  }

  // Extra verification: Sub-scene stack pushes, pops, and resets cleanly on tab change or session start
  @Test
  fun nestedSubSceneNavigationPushesPopsAndResetsCleanly() = runTest(testDispatcher) {
    val (_, vm) = createStack()
    assertTrue(vm.uiState.value.subSceneStack.isEmpty())

    vm.selectTab(WorkupTab.PROGRESS)
    vm.pushSubScene(WorkupSubScene.Workouts)
    vm.pushSubScene(WorkupSubScene.RoutineBuilder(null))
    assertEquals(2, vm.uiState.value.subSceneStack.size)
    assertEquals(WorkupSubScene.RoutineBuilder(null), vm.uiState.value.currentSubScene)

    vm.popSubScene()
    assertEquals(WorkupSubScene.Workouts, vm.uiState.value.currentSubScene)

    // Starting a resistance session clears any open sub-scene stack cleanly
    vm.startResistanceSession(ResistanceSplit.OPEN)
    assertTrue(vm.uiState.value.subSceneStack.isEmpty())
    vm.abandonActiveSession(false)

    // Disabling goals while inside GoalEditor returns cleanly to Home with empty stack
    vm.selectTab(WorkupTab.GOALS)
    vm.pushSubScene(WorkupSubScene.GoalEditor(null))
    vm.setGoalsEnabled(false)
    assertEquals(WorkupTab.HOME, vm.uiState.value.currentTab)
    assertTrue(vm.uiState.value.subSceneStack.isEmpty())
  }

  // Extra verification: Expanded 30-exercise catalog has difficulty ratings, verified YouTube Shorts, and visual telemetry data
  @Test
  fun exerciseCatalogDifficultyRatingsTutorialsAndVisualTelemetryWork() = runTest(testDispatcher) {
    val builtins = DefaultExercises.builtinExercises
    assertTrue("Expected at least 25 built-in exercises", builtins.size >= 25)
    assertEquals(ExerciseDifficulty.entries.toSet(), builtins.map { it.difficulty }.toSet())
    val urls = builtins.map { it.resolvedTutorialUrl() }
    assertTrue(urls.all { it.startsWith("https://www.youtube.com/shorts/") })
    assertEquals("Every built-in exercise should have its own distinct tutorial video", urls.size, urls.toSet().size)

    val (_, vm) = createStack()
    vm.addCustomExercise("Kettlebell Swing", listOf(MuscleGroup.HAMSTRINGS_CALVES, MuscleGroup.CORE), ExerciseDifficulty.INTERMEDIATE)
    runCurrent()
    val custom = vm.uiState.value.snapshot.exercises.first { it.name == "Kettlebell Swing" }
    assertEquals(ExerciseDifficulty.INTERMEDIATE, custom.difficulty)
    assertTrue(custom.resolvedTutorialUrl().startsWith("https://www.youtube.com/results?search_query="))

    // Log a walk + a lift and verify muscleGroupSets & recentPulsePoints populate cleanly for visualizations
    vm.logQuickWalk(durationSeconds = 600L, speedKmh = 4.8, inclinePercent = 1.0)
    val squat = vm.uiState.value.snapshot.exercises.first { it.id == "ex_goblet_squat" }
    vm.startResistanceSession(ResistanceSplit.LOWER_BODY)
    vm.addExerciseToActiveSession(squat)
    vm.addSetToActiveExercise(0)
    advanceTimeBy(180_500L)
    runCurrent()
    vm.saveActiveSession()
    runCurrent()

    val prog = vm.uiState.value.snapshot.progress
    assertEquals(2, prog.muscleGroupSets[MuscleGroup.QUADS_GLUTES])
    assertEquals(2, prog.recentPulsePoints.size)
    assertTrue(prog.weeklyBuckets.last().walkMinutes >= 10)
    assertTrue(prog.weeklyBuckets.last().resistanceMinutes >= 3)
  }

  // Regression test #1: Wall-clock timer catches up accurately across screen lock / Doze / process restart
  @Test
  fun liveTimerCatchesUpViaWallClockAcrossScreenLockAndRestart() = runTest(testDispatcher) {
    val (storage, vm1) = createStack()
    vm1.startTreadmillSession(fiveMinStarter = false)
    runCurrent()

    // Simulate phone locked in pocket for 20 minutes without coroutine ticks firing
    fakeNowMs += 20L * 60_000L
    vm1.onAppForegrounded()
    runCurrent()

    val synced = vm1.uiState.value.activeSession!!
    assertEquals(1200L, synced.elapsedSeconds)
    assertEquals(1.5, synced.distanceKm, 0.02) // 4.5 km/h * 20 min = 1.5 km

    // Simulate process death (cancels vm1's scope without clearing persisted draft) & relaunch 5 minutes later
    vm1.viewModelScope.cancel()
    fakeNowMs += 5L * 60_000L
    val repo2 = WorkupRepository(storage, clock = { fakeNowMs })
    val vm2 = WorkupViewModel(repo2, clock = { fakeNowMs })
    runCurrent()
    assertEquals(1500L, vm2.uiState.value.activeSession!!.elapsedSeconds)
    vm2.saveActiveSession()
    runCurrent()
    assertEquals(1500L, vm2.uiState.value.snapshot.sessions.first().durationSeconds)
  }

  // Regression test #2: Changing treadmill speed near the end never inflates earlier slow walking distance
  @Test
  fun treadmillSpeedIncreaseDoesNotInflateSavedDistance() = runTest(testDispatcher) {
    val (_, vm) = createStack()
    vm.startTreadmillSession(fiveMinStarter = false)
    vm.updateTreadmillSettings(speedKmh = 3.0)
    // Walk 30 minutes at 3.0 km/h -> 1.50 km
    fakeNowMs += 30L * 60_000L
    // Bump speed to 6.0 km/h for the last 2 minutes -> +0.20 km = 1.70 km actual (NOT 6.0 * 32/60 = 3.20 km!)
    vm.updateTreadmillSettings(speedKmh = 6.0)
    fakeNowMs += 2L * 60_000L
    vm.saveActiveSession()
    runCurrent()

    val saved = vm.uiState.value.snapshot.sessions.first()
    assertEquals(1920L, saved.durationSeconds)
    assertEquals(1.70, saved.treadmillDetails!!.distanceKm, 0.03)
  }

  // Regression test #4: Miles goal evaluation converts canonical km targets cleanly & normalizes min > max
  @Test
  fun milesGoalReferenceConvertsUnitsAndNormalizesInvertedRange() {
    val walk = WorkoutSession(
      id = "w_mi",
      activityType = ActivityType.TREADMILL_WALK,
      startedAtEpochMs = fakeNowMs - 1_800_000L,
      endedAtEpochMs = fakeNowMs,
      durationSeconds = 1800L,
      treadmillDetails = com.workup.app.domain.TreadmillDetails(speedKmh = 5.0, distanceKm = 5.0),
    )
    // Canonical 10 km goal with inverted min/max
    val goal = FlexibleGoal(
      id = "g_mi",
      title = "Distance ref",
      metric = GoalMetric.WALK_DISTANCE_KM,
      minTarget = 10.0,
      maxTarget = 5.0,
    )
    val refMi = ProgressCalculator.evaluateGoalReference(
      goal = goal,
      sessions = listOf(walk),
      distanceUnit = DistanceUnit.MI,
      nowEpochMs = fakeNowMs,
    )
    assertTrue(refMi.displaySummary.contains("mi"))
    assertEquals(0.5f, refMi.gaugeFraction, 0.02f) // 5 km / 10 km == 3.1 mi / 6.2 mi == 0.5
  }

  // Regression test #5: Notification scheduler rotates across enabled types & schedules next future day
  @Test
  fun notificationSchedulerRotatesKindsAndAdvancesToTomorrow() {
    val settings = NotificationSettings(
      enabled = true,
      walkCheckInEnabled = true,
      mobilityCheckInEnabled = true,
      quietCheckInEnabled = true,
      preferredHour = 9,
      preferredMinute = 0,
      selectedDaysOfWeek = listOf(1, 2, 3, 4, 5, 6, 7),
    )
    val seen = (1..3).map { day ->
      GentleNotificationScheduler.chooseNotificationKind(settings, LocalDate.of(2026, 6, day))
    }.toSet()
    assertEquals(NotificationKind.entries.toSet(), seen)

    val now = ZonedDateTime.of(2026, 6, 1, 9, 0, 0, 0, ZoneId.of("UTC"))
    val tomorrowSlot = GentleNotificationScheduler.computeNextSlot(settings, now, startTomorrow = true)
    assertEquals(LocalDate.of(2026, 6, 2), tomorrowSlot.toLocalDate())
  }

  // Regression tests #7 & #8: Sub-minute sessions stay visible & orbital ring never drops a non-zero modality
  @Test
  fun subMinuteSessionsAndRingAllocationStayVisible() {
    val shortWalk = WorkoutSession(
      id = "short_40s",
      activityType = ActivityType.TREADMILL_WALK,
      startedAtEpochMs = fakeNowMs - 40_000L,
      endedAtEpochMs = fakeNowMs,
      durationSeconds = 40L,
      treadmillDetails = com.workup.app.domain.TreadmillDetails(speedKmh = 4.0, distanceKm = 0.044),
    )
    val prog = ProgressCalculator.computeCumulativeProgress(listOf(shortWalk), nowEpochMs = fakeNowMs)
    assertEquals(40L, prog.weeklyBuckets.last().totalMovementSeconds)
    assertEquals("40s", ProgressCalculator.formatCompactChartDuration(prog.weeklyBuckets.last().totalMovementSeconds))
    assertEquals(40L, prog.recentPulsePoints.last().durationSeconds)

    val (w, l, f) = allocateRingSegments(walk = 50, lift = 50, flow = 1, totalSegs = 24)
    assertEquals(24, w + l + f)
    assertTrue("Small non-zero modality must keep at least 1 ring segment", f >= 1)
  }

  // Regression tests #12, #16, #18, #19: JSON import restore, History delete Undo, custom auto-add, rest timer
  @Test
  fun jsonImportUndoDeleteCustomAutoAddAndRestTimerWork() = runTest(testDispatcher) {
    val (_, vm) = createStack()
    vm.logQuickWalk(durationSeconds = 300L, speedKmh = 4.5, inclinePercent = 1.0, notes = "Backup test")
    vm.saveGoal(FlexibleGoal("g_imp", "Import Goal", GoalMetric.WALK_SESSIONS, minTarget = 2.0))
    runCurrent()

    val exported = vm.exportJson()

    // Delete & Undo restores session cleanly
    val sessionId = vm.uiState.value.snapshot.sessions.first().id
    vm.deleteSession(sessionId)
    runCurrent()
    assertTrue(vm.uiState.value.snapshot.sessions.isEmpty())
    assertTrue(vm.uiState.value.bannerCanUndoDelete)
    vm.undoLastDeletedSession()
    runCurrent()
    assertEquals(1, vm.uiState.value.snapshot.sessions.size)

    // Wipe then restore from JSON backup
    vm.deleteAllData()
    runCurrent()
    assertTrue(vm.uiState.value.snapshot.sessions.isEmpty())
    assertTrue(vm.importJson(exported, replaceExisting = false))
    runCurrent()
    assertEquals(1, vm.uiState.value.snapshot.sessions.size)
    assertEquals(1, vm.uiState.value.snapshot.goals.size)
    assertEquals("Backup test", vm.uiState.value.snapshot.sessions.first().notes)

    // Custom exercise mid-workout auto-adds to active lift + optional rest stopwatch ticks cleanly
    vm.startResistanceSession(ResistanceSplit.OPEN)
    vm.addCustomExercise("Landmine Press", listOf(MuscleGroup.SHOULDERS), ExerciseDifficulty.INTERMEDIATE, alsoAddToActiveSession = true)
    assertEquals("Landmine Press", vm.uiState.value.activeSession!!.exerciseLogs.first().exerciseName)
    vm.toggleRestTimer()
    advanceTimeBy(5_500L)
    runCurrent()
    assertTrue(vm.uiState.value.restTimerSeconds >= 5L)
    vm.resetRestTimer()
    assertEquals(0L, vm.uiState.value.restTimerSeconds)
    vm.abandonActiveSession(false)
  }
}
