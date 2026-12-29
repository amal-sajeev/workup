package com.workup.app.data

import androidx.compose.runtime.Immutable
import com.workup.app.domain.ActiveSessionDraft
import com.workup.app.domain.ActivityType
import com.workup.app.domain.AutonomyEngine
import com.workup.app.domain.CumulativeProgress
import com.workup.app.domain.ExerciseDefinition
import com.workup.app.domain.FlexibleGoal
import com.workup.app.domain.GoalReferenceProgress
import com.workup.app.domain.ProgressCalculator
import com.workup.app.domain.RecoveryNote
import com.workup.app.domain.UserPreferences
import com.workup.app.domain.WorkoutRoutine
import com.workup.app.domain.WorkoutSession
import com.workup.app.domain.WorkupExportBundle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Immutable
data class WorkupSnapshot(
  val sessions: List<WorkoutSession> = emptyList(),
  val exercises: List<ExerciseDefinition> = emptyList(),
  val routines: List<WorkoutRoutine> = emptyList(),
  val goals: List<FlexibleGoal> = emptyList(),
  val preferences: UserPreferences = UserPreferences(),
  val activeDraft: ActiveSessionDraft? = null,
  val progress: CumulativeProgress = CumulativeProgress(),
  val goalReferences: List<GoalReferenceProgress> = emptyList(),
  val recoveryNote: RecoveryNote? = null,
  val evaluatedAtEpochMs: Long = 0L,
)

data class ImportSummary(
  val sessionsImported: Int,
  val routinesImported: Int,
  val goalsImported: Int,
)

/**
 * Local-only repository backed by an in-memory snapshot cache and serialized off-main-thread
 * SQLite persistence. Defaults to [Dispatchers.Unconfined] for synchronous JVM unit tests,
 * while [com.workup.app.WorkupApplication] injects a single-threaded `Dispatchers.IO` pipeline.
 */
