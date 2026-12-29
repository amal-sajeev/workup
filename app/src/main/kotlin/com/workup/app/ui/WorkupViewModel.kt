package com.workup.app.ui

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.workup.app.data.WorkupRepository
import com.workup.app.data.WorkupSnapshot
import com.workup.app.domain.ActiveSessionDraft
import com.workup.app.domain.ActivityType
import com.workup.app.domain.AppThemeStyle
import com.workup.app.domain.AutonomyEngine
import com.workup.app.domain.DistanceUnit
import com.workup.app.domain.ExerciseDefinition
import com.workup.app.domain.ExerciseDifficulty
import com.workup.app.domain.ExerciseLogEntry
import com.workup.app.domain.FlexibleGoal
import com.workup.app.domain.MobilityDetails
import com.workup.app.domain.MuscleGroup
import com.workup.app.domain.NotificationSettings
import com.workup.app.domain.ProgressCalculator
import com.workup.app.domain.ResistanceDetails
import com.workup.app.domain.ResistanceSet
import com.workup.app.domain.ResistanceSplit
import com.workup.app.domain.TreadmillDetails
import com.workup.app.domain.TreadmillIntensity
import com.workup.app.domain.WeightUnit
import com.workup.app.domain.WorkoutRoutine
import com.workup.app.domain.WorkoutSession
import com.workup.app.domain.WorkoutSuggestion
import com.workup.app.domain.WorkupCopy
import com.workup.app.notifications.GentleNotificationScheduler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

enum class WorkupTab(val num: String, val code: String, val label: String) {
  HOME("01", "MOVE", "Start"),
  PROGRESS("02", "LOG", "History"),
  GOALS("03", "GOALS", "Flex"),
  SETTINGS("04", "SETUP", "Prefs"),
}

@Immutable
sealed interface WorkupSubScene {
  data object LogWalk : WorkupSubScene
  data object WeightStart : WorkupSubScene
  data object Workouts : WorkupSubScene
  data class RoutineBuilder(val routineId: String? = null) : WorkupSubScene
  data object ExerciseLibrary : WorkupSubScene
  data object CustomExercise : WorkupSubScene
  data object History : WorkupSubScene
  data object Records : WorkupSubScene
  data class GoalEditor(val goalId: String? = null) : WorkupSubScene
  data object Preferences : WorkupSubScene
  data object Notifications : WorkupSubScene
  data object PrivacyData : WorkupSubScene
}

@Immutable
data class CutInBannerState(
  val id: Long,
  val num: String,
  val title: String,
  val tag: String,
)

@Immutable
data class WorkupUiState(
  val snapshot: WorkupSnapshot = WorkupSnapshot(),
  val currentTab: WorkupTab = WorkupTab.HOME,
  val subSceneStack: List<WorkupSubScene> = emptyList(),
  val greeting: String = AutonomyEngine.greetingForAppOpen(),
  val decideLaterActive: Boolean = false,
  val dismissedSuggestions: Set<ActivityType> = emptySet(),
  val activeSession: ActiveSessionDraft? = null,
  val showKeepGoingCue: Boolean = false,
  val showSafetySheet: Boolean = false,
  val restTimerRunning: Boolean = false,
  val restTimerSeconds: Long = 0L,
  val statusBanner: String? = null,
  val bannerCanUndoDelete: Boolean = false,
  val cutIn: CutInBannerState? = null,
) {
  val currentSubScene: WorkupSubScene?
    get() = subSceneStack.lastOrNull()

  val currentSuggestion: WorkoutSuggestion?
    get() = AutonomyEngine.optionalSuggestion(
      sessions = snapshot.sessions,
      preferences = snapshot.preferences,
      dismissedInCurrentInteraction = dismissedSuggestions,
      nowEpochMs = if (snapshot.evaluatedAtEpochMs > 0L) snapshot.evaluatedAtEpochMs else System.currentTimeMillis(),
    )
}

