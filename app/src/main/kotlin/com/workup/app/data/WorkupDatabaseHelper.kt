package com.workup.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import com.workup.app.domain.ActiveSessionDraft
import com.workup.app.domain.ExerciseDefinition
import com.workup.app.domain.FlexibleGoal
import com.workup.app.domain.UserPreferences
import com.workup.app.domain.WorkoutRoutine
import com.workup.app.domain.WorkoutSession
import kotlinx.serialization.json.Json

/**
 * Local-only ACID SQLite database for Workup.
 * Every saved session commits immediately in a durable transaction so closing the app
 * at any moment never loses saved data.
 */
class SqliteWorkupStorage(
  context: Context,
  dbName: String = "workup_local.db",
) : SQLiteOpenHelper(context.applicationContext, dbName, null, DB_VERSION), WorkupStorage {

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  override fun onConfigure(db: SQLiteDatabase) {
    super.onConfigure(db)
    db.enableWriteAheadLogging()
  }

  override fun onCreate(db: SQLiteDatabase) {
    db.execSQL(
      """
      CREATE TABLE IF NOT EXISTS sessions (
        id TEXT PRIMARY KEY,
        started_at INTEGER NOT NULL,
        payload TEXT NOT NULL
      )
      """.trimIndent(),
    )
    db.execSQL("CREATE INDEX IF NOT EXISTS idx_sessions_started ON sessions(started_at DESC)")

    db.execSQL(
      """
      CREATE TABLE IF NOT EXISTS exercises (
        id TEXT PRIMARY KEY,
        sort_order INTEGER NOT NULL,
        payload TEXT NOT NULL
      )
      """.trimIndent(),
    )

    db.execSQL(
      """
      CREATE TABLE IF NOT EXISTS routines (
        id TEXT PRIMARY KEY,
        sort_order INTEGER NOT NULL,
        payload TEXT NOT NULL
      )
      """.trimIndent(),
    )

    db.execSQL(
      """
      CREATE TABLE IF NOT EXISTS goals (
        id TEXT PRIMARY KEY,
        created_at INTEGER NOT NULL,
        payload TEXT NOT NULL
      )
      """.trimIndent(),
    )

    db.execSQL(
      """
      CREATE TABLE IF NOT EXISTS kv_store (
        k TEXT PRIMARY KEY,
        v TEXT NOT NULL
      )
      """.trimIndent(),
    )

    seedDefaults(db)
  }

  override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
    // Non-destructive upgrade: insert new built-in exercises and enrich existing built-ins
    // with difficulty ratings and verified tutorial links while preserving user history/favourites.
    if (oldVersion < 2) {
      syncBuiltinExercises(db)
    }
  }

  private fun syncBuiltinExercises(db: SQLiteDatabase) {
    val existing = mutableMapOf<String, ExerciseDefinition>()
    db.rawQuery("SELECT payload FROM exercises", null).use { cursor ->
      while (cursor.moveToNext()) {
        runCatching {
          json.decodeFromString(ExerciseDefinition.serializer(), cursor.getString(0))
        }.getOrNull()?.let { existing[it.id] = it }
      }
    }
    DefaultExercises.builtinExercises.forEachIndexed { idx, builtin ->
      val prev = existing[builtin.id]
      val merged = if (prev != null) {
        prev.copy(
          name = builtin.name,
          muscleGroups = builtin.muscleGroups,
          difficulty = builtin.difficulty,
          tutorialUrl = builtin.tutorialUrl,
        )
      } else {
        builtin
      }
      val cv = ContentValues().apply {
        put("id", merged.id)
        put("sort_order", idx)
        put("payload", json.encodeToString(ExerciseDefinition.serializer(), merged))
      }
      db.insertWithOnConflict("exercises", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }
  }

  private fun seedDefaults(db: SQLiteDatabase) {
    DefaultExercises.builtinExercises.forEachIndexed { idx, ex ->
      val cv = ContentValues().apply {
        put("id", ex.id)
        put("sort_order", idx)
        put("payload", json.encodeToString(ExerciseDefinition.serializer(), ex))
      }
      db.insertWithOnConflict("exercises", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
    }
    DefaultExercises.starterRoutines.forEachIndexed { idx, rt ->
      val cv = ContentValues().apply {
        put("id", rt.id)
        put("sort_order", idx)
        put("payload", json.encodeToString(WorkoutRoutine.serializer(), rt))
      }
      db.insertWithOnConflict("routines", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
    }
  }

  override fun loadSessions(): List<WorkoutSession> {
    val result = mutableListOf<WorkoutSession>()
    readableDatabase.rawQuery(
      "SELECT payload FROM sessions ORDER BY started_at DESC",
      null,
    ).use { cursor ->
      while (cursor.moveToNext()) {
        runCatching {
          json.decodeFromString(WorkoutSession.serializer(), cursor.getString(0))
        }.getOrNull()?.let { result.add(it) }
      }
    }
    return result
  }

  override fun insertSession(session: WorkoutSession) {
    writableDatabase.transaction {
      val cv = ContentValues().apply {
        put("id", session.id)
        put("started_at", session.startedAtEpochMs)
        put("payload", json.encodeToString(WorkoutSession.serializer(), session))
      }
      insertWithOnConflict("sessions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }
  }

  override fun deleteSession(sessionId: String) {
    writableDatabase.delete("sessions", "id = ?", arrayOf(sessionId))
  }

  override fun loadExercises(): List<ExerciseDefinition> {
    val result = mutableListOf<ExerciseDefinition>()
    readableDatabase.rawQuery(
      "SELECT payload FROM exercises ORDER BY sort_order ASC, id ASC",
      null,
    ).use { cursor ->
      while (cursor.moveToNext()) {
        runCatching {
          json.decodeFromString(ExerciseDefinition.serializer(), cursor.getString(0))
        }.getOrNull()?.let { result.add(it) }
      }
    }
    return result
  }

  override fun upsertExercise(exercise: ExerciseDefinition) {
    val db = writableDatabase
    val order = readableDatabase.rawQuery(
      "SELECT sort_order FROM exercises WHERE id = ?",
      arrayOf(exercise.id),
    ).use { c -> if (c.moveToFirst()) c.getInt(0) else 1000 }

    val cv = ContentValues().apply {
      put("id", exercise.id)
      put("sort_order", order)
      put("payload", json.encodeToString(ExerciseDefinition.serializer(), exercise))
    }
    db.insertWithOnConflict("exercises", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
  }

  override fun deleteExercise(exerciseId: String) {
    writableDatabase.delete("exercises", "id = ?", arrayOf(exerciseId))
  }

  override fun loadRoutines(): List<WorkoutRoutine> {
    val result = mutableListOf<WorkoutRoutine>()
    readableDatabase.rawQuery(
      "SELECT payload FROM routines ORDER BY sort_order ASC, id ASC",
      null,
    ).use { cursor ->
      while (cursor.moveToNext()) {
        runCatching {
          json.decodeFromString(WorkoutRoutine.serializer(), cursor.getString(0))
        }.getOrNull()?.let { result.add(it) }
      }
    }
    return result
  }

  override fun upsertRoutine(routine: WorkoutRoutine) {
    val db = writableDatabase
    val order = readableDatabase.rawQuery(
      "SELECT sort_order FROM routines WHERE id = ?",
      arrayOf(routine.id),
    ).use { c -> if (c.moveToFirst()) c.getInt(0) else 1000 }

    val cv = ContentValues().apply {
      put("id", routine.id)
      put("sort_order", order)
      put("payload", json.encodeToString(WorkoutRoutine.serializer(), routine))
    }
    db.insertWithOnConflict("routines", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
  }

  override fun deleteRoutine(routineId: String) {
    writableDatabase.delete("routines", "id = ?", arrayOf(routineId))
  }

  override fun loadGoals(): List<FlexibleGoal> {
    val result = mutableListOf<FlexibleGoal>()
    readableDatabase.rawQuery(
      "SELECT payload FROM goals ORDER BY created_at DESC",
      null,
    ).use { cursor ->
      while (cursor.moveToNext()) {
        runCatching {
          json.decodeFromString(FlexibleGoal.serializer(), cursor.getString(0))
        }.getOrNull()?.let { result.add(it) }
      }
    }
    return result
  }

  override fun upsertGoal(goal: FlexibleGoal) {
    val cv = ContentValues().apply {
      put("id", goal.id)
      put("created_at", goal.createdAtEpochMs)
      put("payload", json.encodeToString(FlexibleGoal.serializer(), goal))
    }
    writableDatabase.insertWithOnConflict("goals", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
  }

  override fun deleteGoal(goalId: String) {
    writableDatabase.delete("goals", "id = ?", arrayOf(goalId))
  }

  override fun loadPreferences(): UserPreferences {
    val raw = readKv(KEY_PREFS) ?: return UserPreferences()
    return runCatching {
      json.decodeFromString(UserPreferences.serializer(), raw)
    }.getOrDefault(UserPreferences())
  }

  override fun savePreferences(preferences: UserPreferences) {
    writeKv(KEY_PREFS, json.encodeToString(UserPreferences.serializer(), preferences))
  }

  override fun loadActiveDraft(): ActiveSessionDraft? {
    val raw = readKv(KEY_DRAFT) ?: return null
    return runCatching {
      json.decodeFromString(ActiveSessionDraft.serializer(), raw)
    }.getOrNull()
  }

  override fun saveActiveDraft(draft: ActiveSessionDraft?) {
    if (draft == null) {
      writableDatabase.delete("kv_store", "k = ?", arrayOf(KEY_DRAFT))
    } else {
      writeKv(KEY_DRAFT, json.encodeToString(ActiveSessionDraft.serializer(), draft))
    }
  }

  override fun clearAllData() {
    writableDatabase.transaction {
      delete("sessions", null, null)
      delete("exercises", null, null)
      delete("routines", null, null)
      delete("goals", null, null)
      delete("kv_store", null, null)
      seedDefaults(this)
    }
  }

  private fun readKv(key: String): String? {
    return readableDatabase.rawQuery(
      "SELECT v FROM kv_store WHERE k = ?",
      arrayOf(key),
    ).use { c -> if (c.moveToFirst()) c.getString(0) else null }
  }

  private fun writeKv(key: String, value: String) {
    val cv = ContentValues().apply {
      put("k", key)
      put("v", value)
    }
    writableDatabase.insertWithOnConflict("kv_store", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
  }

  companion object {
    private const val DB_VERSION = 2
    private const val KEY_PREFS = "user_preferences"
    private const val KEY_DRAFT = "active_draft"
  }
}
