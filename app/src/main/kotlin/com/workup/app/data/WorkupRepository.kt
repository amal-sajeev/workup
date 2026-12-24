package com.workup.app.data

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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
)

class WorkupRepository(
  private val storage: WorkupStorage,
  private val clock: () -> Long = { System.currentTimeMillis() },
) {
  private val exportJson = Json {
    prettyPrint = true
    encodeDefaults = true
  }

  private val _snapshot = MutableStateFlow(buildSnapshot())
  val snapshot: StateFlow<WorkupSnapshot> = _snapshot.asStateFlow()

  fun reload() {
    _snapshot.value = buildSnapshot()
  }

  private fun buildSnapshot(): WorkupSnapshot {
    val now = clock()
    val sessions = storage.loadSessions()
    val exercises = storage.loadExercises()
    val routines = storage.loadRoutines()
    val goals = storage.loadGoals()
    val preferences = storage.loadPreferences()
    val activeDraft = storage.loadActiveDraft()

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
    )
  }

  /**
   * Saves any workout or rest session immediately and updates personalisation defaults
   * (without ever auto-increasing intensity or weights!).
   */
  fun saveSession(session: WorkoutSession) {
    storage.insertSession(session)

    // Gently remember the user's own chosen treadmill settings and last-used exercise weights/reps
    // WITHOUT ever automatically increasing intensity!
    val currentPrefs = storage.loadPreferences()
    var updatedPrefs = currentPrefs
    if (session.activityType == ActivityType.TREADMILL_WALK && session.treadmillDetails != null) {
      val td = session.treadmillDetails
      updatedPrefs = currentPrefs.copy(
        preferredTreadmillSpeedKmh = td.speedKmh.coerceIn(0.5, 20.0),
        preferredTreadmillInclinePercent = td.inclinePercent.coerceIn(0.0, 20.0),
        preferredDurationMinutes = (session.durationSeconds / 60L).toInt().coerceIn(1, 180),
      )
    }
    if (updatedPrefs != currentPrefs) {
      storage.savePreferences(updatedPrefs)
    }

    if (session.activityType == ActivityType.WEIGHT_TRAINING && session.resistanceDetails != null) {
      val existingExercises = storage.loadExercises().associateBy { it.id }
      for (entry in session.resistanceDetails.exercises) {
        val lastSet = entry.sets.lastOrNull() ?: continue
        val def = existingExercises[entry.exerciseId]
        if (def != null) {
          // Strictly remember the exact weight and reps the user actually used (never bump upward)
          storage.upsertExercise(
            def.copy(
              lastUsedWeightKg = lastSet.weightKg,
              lastUsedReps = lastSet.reps,
            ),
          )
        }
      }
    }

    // Clear active draft after saving
    storage.saveActiveDraft(null)

    reload()
  }

  fun deleteSession(sessionId: String) {
    storage.deleteSession(sessionId)
    reload()
  }

  fun saveActiveDraft(draft: ActiveSessionDraft?) {
    storage.saveActiveDraft(draft)
    reload()
  }

  fun upsertExercise(exercise: ExerciseDefinition) {
    storage.upsertExercise(exercise)
    reload()
  }

  fun toggleFavouriteExercise(exerciseId: String) {
    val existing = storage.loadExercises().find { it.id == exerciseId } ?: return
    storage.upsertExercise(existing.copy(isFavourite = !existing.isFavourite))
    reload()
  }

  fun deleteCustomExercise(exerciseId: String) {
    val existing = storage.loadExercises().find { it.id == exerciseId } ?: return
    if (existing.isCustom) {
      storage.deleteExercise(exerciseId)
      reload()
    }
  }

  fun upsertRoutine(routine: WorkoutRoutine) {
    storage.upsertRoutine(routine)
    reload()
  }

  fun toggleFavouriteRoutine(routineId: String) {
    val existing = storage.loadRoutines().find { it.id == routineId } ?: return
    storage.upsertRoutine(existing.copy(isFavourite = !existing.isFavourite))
    reload()
  }

  fun deleteRoutine(routineId: String) {
    storage.deleteRoutine(routineId)
    reload()
  }

  fun upsertGoal(goal: FlexibleGoal) {
    storage.upsertGoal(goal)
    reload()
  }

  fun togglePauseGoal(goalId: String) {
    val existing = storage.loadGoals().find { it.id == goalId } ?: return
    storage.upsertGoal(existing.copy(paused = !existing.paused))
    reload()
  }

  /**
   * Deletes a goal immediately without questioning and without touching historical workout data.
   */
  fun deleteGoal(goalId: String) {
    storage.deleteGoal(goalId)
    reload()
  }

  fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
    val next = transform(storage.loadPreferences())
    storage.savePreferences(next)
    reload()
  }

  fun exportToJson(): String {
    val bundle = WorkupExportBundle(
      exportedAtEpochMs = clock(),
      sessions = storage.loadSessions(),
      exercises = storage.loadExercises(),
      routines = storage.loadRoutines(),
      goals = storage.loadGoals(),
      preferences = storage.loadPreferences(),
    )
    return exportJson.encodeToString(WorkupExportBundle.serializer(), bundle)
  }

  fun exportSessionsCsv(): String {
    val sessions = storage.loadSessions()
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
    storage.clearAllData()
    reload()
  }
}