class WorkupRepository(
  private val storage: WorkupStorage,
  private val clock: () -> Long = { System.currentTimeMillis() },
  ioDispatcher: CoroutineDispatcher = Dispatchers.Unconfined,
) {
  private val exportJson = Json {
    prettyPrint = true
    encodeDefaults = true
    ignoreUnknownKeys = true
  }

  private val ioScope = CoroutineScope(SupervisorJob() + ioDispatcher)

  // In-memory state mirror so UI updates never stall waiting on disk I/O
  private var cachedSessions: List<WorkoutSession> = storage.loadSessions()
  private var cachedExercises: List<ExerciseDefinition> = storage.loadExercises()
  private var cachedRoutines: List<WorkoutRoutine> = storage.loadRoutines()
  private var cachedGoals: List<FlexibleGoal> = storage.loadGoals()
  private var cachedPreferences: UserPreferences = storage.loadPreferences()
  private var cachedDraft: ActiveSessionDraft? = storage.loadActiveDraft()

  private val _snapshot = MutableStateFlow(computeSnapshot())
  val snapshot: StateFlow<WorkupSnapshot> = _snapshot.asStateFlow()

  private fun persistAsync(block: () -> Unit) {
    ioScope.launch { block() }
  }

  fun reload() {
    cachedSessions = storage.loadSessions()
    cachedExercises = storage.loadExercises()
    cachedRoutines = storage.loadRoutines()
    cachedGoals = storage.loadGoals()
    cachedPreferences = storage.loadPreferences()
    cachedDraft = storage.loadActiveDraft()
    publishSnapshot()
  }

  fun refreshForClock() {
    publishSnapshot()
  }

  private fun publishSnapshot() {
    _snapshot.value = computeSnapshot()
  }

  private fun computeSnapshot(): WorkupSnapshot {
    val now = clock()
    val sessions = cachedSessions
    val exercises = cachedExercises
    val routines = cachedRoutines
    val goals = cachedGoals
    val preferences = cachedPreferences
    val activeDraft = cachedDraft

    val progress = ProgressCalculator.computeCumulativeProgress(sessions, nowEpochMs = now)
    val goalRefs = if (preferences.goalsEnabled) {
      goals.map { goal ->
        ProgressCalculator.evaluateGoalReference(
          goal = goal,
          sessions = sessions,
          distanceUnit = preferences.distanceUnit,
          nowEpochMs = now,
        )
      }
    } else {
      emptyList()
    }
    val recoveryNote = AutonomyEngine.computeRecoveryNote(sessions, preferences, nowEpochMs = now)

    return WorkupSnapshot(
      sessions = sessions,
      exercises = exercises,
      routines = routines,
      goals = goals,
      preferences = preferences,
      activeDraft = activeDraft,
      progress = progress,
      goalReferences = goalRefs,
      recoveryNote = recoveryNote,
      evaluatedAtEpochMs = now,
    )
  }

  /**
   * Saves any workout or rest session immediately and updates personalisation defaults
   * (without ever auto-increasing intensity or weights!).
   */
  fun saveSession(session: WorkoutSession) {
    val updatedSessions = (cachedSessions.filterNot { it.id == session.id } + session)
      .sortedByDescending { it.startedAtEpochMs }
    cachedSessions = updatedSessions

    // Gently remember the user's own chosen treadmill settings without ever increasing intensity
    val currentPrefs = cachedPreferences
    val updatedPrefs = if (session.activityType == ActivityType.TREADMILL_WALK && session.treadmillDetails != null) {
      val td = session.treadmillDetails
      currentPrefs.copy(
        preferredTreadmillSpeedKmh = td.speedKmh.coerceIn(0.5, 20.0),
        preferredTreadmillInclinePercent = td.inclinePercent.coerceIn(0.0, 20.0),
        preferredDurationMinutes = (session.durationSeconds / 60L).toInt().coerceIn(1, 180),
      )
    } else {
      currentPrefs
    }
    val prefsChanged = updatedPrefs != currentPrefs
    if (prefsChanged) {
      cachedPreferences = updatedPrefs
    }

    val exercisesToPersist = mutableListOf<ExerciseDefinition>()
    if (session.activityType == ActivityType.WEIGHT_TRAINING && session.resistanceDetails != null) {
      val exList = cachedExercises.toMutableList()
      for (entry in session.resistanceDetails.exercises) {
        val lastSet = entry.sets.lastOrNull() ?: continue
        val idx = exList.indexOfFirst { it.id == entry.exerciseId }
        if (idx >= 0) {
          val updatedDef = exList[idx].copy(
            lastUsedWeightKg = lastSet.weightKg,
            lastUsedReps = lastSet.reps,
          )
          exList[idx] = updatedDef
          exercisesToPersist.add(updatedDef)
        }
      }
      if (exercisesToPersist.isNotEmpty()) {
        cachedExercises = exList
      }
    }

    cachedDraft = null
    publishSnapshot()

    persistAsync {
      storage.insertSession(session)
      if (prefsChanged) storage.savePreferences(updatedPrefs)
      for (def in exercisesToPersist) {
        storage.upsertExercise(def)
      }
      storage.saveActiveDraft(null)
    }
  }

  fun deleteSession(sessionId: String): WorkoutSession? {
    val removed = cachedSessions.find { it.id == sessionId } ?: return null
    cachedSessions = cachedSessions.filterNot { it.id == sessionId }
    publishSnapshot()
    persistAsync { storage.deleteSession(sessionId) }
    return removed
  }

  fun restoreSession(session: WorkoutSession) {
    cachedSessions = (cachedSessions.filterNot { it.id == session.id } + session)
      .sortedByDescending { it.startedAtEpochMs }
    publishSnapshot()
    persistAsync { storage.insertSession(session) }
  }

  /**
   * Fast-path active draft persistence: updates only [WorkupSnapshot.activeDraft] in memory
   * and writes only the single draft kv row off the main thread (no 5-table reload or PR recompute).
   */
  fun saveActiveDraft(draft: ActiveSessionDraft?) {
    cachedDraft = draft
    _snapshot.update { it.copy(activeDraft = draft) }
    persistAsync { storage.saveActiveDraft(draft) }
  }

  fun upsertExercise(exercise: ExerciseDefinition) {
    val idx = cachedExercises.indexOfFirst { it.id == exercise.id }
    cachedExercises = if (idx >= 0) {
      cachedExercises.toMutableList().apply { set(idx, exercise) }
    } else {
      cachedExercises + exercise
    }
    publishSnapshot()
    persistAsync { storage.upsertExercise(exercise) }
  }

  fun toggleFavouriteExercise(exerciseId: String) {
    val existing = cachedExercises.find { it.id == exerciseId } ?: return
    upsertExercise(existing.copy(isFavourite = !existing.isFavourite))
  }

  fun deleteCustomExercise(exerciseId: String) {
    val existing = cachedExercises.find { it.id == exerciseId } ?: return
    if (existing.isCustom) {
      cachedExercises = cachedExercises.filterNot { it.id == exerciseId }
      publishSnapshot()
      persistAsync { storage.deleteExercise(exerciseId) }
    }
  }

  fun upsertRoutine(routine: WorkoutRoutine) {
    val idx = cachedRoutines.indexOfFirst { it.id == routine.id }
    cachedRoutines = if (idx >= 0) {
      cachedRoutines.toMutableList().apply { set(idx, routine) }
    } else {
      cachedRoutines + routine
    }
    publishSnapshot()
    persistAsync { storage.upsertRoutine(routine) }
  }

  fun toggleFavouriteRoutine(routineId: String) {
    val existing = cachedRoutines.find { it.id == routineId } ?: return
    upsertRoutine(existing.copy(isFavourite = !existing.isFavourite))
  }

  fun deleteRoutine(routineId: String) {
    cachedRoutines = cachedRoutines.filterNot { it.id == routineId }
    publishSnapshot()
    persistAsync { storage.deleteRoutine(routineId) }
  }

  fun upsertGoal(goal: FlexibleGoal) {
    val idx = cachedGoals.indexOfFirst { it.id == goal.id }
    cachedGoals = if (idx >= 0) {
      cachedGoals.toMutableList().apply { set(idx, goal) }
    } else {
      listOf(goal) + cachedGoals
    }
    publishSnapshot()
    persistAsync { storage.upsertGoal(goal) }
  }

  fun togglePauseGoal(goalId: String) {
    val existing = cachedGoals.find { it.id == goalId } ?: return
    upsertGoal(existing.copy(paused = !existing.paused))
  }

  /**
   * Deletes a goal immediately without questioning and without touching historical workout data.
   */
  fun deleteGoal(goalId: String) {
    cachedGoals = cachedGoals.filterNot { it.id == goalId }
    publishSnapshot()
    persistAsync { storage.deleteGoal(goalId) }
  }

  fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
    val next = transform(cachedPreferences)
    cachedPreferences = next
    publishSnapshot()
    persistAsync { storage.savePreferences(next) }
  }

  fun exportToJson(): String {
    val bundle = WorkupExportBundle(
      exportedAtEpochMs = clock(),
      sessions = cachedSessions,
      exercises = cachedExercises,
      routines = cachedRoutines,
      goals = cachedGoals,
      preferences = cachedPreferences,
    )
    return exportJson.encodeToString(WorkupExportBundle.serializer(), bundle)
  }

  /**
   * Validates and imports a user-owned [WorkupExportBundle] JSON backup locally.
   * Defaults to non-destructive merge so existing workout history is preserved.
   */
  fun importFromJson(rawJson: String, replaceExisting: Boolean = false): Result<ImportSummary> {
    return runCatching {
      val bundle = exportJson.decodeFromString(WorkupExportBundle.serializer(), rawJson)
      if (replaceExisting) {
        cachedSessions = bundle.sessions.sortedByDescending { it.startedAtEpochMs }
        cachedExercises = mergeExercises(DefaultExercises.builtinExercises, bundle.exercises)
        cachedRoutines = bundle.routines.ifEmpty { DefaultExercises.starterRoutines }
        cachedGoals = bundle.goals
        cachedPreferences = bundle.preferences
        cachedDraft = null
      } else {
        val mergedSessions = LinkedHashMap<String, WorkoutSession>()
        cachedSessions.forEach { mergedSessions[it.id] = it }
        bundle.sessions.forEach { mergedSessions[it.id] = it }
        cachedSessions = mergedSessions.values.sortedByDescending { it.startedAtEpochMs }

        cachedExercises = mergeExercises(cachedExercises, bundle.exercises)

        val mergedRoutines = LinkedHashMap<String, WorkoutRoutine>()
        cachedRoutines.forEach { mergedRoutines[it.id] = it }
        bundle.routines.forEach { mergedRoutines[it.id] = it }
        cachedRoutines = mergedRoutines.values.toList()

        val mergedGoals = LinkedHashMap<String, FlexibleGoal>()
        cachedGoals.forEach { mergedGoals[it.id] = it }
        bundle.goals.forEach { mergedGoals[it.id] = it }
        cachedGoals = mergedGoals.values.sortedByDescending { it.createdAtEpochMs }
      }

      val sessionsSnap = cachedSessions
      val exercisesSnap = cachedExercises
      val routinesSnap = cachedRoutines
      val goalsSnap = cachedGoals
      val prefsSnap = cachedPreferences

      publishSnapshot()

      persistAsync {
        if (replaceExisting) {
          storage.clearAllData()
        }
        sessionsSnap.forEach { storage.insertSession(it) }
        exercisesSnap.forEach { storage.upsertExercise(it) }
        routinesSnap.forEach { storage.upsertRoutine(it) }
        goalsSnap.forEach { storage.upsertGoal(it) }
        storage.savePreferences(prefsSnap)
        if (replaceExisting) storage.saveActiveDraft(null)
      }

      ImportSummary(
        sessionsImported = bundle.sessions.size,
        routinesImported = bundle.routines.size,
        goalsImported = bundle.goals.size,
      )
    }
  }

  private fun mergeExercises(
    base: List<ExerciseDefinition>,
    incoming: List<ExerciseDefinition>,
  ): List<ExerciseDefinition> {
    val map = LinkedHashMap<String, ExerciseDefinition>()
    base.forEach { map[it.id] = it }
    incoming.forEach { inc ->
      val prev = map[inc.id]
      map[inc.id] = if (prev != null && !inc.isCustom) {
        prev.copy(
          isFavourite = prev.isFavourite || inc.isFavourite,
          lastUsedWeightKg = inc.lastUsedWeightKg ?: prev.lastUsedWeightKg,
          lastUsedReps = inc.lastUsedReps ?: prev.lastUsedReps,
        )
      } else {
        inc
      }
    }
    return map.values.toList()
  }

  fun exportSessionsCsv(): String {
    val sessions = cachedSessions
    val fmt = DateTimeFormatter.ISO_LOCAL_DATE_TIME
    val sb = StringBuilder()
    sb.appendLine("id,activity,started_at,duration_seconds,distance_km,speed_kmh,incline_percent,sets,reps,weight_kg,notes")
    for (s in sessions) {
      val dt = Instant.ofEpochMilli(s.startedAtEpochMs).atZone(ZoneId.systemDefault()).toLocalDateTime().format(fmt)
      val td = s.treadmillDetails
      val sets = s.resistanceDetails?.exercises?.sumOf { it.sets.size } ?: 0
      val reps = s.resistanceDetails?.exercises?.sumOf { ex -> ex.sets.sumOf { it.reps } } ?: 0
      val vol = s.resistanceDetails?.exercises?.sumOf { ex -> ex.sets.sumOf { it.weightKg * it.reps } } ?: 0.0
      val safeNotes = s.notes.replace("\"", "\"\"").replace("\n", " ")
      sb.appendLine(
        String.format(
          Locale.US,
          "%s,%s,%s,%d,%.3f,%.2f,%.1f,%d,%d,%.1f,\"%s\"",
          s.id,
          s.activityType.name,
          dt,
          s.durationSeconds,
          td?.distanceKm ?: 0.0,
          td?.speedKmh ?: 0.0,
          td?.inclinePercent ?: 0.0,
          sets,
          reps,
          vol,
          safeNotes,
        ),
      )
    }
    return sb.toString()
  }

  fun deleteAllUserData() {
    cachedSessions = emptyList()
    cachedExercises = DefaultExercises.builtinExercises.toList()
    cachedRoutines = DefaultExercises.starterRoutines.toList()
    cachedGoals = emptyList()
    cachedPreferences = UserPreferences()
    cachedDraft = null
    publishSnapshot()
    persistAsync { storage.clearAllData() }
  }
}
