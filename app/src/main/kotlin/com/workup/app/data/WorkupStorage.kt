package com.workup.app.data

import com.workup.app.domain.ActiveSessionDraft
import com.workup.app.domain.ExerciseDefinition
import com.workup.app.domain.FlexibleGoal
import com.workup.app.domain.UserPreferences
import com.workup.app.domain.WorkoutRoutine
import com.workup.app.domain.WorkoutSession

/**
 * Local-only persistence interface so domain and acceptance tests can run both
 * against a pure in-memory implementation and against real Android SQLite.
 */
interface WorkupStorage {
  fun loadSessions(): List<WorkoutSession>
  fun insertSession(session: WorkoutSession)
  fun deleteSession(sessionId: String)

  fun loadExercises(): List<ExerciseDefinition>
  fun upsertExercise(exercise: ExerciseDefinition)
  fun deleteExercise(exerciseId: String)

  fun loadRoutines(): List<WorkoutRoutine>
  fun upsertRoutine(routine: WorkoutRoutine)
  fun deleteRoutine(routineId: String)

  fun loadGoals(): List<FlexibleGoal>
  fun upsertGoal(goal: FlexibleGoal)
  fun deleteGoal(goalId: String)

  fun loadPreferences(): UserPreferences
  fun savePreferences(preferences: UserPreferences)

  fun loadActiveDraft(): ActiveSessionDraft?
  fun saveActiveDraft(draft: ActiveSessionDraft?)

  fun clearAllData()
}

/**
 * Pure JVM storage implementation for fast unit and acceptance testing.
 */
class InMemoryWorkupStorage : WorkupStorage {
  private val sessions = mutableListOf<WorkoutSession>()
  private val exercises = DefaultExercises.builtinExercises.toMutableList()
  private val routines = DefaultExercises.starterRoutines.toMutableList()
  private val goals = mutableListOf<FlexibleGoal>()
  private var preferences = UserPreferences()
  private var activeDraft: ActiveSessionDraft? = null

  override fun loadSessions(): List<WorkoutSession> =
    sessions.sortedByDescending { it.startedAtEpochMs }

  override fun insertSession(session: WorkoutSession) {
    sessions.removeAll { it.id == session.id }
    sessions.add(session)
  }

  override fun deleteSession(sessionId: String) {
    sessions.removeAll { it.id == sessionId }
  }

  override fun loadExercises(): List<ExerciseDefinition> = exercises.toList()

  override fun upsertExercise(exercise: ExerciseDefinition) {
    val idx = exercises.indexOfFirst { it.id == exercise.id }
    if (idx >= 0) exercises[idx] = exercise else exercises.add(exercise)
  }

  override fun deleteExercise(exerciseId: String) {
    exercises.removeAll { it.id == exerciseId }
  }

  override fun loadRoutines(): List<WorkoutRoutine> = routines.toList()

  override fun upsertRoutine(routine: WorkoutRoutine) {
    val idx = routines.indexOfFirst { it.id == routine.id }
    if (idx >= 0) routines[idx] = routine else routines.add(routine)
  }

  override fun deleteRoutine(routineId: String) {
    routines.removeAll { it.id == routineId }
  }

  override fun loadGoals(): List<FlexibleGoal> = goals.toList()

  override fun upsertGoal(goal: FlexibleGoal) {
    val idx = goals.indexOfFirst { it.id == goal.id }
    if (idx >= 0) goals[idx] = goal else goals.add(goal)
  }

  override fun deleteGoal(goalId: String) {
    goals.removeAll { it.id == goalId }
  }

  override fun loadPreferences(): UserPreferences = preferences

  override fun savePreferences(preferences: UserPreferences) {
    this.preferences = preferences
  }

  override fun loadActiveDraft(): ActiveSessionDraft? = activeDraft

  override fun saveActiveDraft(draft: ActiveSessionDraft?) {
    this.activeDraft = draft
  }

  override fun clearAllData() {
    sessions.clear()
    exercises.clear()
    exercises.addAll(DefaultExercises.builtinExercises)
    routines.clear()
    routines.addAll(DefaultExercises.starterRoutines)
    goals.clear()
    preferences = UserPreferences()
    activeDraft = null
  }
}