class WorkupViewModel(
  private val repository: WorkupRepository,
  private val onSyncNotifications: (NotificationSettings) -> Unit = {},
  private val clock: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

  private val _uiState = MutableStateFlow(
    WorkupUiState(
      snapshot = repository.snapshot.value,
      greeting = AutonomyEngine.greetingForAppOpen(clock()),
      activeSession = restoreDraftWithWallClock(repository.snapshot.value.activeDraft, clock()),
    ),
  )
  val uiState: StateFlow<WorkupUiState> = _uiState.asStateFlow()

  private var tickerJob: Job? = null
  private var cutInJob: Job? = null
  private var bannerJob: Job? = null
  private var notesSaveJob: Job? = null
  private var lastDeletedSession: WorkoutSession? = null
  private var lastForegroundDate: LocalDate = localDateFor(clock())
  private var interactionSeed = 1
  private var cutInSeq = 0L

  init {
    viewModelScope.launch {
      repository.snapshot.collect { snap ->
        _uiState.update { it.copy(snapshot = snap) }
      }
    }
    val restored = _uiState.value.activeSession
    if (restored != null) {
      if (restored != repository.snapshot.value.activeDraft) {
        repository.saveActiveDraft(restored)
      }
      if (restored.isRunning) {
        startSessionTicker()
      }
    }
  }

  private fun localDateFor(epochMs: Long): LocalDate =
    Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()

  private fun restoreDraftWithWallClock(draft: ActiveSessionDraft?, nowMs: Long): ActiveSessionDraft? {
    if (draft == null) return null
    val normalized = if (draft.accumulatedElapsedMs == 0L && draft.elapsedSeconds > 0L) {
      draft.copy(
        accumulatedElapsedMs = draft.elapsedSeconds * 1000L,
        lastSyncWallMs = if (draft.lastSyncWallMs > 0L) draft.lastSyncWallMs else nowMs,
      )
    } else {
      draft
    }
    return if (normalized.isRunning) {
      flushRunningDraft(normalized, nowMs, fallbackStepMs = 0L)
    } else {
      normalized
    }
  }

  /**
   * Advances a running draft accurately using real wall-clock deltas (so screen lock / Doze /
   * process death never stall or drift the timer), while falling back cleanly to [fallbackStepMs]
   * when deterministic tests drive virtual coroutine time against a fixed clock.
   */
  private fun flushRunningDraft(
    draft: ActiveSessionDraft,
    nowMs: Long,
    fallbackStepMs: Long,
  ): ActiveSessionDraft {
    if (!draft.isRunning) return draft
    val baseWall = if (draft.lastSyncWallMs > 0L) draft.lastSyncWallMs else draft.startedAtEpochMs
    val rawWallDelta = (nowMs - baseWall).coerceAtLeast(0L)
    val stepMs = if (rawWallDelta > 0L) rawWallDelta else fallbackStepMs
    if (stepMs <= 0L) return draft.copy(lastSyncWallMs = nowMs)

    val nextAccumMs = draft.accumulatedElapsedMs + stepMs
    val nextSec = nextAccumMs / 1000L
    val addedDistKm = if (draft.activityType == ActivityType.TREADMILL_WALK) {
      draft.speedKmh * (stepMs / 3_600_000.0)
    } else {
      0.0
    }
    val nextDist = draft.distanceKm + addedDistKm
    return draft.copy(
      accumulatedElapsedMs = nextAccumMs,
      elapsedSeconds = nextSec,
      lastSyncWallMs = nowMs,
      distanceKm = nextDist,
    )
  }

  /**
   * Called from Activity onResume so wall-clock timer catches up immediately after screen lock
   * and calendar-bound greeting/buckets stay fresh across midnight.
   */
  fun onAppForegrounded() {
    val now = clock()
    val today = localDateFor(now)
    if (today != lastForegroundDate) {
      lastForegroundDate = today
      repository.refreshForClock()
      _uiState.update { it.copy(greeting = AutonomyEngine.greetingForAppOpen(now)) }
    }
    val draft = _uiState.value.activeSession
    if (draft != null && draft.isRunning) {
      val synced = flushRunningDraft(draft, now, fallbackStepMs = 0L)
      val shouldCueNow = synced.fiveMinStarterActive && !synced.softCuePromptedOnce && synced.elapsedSeconds >= 300L
      val finalDraft = synced.copy(softCuePromptedOnce = synced.softCuePromptedOnce || shouldCueNow)
      _uiState.update {
        it.copy(
          activeSession = finalDraft,
          showKeepGoingCue = it.showKeepGoingCue || shouldCueNow,
        )
      }
      repository.saveActiveDraft(finalDraft)
      if (tickerJob?.isActive != true) {
        startSessionTicker()
      }
    }
  }

  fun selectTab(tab: WorkupTab) {
    val current = _uiState.value
    if (current.currentTab == tab && current.subSceneStack.isEmpty()) return
    val tabChanged = current.currentTab != tab
    _uiState.update { it.copy(currentTab = tab, subSceneStack = emptyList()) }
    if (tabChanged && current.snapshot.preferences.animationsEnabled) {
      triggerCutIn(tab.num, tab.code, tab.label.uppercase())
    }
  }

  fun pushSubScene(scene: WorkupSubScene) {
    _uiState.update { state ->
      if (state.subSceneStack.lastOrNull() == scene) state
      else state.copy(subSceneStack = state.subSceneStack + scene)
    }
  }

  fun popSubScene() {
    _uiState.update { state ->
      if (state.subSceneStack.isEmpty()) state
      else state.copy(subSceneStack = state.subSceneStack.dropLast(1))
    }
  }

  fun clearSubScenes() {
    _uiState.update { it.copy(subSceneStack = emptyList()) }
  }

  private fun triggerCutIn(num: String, title: String, tag: String) {
    if (!_uiState.value.snapshot.preferences.animationsEnabled) return
    val id = ++cutInSeq
    _uiState.update { it.copy(cutIn = CutInBannerState(id, num, title, tag)) }
    cutInJob?.cancel()
    cutInJob = viewModelScope.launch {
      delay(800L)
      _uiState.update { state ->
        if (state.cutIn?.id == id) state.copy(cutIn = null) else state
      }
    }
  }

  fun showStatusBanner(message: String, canUndoDelete: Boolean = false) {
    if (!canUndoDelete) {
      lastDeletedSession = null
    }
    _uiState.update { it.copy(statusBanner = message, bannerCanUndoDelete = canUndoDelete) }
    bannerJob?.cancel()
    bannerJob = viewModelScope.launch {
      delay(if (canUndoDelete) 5500L else 3600L)
      _uiState.update { state ->
        if (state.statusBanner == message) {
          if (canUndoDelete) lastDeletedSession = null
          state.copy(statusBanner = null, bannerCanUndoDelete = false)
        } else {
          state
        }
      }
    }
  }

  fun dismissStatusBanner() {
    bannerJob?.cancel()
    lastDeletedSession = null
    _uiState.update { it.copy(statusBanner = null, bannerCanUndoDelete = false) }
  }

  // ---- Starting & Running Sessions ----

  fun startTreadmillSession(
    fiveMinStarter: Boolean = false,
    intensity: TreadmillIntensity = TreadmillIntensity.OPEN,
  ) {
    val prefs = _uiState.value.snapshot.preferences
    val speed = when (intensity) {
      TreadmillIntensity.OPEN, TreadmillIntensity.CUSTOM -> prefs.preferredTreadmillSpeedKmh
      else -> intensity.defaultSpeedKmh
    }
    val incline = when (intensity) {
      TreadmillIntensity.OPEN, TreadmillIntensity.CUSTOM -> prefs.preferredTreadmillInclinePercent
      else -> intensity.defaultInclinePercent
    }
    val now = clock()
    val draft = ActiveSessionDraft(
      activityType = ActivityType.TREADMILL_WALK,
      startedAtEpochMs = now,
      elapsedSeconds = 0L,
      accumulatedElapsedMs = 0L,
      lastSyncWallMs = now,
      isRunning = true,
      trackingMinimal = prefs.hideLiveMetricsByDefault,
      speedKmh = speed,
      inclinePercent = incline,
      distanceKm = 0.0,
      intensity = intensity,
      fiveMinStarterActive = fiveMinStarter,
      softCuePromptedOnce = false,
    )
    beginActiveDraft(
      draft = draft,
      cutInTitle = if (fiveMinStarter) "5 MIN WALK" else "WALK",
      cutInTag = "AT YOUR PACE",
    )
  }

  fun startResistanceSession(
    split: ResistanceSplit = ResistanceSplit.OPEN,
    routineId: String? = null,
  ) {
    val snap = _uiState.value.snapshot
    val prefs = snap.preferences
    val routine = routineId?.let { id -> snap.routines.find { it.id == id } }
    val exerciseMap = snap.exercises.associateBy { it.id }

    val initialExercises: List<ExerciseLogEntry> = if (routine != null) {
      routine.exerciseIds.mapNotNull { exId ->
        exerciseMap[exId]?.let { def ->
          ExerciseLogEntry(
            exerciseId = def.id,
            exerciseName = def.name,
            muscleGroups = def.muscleGroups,
            sets = listOf(AutonomyEngine.startingSetForExercise(def)),
          )
        }
      }
    } else {
      emptyList()
    }

    val now = clock()
    val draft = ActiveSessionDraft(
      activityType = ActivityType.WEIGHT_TRAINING,
      startedAtEpochMs = now,
      elapsedSeconds = 0L,
      accumulatedElapsedMs = 0L,
      lastSyncWallMs = now,
      isRunning = true,
      trackingMinimal = prefs.hideLiveMetricsByDefault,
      resistanceSplit = routine?.split ?: split,
      routineId = routine?.id,
      routineName = routine?.name,
      exerciseLogs = initialExercises,
    )
    beginActiveDraft(
      draft = draft,
      cutInTitle = "LIFT",
      cutInTag = (routine?.name ?: split.label).uppercase(),
    )
  }

  fun startMobilitySession() {
    val prefs = _uiState.value.snapshot.preferences
    val now = clock()
    val draft = ActiveSessionDraft(
      activityType = ActivityType.MOBILITY_STRETCHING,
      startedAtEpochMs = now,
      elapsedSeconds = 0L,
      accumulatedElapsedMs = 0L,
      lastSyncWallMs = now,
      isRunning = true,
      trackingMinimal = prefs.hideLiveMetricsByDefault,
    )
    beginActiveDraft(
      draft = draft,
      cutInTitle = "MOBILITY",
      cutInTag = "EASY FLOW",
    )
  }

  private fun beginActiveDraft(draft: ActiveSessionDraft, cutInTitle: String, cutInTag: String) {
    repository.saveActiveDraft(draft)
    _uiState.update {
      it.copy(
        activeSession = draft,
        subSceneStack = emptyList(),
        decideLaterActive = false,
        showKeepGoingCue = false,
        showSafetySheet = false,
        restTimerRunning = false,
        restTimerSeconds = 0L,
      )
    }
    triggerCutIn("GO", cutInTitle, cutInTag)
    startSessionTicker()
  }

  private fun startSessionTicker() {
    tickerJob?.cancel()
    tickerJob = viewModelScope.launch {
      var tickCount = 0L
      while (isActive) {
        delay(1000L)
        tickCount++
        val state = _uiState.value
        val draft = state.activeSession ?: break
        val now = clock()

        val nextRestSec = if (state.restTimerRunning) state.restTimerSeconds + 1L else state.restTimerSeconds

        if (!draft.isRunning) {
          if (state.restTimerRunning) {
            _uiState.update { it.copy(restTimerSeconds = nextRestSec) }
          }
          continue
        }

        val flushed = flushRunningDraft(draft, now, fallbackStepMs = 1000L)
        val shouldCueNow = flushed.fiveMinStarterActive && !flushed.softCuePromptedOnce && flushed.elapsedSeconds >= 300L
        val updated = flushed.copy(
          softCuePromptedOnce = flushed.softCuePromptedOnce || shouldCueNow,
        )
        _uiState.update { cur ->
          cur.copy(
            activeSession = updated,
            showKeepGoingCue = cur.showKeepGoingCue || shouldCueNow,
            restTimerSeconds = nextRestSec,
          )
        }
        if (tickCount % 10L == 0L || shouldCueNow) {
          repository.saveActiveDraft(updated)
        }
      }
    }
  }

  fun toggleRestTimer() {
    _uiState.update { state ->
      val nextRunning = !state.restTimerRunning
      state.copy(restTimerRunning = nextRunning)
    }
    if (_uiState.value.restTimerRunning && tickerJob?.isActive != true) {
      startSessionTicker()
    }
  }

  fun resetRestTimer() {
    _uiState.update { it.copy(restTimerRunning = false, restTimerSeconds = 0L) }
  }

  fun toggleSessionPaused() {
    val draft = _uiState.value.activeSession ?: return
    val now = clock()
    val updated = if (draft.isRunning) {
      flushRunningDraft(draft, now, fallbackStepMs = 0L).copy(isRunning = false)
    } else {
      draft.copy(isRunning = true, lastSyncWallMs = now)
    }
    _uiState.update { it.copy(activeSession = updated) }
    repository.saveActiveDraft(updated)
    if (updated.isRunning || _uiState.value.restTimerRunning) {
      startSessionTicker()
    } else {
      tickerJob?.cancel()
    }
  }

  fun toggleSessionMinimalTracking() {
    val draft = _uiState.value.activeSession ?: return
    val updated = draft.copy(trackingMinimal = !draft.trackingMinimal)
    _uiState.update { it.copy(activeSession = updated) }
    repository.saveActiveDraft(updated)
  }

  fun updateTreadmillSettings(
    speedKmh: Double? = null,
    inclinePercent: Double? = null,
    intensity: TreadmillIntensity? = null,
    distanceKm: Double? = null,
  ) {
    val rawDraft = _uiState.value.activeSession ?: return
    // Flush accrued distance at the PREVIOUS speed before applying the new speed!
    val draft = flushRunningDraft(rawDraft, clock(), fallbackStepMs = 0L)
    val nextIntensity = intensity ?: draft.intensity
    val nextSpeed = (speedKmh ?: draft.speedKmh).coerceIn(0.5, 20.0)
    val nextIncline = (inclinePercent ?: draft.inclinePercent).coerceIn(0.0, 20.0)
    val nextDistance = (distanceKm ?: draft.distanceKm).coerceAtLeast(0.0)
    val updated = draft.copy(
      speedKmh = nextSpeed,
      inclinePercent = nextIncline,
      intensity = nextIntensity,
      distanceKm = nextDistance,
    )
    _uiState.update { it.copy(activeSession = updated) }
    repository.saveActiveDraft(updated)
  }

  fun continueAfterFiveMinCue() {
    // Voluntarily extending — never prompts again for this session!
    _uiState.update { it.copy(showKeepGoingCue = false) }
  }

  fun addExerciseToActiveSession(definition: ExerciseDefinition) {
    val draft = _uiState.value.activeSession ?: return
    val newEntry = ExerciseLogEntry(
      exerciseId = definition.id,
      exerciseName = definition.name,
      muscleGroups = definition.muscleGroups,
      sets = listOf(AutonomyEngine.startingSetForExercise(definition)),
    )
    val updated = draft.copy(exerciseLogs = draft.exerciseLogs + newEntry)
    _uiState.update { it.copy(activeSession = updated) }
    repository.saveActiveDraft(updated)
  }

  fun removeExerciseFromActiveSession(index: Int) {
    val draft = _uiState.value.activeSession ?: return
    if (index !in draft.exerciseLogs.indices) return
    val updated = draft.copy(exerciseLogs = draft.exerciseLogs.filterIndexed { i, _ -> i != index })
    _uiState.update { it.copy(activeSession = updated) }
    repository.saveActiveDraft(updated)
  }

  fun addSetToActiveExercise(exerciseIndex: Int) {
    val draft = _uiState.value.activeSession ?: return
    if (exerciseIndex !in draft.exerciseLogs.indices) return
    val list = draft.exerciseLogs.toMutableList()
    val target = list[exerciseIndex]
    // Copy previous set values identically — NEVER automatically bump weight or reps!
    val nextSet = target.sets.lastOrNull()?.copy() ?: ResistanceSet(reps = 8, weightKg = 0.0)
    list[exerciseIndex] = target.copy(sets = target.sets + nextSet)
    val updated = draft.copy(exerciseLogs = list)
    _uiState.update { it.copy(activeSession = updated) }
    repository.saveActiveDraft(updated)
  }

  fun updateActiveSet(exerciseIndex: Int, setIndex: Int, reps: Int, weightKg: Double) {
    val draft = _uiState.value.activeSession ?: return
    if (exerciseIndex !in draft.exerciseLogs.indices) return
    val list = draft.exerciseLogs.toMutableList()
    val target = list[exerciseIndex]
    if (setIndex !in target.sets.indices) return
    val sets = target.sets.toMutableList()
    sets[setIndex] = ResistanceSet(reps = reps.coerceAtLeast(0), weightKg = weightKg.coerceAtLeast(0.0))
    list[exerciseIndex] = target.copy(sets = sets)
    val updated = draft.copy(exerciseLogs = list)
    _uiState.update { it.copy(activeSession = updated) }
    repository.saveActiveDraft(updated)
  }

  fun removeSetFromActiveExercise(exerciseIndex: Int, setIndex: Int) {
    val draft = _uiState.value.activeSession ?: return
    if (exerciseIndex !in draft.exerciseLogs.indices) return
    val list = draft.exerciseLogs.toMutableList()
    val target = list[exerciseIndex]
    if (setIndex !in target.sets.indices) return
    list[exerciseIndex] = target.copy(sets = target.sets.filterIndexed { i, _ -> i != setIndex })
    val updated = draft.copy(exerciseLogs = list)
    _uiState.update { it.copy(activeSession = updated) }
    repository.saveActiveDraft(updated)
  }

  fun toggleMobilityAreaInActiveSession(area: String) {
    val draft = _uiState.value.activeSession ?: return
    val next = if (area in draft.mobilityAreas) draft.mobilityAreas - area else draft.mobilityAreas + area
    val updated = draft.copy(mobilityAreas = next)
    _uiState.update { it.copy(activeSession = updated) }
    repository.saveActiveDraft(updated)
  }

  fun updateActiveSessionNotes(notes: String) {
    val draft = _uiState.value.activeSession ?: return
    val updated = draft.copy(notes = notes)
    _uiState.update { it.copy(activeSession = updated) }
    notesSaveJob?.cancel()
    notesSaveJob = viewModelScope.launch {
      delay(400L)
      _uiState.value.activeSession?.let { repository.saveActiveDraft(it) }
    }
  }

  fun openSafetyCheck() {
    val draft = _uiState.value.activeSession
    if (draft != null && draft.isRunning) {
      val paused = flushRunningDraft(draft, clock(), fallbackStepMs = 0L).copy(isRunning = false)
      repository.saveActiveDraft(paused)
      if (!_uiState.value.restTimerRunning) tickerJob?.cancel()
      _uiState.update { it.copy(activeSession = paused, showSafetySheet = true) }
    } else {
      _uiState.update { it.copy(showSafetySheet = true) }
    }
  }

  fun dismissSafetySheet() {
    _uiState.update { it.copy(showSafetySheet = false) }
  }

  /**
   * Saves the active session with whatever duration was actually performed (even 10 seconds or 2 minutes).
   * Never classifies a short session as a failure, and preserves exact segment-accumulated distance.
   */
  fun saveActiveSession(stoppedForDiscomfort: Boolean = false) {
    val rawDraft = _uiState.value.activeSession ?: return
    tickerJob?.cancel()
    notesSaveJob?.cancel()
    val now = clock()
    val draft = flushRunningDraft(rawDraft, now, fallbackStepMs = 0L)
    val actualDuration = draft.elapsedSeconds.coerceAtLeast(1L)
    val finalDistanceKm = if (draft.distanceKm > 0.0) {
      draft.distanceKm
    } else {
      ProgressCalculator.estimateDistanceKm(draft.speedKmh, actualDuration)
    }

    val session = WorkoutSession(
      id = UUID.randomUUID().toString(),
      activityType = draft.activityType,
      startedAtEpochMs = draft.startedAtEpochMs,
      endedAtEpochMs = now,
      durationSeconds = actualDuration,
      treadmillDetails = if (draft.activityType == ActivityType.TREADMILL_WALK) {
        TreadmillDetails(
          speedKmh = draft.speedKmh,
          inclinePercent = draft.inclinePercent,
          distanceKm = finalDistanceKm,
          intensity = draft.intensity,
          usedFiveMinStarter = draft.fiveMinStarterActive,
        )
      } else {
        null
      },
      resistanceDetails = if (draft.activityType == ActivityType.WEIGHT_TRAINING) {
        ResistanceDetails(
          split = draft.resistanceSplit,
          routineId = draft.routineId,
          routineName = draft.routineName,
          exercises = draft.exerciseLogs,
        )
      } else {
        null
      },
      mobilityDetails = if (draft.activityType == ActivityType.MOBILITY_STRETCHING) {
        MobilityDetails(focusAreas = draft.mobilityAreas)
      } else {
        null
      },
      trackingMinimal = draft.trackingMinimal,
      stoppedForDiscomfort = stoppedForDiscomfort,
      notes = draft.notes.trim(),
    )

    repository.saveSession(session)
    interactionSeed++
    val confirmOptions = WorkupCopy.sessionSavedConfirmations[session.activityType] ?: listOf("That session is saved.")
    val baseConfirm = if (stoppedForDiscomfort) {
      "Session saved. Good call listening to your body — take it easy."
    } else {
      confirmOptions[interactionSeed % confirmOptions.size]
    }

    _uiState.update {
      it.copy(
        activeSession = null,
        showKeepGoingCue = false,
        showSafetySheet = false,
        restTimerRunning = false,
        restTimerSeconds = 0L,
      )
    }
    showStatusBanner(baseConfirm)
  }

  /**
   * Abandon or switch away from an active session cleanly without justification or guilt.
   */
  fun abandonActiveSession(switchToRest: Boolean = false) {
    tickerJob?.cancel()
    notesSaveJob?.cancel()
    repository.saveActiveDraft(null)
    _uiState.update {
      it.copy(
        activeSession = null,
        showKeepGoingCue = false,
        showSafetySheet = false,
        restTimerRunning = false,
        restTimerSeconds = 0L,
      )
    }
    if (switchToRest) {
      chooseRest("Stopped early to rest and take care of my body.")
    } else {
      showStatusBanner("No problem. Pick something else or head out whenever.")
    }
  }

  /**
   * Quick manual walk entry for logging a walk already done (e.g., 2-minute walk).
   */
  fun logQuickWalk(
    durationSeconds: Long,
    speedKmh: Double,
    inclinePercent: Double,
    distanceKmOverride: Double? = null,
    notes: String = "",
  ) {
    val now = clock()
    val safeDur = durationSeconds.coerceAtLeast(1L)
    val dist = distanceKmOverride ?: ProgressCalculator.estimateDistanceKm(speedKmh, safeDur)
    val session = WorkoutSession(
      id = UUID.randomUUID().toString(),
      activityType = ActivityType.TREADMILL_WALK,
      startedAtEpochMs = now - safeDur * 1000L,
      endedAtEpochMs = now,
      durationSeconds = safeDur,
      treadmillDetails = TreadmillDetails(
        speedKmh = speedKmh,
        inclinePercent = inclinePercent,
        distanceKm = dist,
        intensity = TreadmillIntensity.CUSTOM,
      ),
      notes = notes.trim(),
    )
    repository.saveSession(session)
    interactionSeed++
    _uiState.update {
      it.copy(decideLaterActive = false)
    }
    showStatusBanner("Nice walk. That session is saved.")
  }

  // ---- Rest & Decide Later ----

  fun chooseRest(note: String = "") {
    val now = clock()
    val session = WorkoutSession(
      id = UUID.randomUUID().toString(),
      activityType = ActivityType.REST,
      startedAtEpochMs = now,
      endedAtEpochMs = now,
      durationSeconds = 0L,
      notes = note.trim(),
    )
    repository.saveSession(session)
    interactionSeed++
    val msg = WorkupCopy.restConfirmations[interactionSeed % WorkupCopy.restConfirmations.size]
    _uiState.update {
      it.copy(decideLaterActive = false)
    }
    showStatusBanner(msg)
  }

  fun chooseDecideLater() {
    _uiState.update {
      it.copy(decideLaterActive = true)
    }
    showStatusBanner(WorkupCopy.decideLaterMessage)
  }

  fun clearDecideLater() {
    _uiState.update { it.copy(decideLaterActive = false) }
  }

  // ---- Suggestions ----

  fun dismissCurrentSuggestion() {
    val suggestion = _uiState.value.currentSuggestion ?: return
    // Stops suggesting this activity for the current interaction without marking a permanent dislike
    _uiState.update {
      it.copy(dismissedSuggestions = it.dismissedSuggestions + suggestion.activityType)
    }
  }

  // ---- Goals (Flexible, Optional, No-Justification Delete) ----

  fun saveGoal(goal: FlexibleGoal) {
    val normalized = if (goal.minTarget != null && goal.maxTarget != null && goal.minTarget > goal.maxTarget) {
      goal.copy(minTarget = goal.maxTarget, maxTarget = goal.minTarget)
    } else {
      goal
    }
    repository.upsertGoal(normalized)
    showStatusBanner("Goal saved as a flexible reference.")
  }

  fun togglePauseGoal(goalId: String) {
    repository.togglePauseGoal(goalId)
  }

  /**
   * Immediately deletes a goal without asking why or altering historical workout data.
   */
  fun deleteGoal(goalId: String) {
    repository.deleteGoal(goalId)
    showStatusBanner("Goal removed. Your workout history stays intact.")
  }

  // ---- Exercises & Routines ----

  fun addCustomExercise(
    name: String,
    muscleGroups: List<MuscleGroup>,
    difficulty: ExerciseDifficulty = ExerciseDifficulty.BEGINNER,
    note: String = "",
    alsoAddToActiveSession: Boolean = false,
  ): ExerciseDefinition? {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return null
    val def = ExerciseDefinition(
      id = "custom_${UUID.randomUUID()}",
      name = trimmed,
      muscleGroups = muscleGroups.ifEmpty { listOf(MuscleGroup.CORE) },
      difficulty = difficulty,
      isCustom = true,
      note = note.trim(),
    )
    repository.upsertExercise(def)
    if (alsoAddToActiveSession && _uiState.value.activeSession?.activityType == ActivityType.WEIGHT_TRAINING) {
      addExerciseToActiveSession(def)
      showStatusBanner("Added $trimmed to your session.")
    } else {
      showStatusBanner("Added $trimmed.")
    }
    return def
  }

  fun toggleFavouriteExercise(id: String) = repository.toggleFavouriteExercise(id)
  fun deleteCustomExercise(id: String) = repository.deleteCustomExercise(id)

  fun saveRoutine(routine: WorkoutRoutine) {
    repository.upsertRoutine(routine)
    showStatusBanner("Routine saved.")
  }

  fun toggleFavouriteRoutine(id: String) = repository.toggleFavouriteRoutine(id)
  fun deleteRoutine(id: String) {
    repository.deleteRoutine(id)
    showStatusBanner("Routine removed.")
  }

  // ---- Preferences, Notifications & Privacy ----

  fun setThemeStyle(style: AppThemeStyle) {
    repository.updatePreferences { it.copy(themeStyle = style) }
  }

  fun cycleThemeStyle() {
    val styles = AppThemeStyle.entries
    val current = _uiState.value.snapshot.preferences.themeStyle
    val next = styles[(styles.indexOf(current) + 1) % styles.size]
    setThemeStyle(next)
  }

  fun setAnimationsEnabled(enabled: Boolean) {
    repository.updatePreferences { it.copy(animationsEnabled = enabled) }
    if (!enabled) {
      _uiState.update { it.copy(cutIn = null) }
    }
  }

  fun setGoalsEnabled(enabled: Boolean) {
    repository.updatePreferences { it.copy(goalsEnabled = enabled) }
    if (!enabled && _uiState.value.currentTab == WorkupTab.GOALS) {
      _uiState.update { it.copy(currentTab = WorkupTab.HOME, subSceneStack = emptyList()) }
    }
  }

  fun setSuggestionsEnabled(enabled: Boolean) {
    repository.updatePreferences { it.copy(suggestionsEnabled = enabled) }
  }

  fun setTrendsEnabled(enabled: Boolean) {
    repository.updatePreferences { it.copy(trendsEnabled = enabled) }
  }

  fun setPeriodComparisonEnabled(enabled: Boolean) {
    repository.updatePreferences { it.copy(periodComparisonEnabled = enabled) }
  }

  fun setRecoveryGuidanceEnabled(enabled: Boolean) {
    repository.updatePreferences { it.copy(recoveryGuidanceEnabled = enabled) }
  }

  fun setHideLiveMetricsByDefault(hide: Boolean) {
    repository.updatePreferences { it.copy(hideLiveMetricsByDefault = hide) }
  }

  fun setDistanceUnit(unit: DistanceUnit) {
    repository.updatePreferences { it.copy(distanceUnit = unit) }
  }

  fun setWeightUnit(unit: WeightUnit) {
    repository.updatePreferences { it.copy(weightUnit = unit) }
  }

  fun updateNotificationSettings(transform: (NotificationSettings) -> NotificationSettings) {
    var updatedSettings = NotificationSettings()
    repository.updatePreferences { prefs ->
      updatedSettings = transform(prefs.notificationSettings)
      prefs.copy(notificationSettings = updatedSettings)
    }
    onSyncNotifications(updatedSettings)
  }

  fun exportJson(): String = repository.exportToJson()
  fun exportCsv(): String = repository.exportSessionsCsv()

  fun importJson(rawJson: String, replaceExisting: Boolean = false): Boolean {
    val result = repository.importFromJson(rawJson, replaceExisting = replaceExisting)
    return result.fold(
      onSuccess = { summary ->
        val mode = if (replaceExisting) "Restored" else "Imported"
        showStatusBanner("$mode ${summary.sessionsImported} sessions & ${summary.goalsImported} goals.")
        true
      },
      onFailure = {
        showStatusBanner("Could not read that Workup backup file.")
        false
      },
    )
  }

  fun deleteAllData() {
    tickerJob?.cancel()
    notesSaveJob?.cancel()
    lastDeletedSession = null
    repository.deleteAllUserData()
    onSyncNotifications(NotificationSettings(enabled = false))
    _uiState.update {
      it.copy(
        activeSession = null,
        subSceneStack = emptyList(),
        decideLaterActive = false,
        dismissedSuggestions = emptySet(),
        showKeepGoingCue = false,
        showSafetySheet = false,
        restTimerRunning = false,
        restTimerSeconds = 0L,
      )
    }
    showStatusBanner("All local Workup data has been cleared.")
  }

  fun deleteSession(sessionId: String) {
    val removed = repository.deleteSession(sessionId)
    if (removed != null) {
      lastDeletedSession = removed
      showStatusBanner("Session entry removed.", canUndoDelete = true)
    }
  }

  fun undoLastDeletedSession() {
    val session = lastDeletedSession ?: return
    lastDeletedSession = null
    repository.restoreSession(session)
    showStatusBanner("Session restored.")
  }

  class Factory(
    private val context: Context,
    private val repository: WorkupRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return WorkupViewModel(
        repository = repository,
        onSyncNotifications = { settings ->
          GentleNotificationScheduler.syncSchedule(context.applicationContext, settings)
        },
      ) as T
    }
  }
}
