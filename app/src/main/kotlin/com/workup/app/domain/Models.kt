package com.workup.app.domain

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class ActivityType(val displayName: String, val shortCode: String) {
  TREADMILL_WALK("Treadmill walking", "WALK"),
  WEIGHT_TRAINING("Weight training", "LIFT"),
  MOBILITY_STRETCHING("Mobility and stretching", "FLOW"),
  REST("Rest", "REST"),
}

@Serializable
enum class TreadmillIntensity(val label: String, val defaultSpeedKmh: Double, val defaultInclinePercent: Double) {
  OPEN("Open", 4.5, 0.5),
  EASY("Easy", 3.8, 0.0),
  MODERATE("Moderate", 5.2, 2.0),
  CUSTOM("Custom", 4.5, 1.0),
}

@Serializable
enum class ResistanceSplit(val label: String) {
  OPEN("Open session"),
  UPPER_BODY("Upper body"),
  LOWER_BODY("Lower body"),
  FULL_BODY("Full body"),
  CUSTOM_ROUTINE("My routine"),
}

@Serializable
enum class MuscleGroup(val label: String, val shortCode: String) {
  CHEST("Chest", "CHST"),
  BACK("Back", "BACK"),
  SHOULDERS("Shoulders", "SHLD"),
  ARMS("Arms", "ARMS"),
  QUADS_GLUTES("Quads & Glutes", "QUAD"),
  HAMSTRINGS_CALVES("Hamstrings & Calves", "HAMS"),
  CORE("Core", "CORE"),
}

@Serializable
enum class ExerciseDifficulty(val label: String, val shortCode: String, val level: Int) {
  BEGINNER("Beginner", "EASY", 1),
  INTERMEDIATE("Intermediate", "MED", 2),
  ADVANCED("Advanced", "HARD", 3),
}

@Serializable
enum class DistanceUnit(val symbol: String) {
  KM("km"),
  MI("mi"),
}

@Serializable
enum class WeightUnit(val symbol: String) {
  KG("kg"),
  LB("lb"),
}

@Serializable
enum class AppThemeStyle(val label: String, val shortLabel: String) {
  PAPER_MINT("Paper Mint", "MINT"),
  KINETIC_CLASSIC("Kinetic Classic", "CLASSIC"),
  CYBER_SLATE("Cyber Slate", "CYBER"),
}

@Immutable
@Serializable
data class TreadmillDetails(
  val speedKmh: Double = 4.5,
  val inclinePercent: Double = 1.0,
  val distanceKm: Double = 0.0,
  val intensity: TreadmillIntensity = TreadmillIntensity.OPEN,
  val usedFiveMinStarter: Boolean = false,
)

@Immutable
@Serializable
data class ResistanceSet(
  val reps: Int = 8,
  val weightKg: Double = 0.0,
)

@Immutable
@Serializable
data class ExerciseLogEntry(
  val exerciseId: String,
  val exerciseName: String,
  val muscleGroups: List<MuscleGroup> = emptyList(),
  val sets: List<ResistanceSet> = emptyList(),
)

@Immutable
@Serializable
data class ResistanceDetails(
  val split: ResistanceSplit = ResistanceSplit.OPEN,
  val routineId: String? = null,
  val routineName: String? = null,
  val exercises: List<ExerciseLogEntry> = emptyList(),
)

@Immutable
@Serializable
data class MobilityDetails(
  val focusAreas: List<String> = emptyList(),
)

@Immutable
@Serializable
data class WorkoutSession(
  val id: String,
  val activityType: ActivityType,
  val startedAtEpochMs: Long,
  val endedAtEpochMs: Long,
  val durationSeconds: Long,
  val treadmillDetails: TreadmillDetails? = null,
  val resistanceDetails: ResistanceDetails? = null,
  val mobilityDetails: MobilityDetails? = null,
  val trackingMinimal: Boolean = false,
  val stoppedForDiscomfort: Boolean = false,
  val notes: String = "",
)

@Immutable
@Serializable
data class ExerciseDefinition(
  val id: String,
  val name: String,
  val muscleGroups: List<MuscleGroup>,
  val difficulty: ExerciseDifficulty = ExerciseDifficulty.BEGINNER,
  val tutorialUrl: String? = null,
  val isCustom: Boolean = false,
  val isFavourite: Boolean = false,
  val lastUsedWeightKg: Double? = null,
  val lastUsedReps: Int? = null,
  val note: String = "",
) {
  fun resolvedTutorialUrl(): String {
    if (!tutorialUrl.isNullOrBlank()) return tutorialUrl
    val encoded = java.net.URLEncoder.encode("ATHLEAN-X $name form short", "UTF-8")
    return "https://www.youtube.com/results?search_query=$encoded"
  }
}

@Immutable
@Serializable
data class WorkoutRoutine(
  val id: String,
  val name: String,
  val split: ResistanceSplit,
  val exerciseIds: List<String>,
  val isFavourite: Boolean = false,
  val notes: String = "",
)

@Serializable
enum class GoalMetric(val label: String, val unitLabel: String) {
  WALK_MINUTES("Walking time", "min"),
  WALK_DISTANCE_KM("Walking distance", "km"),
  WALK_SESSIONS("Walking sessions", "sessions"),
  RESISTANCE_SESSIONS("Weight training sessions", "sessions"),
  ANY_MOVEMENT_SESSIONS("Any movement sessions", "sessions"),
  ANY_MOVEMENT_MINUTES("Any movement time", "min"),
}

@Serializable
enum class GoalWindow(val label: String) {
  FLEXIBLE("Flexible / Ongoing"),
  WEEKLY("This week"),
  MONTHLY("This month"),
}

@Immutable
@Serializable
data class FlexibleGoal(
  val id: String,
  val title: String,
  val metric: GoalMetric,
  val allowedActivities: List<ActivityType> = listOf(
    ActivityType.TREADMILL_WALK,
    ActivityType.WEIGHT_TRAINING,
    ActivityType.MOBILITY_STRETCHING,
  ),
  val minTarget: Double? = null,
  val maxTarget: Double? = null,
  val window: GoalWindow = GoalWindow.FLEXIBLE,
  val paused: Boolean = false,
  val createdAtEpochMs: Long = 0L,
  val notes: String = "",
)

@Immutable
@Serializable
data class NotificationSettings(
  val enabled: Boolean = false,
  val walkCheckInEnabled: Boolean = false,
  val mobilityCheckInEnabled: Boolean = false,
  val quietCheckInEnabled: Boolean = false,
  val preferredHour: Int = 10,
  val preferredMinute: Int = 0,
  val selectedDaysOfWeek: List<Int> = listOf(1, 3, 5), // 1 = Mon .. 7 = Sun
  val lastSentDateKey: String? = null,
)

@Immutable
@Serializable
data class UserPreferences(
  val themeStyle: AppThemeStyle = AppThemeStyle.PAPER_MINT,
  val animationsEnabled: Boolean = true,
  val goalsEnabled: Boolean = true,
  val suggestionsEnabled: Boolean = true,
  val trendsEnabled: Boolean = true,
  val periodComparisonEnabled: Boolean = false,
  val recoveryGuidanceEnabled: Boolean = true,
  val hideLiveMetricsByDefault: Boolean = false,
  val distanceUnit: DistanceUnit = DistanceUnit.KM,
  val weightUnit: WeightUnit = WeightUnit.KG,
  val preferredTreadmillSpeedKmh: Double = 4.5,
  val preferredTreadmillInclinePercent: Double = 1.0,
  val preferredDurationMinutes: Int = 10,
  val notificationSettings: NotificationSettings = NotificationSettings(),
)

@Immutable
data class PersonalRecords(
  val longestWalkSeconds: Long = 0L,
  val farthestWalkKm: Double = 0.0,
  val heaviestWeightByExercise: Map<String, Double> = emptyMap(),
  val mostRepsByExercise: Map<String, Int> = emptyMap(),
)

@Immutable
data class PeriodBucket(
  val label: String,
  val walkMinutes: Int,
  val resistanceMinutes: Int = 0,
  val mobilityMinutes: Int = 0,
  val resistanceSessions: Int,
  val mobilitySessions: Int,
  val totalMovementMinutes: Int,
  val walkSeconds: Long = walkMinutes * 60L,
  val resistanceSeconds: Long = resistanceMinutes * 60L,
  val mobilitySeconds: Long = mobilityMinutes * 60L,
  val totalMovementSeconds: Long = totalMovementMinutes * 60L,
)

@Immutable
data class SessionPulsePoint(
  val activityType: ActivityType,
  val durationMinutes: Float,
  val durationSeconds: Long = (durationMinutes * 60f).toLong().coerceAtLeast(0L),
)

@Immutable
data class CumulativeProgress(
  val totalWalkingSeconds: Long = 0L,
  val totalWalkingDistanceKm: Double = 0.0,
  val totalResistanceSeconds: Long = 0L,
  val totalMobilitySeconds: Long = 0L,
  val walkingSessionCount: Int = 0,
  val resistanceSessionCount: Int = 0,
  val mobilitySessionCount: Int = 0,
  val restEntryCount: Int = 0,
  val totalSets: Int = 0,
  val totalReps: Int = 0,
  val totalWeightLiftedKg: Double = 0.0,
  val exercisesPerformed: List<String> = emptyList(),
  val muscleGroupSets: Map<MuscleGroup, Int> = emptyMap(),
  val recentPulsePoints: List<SessionPulsePoint> = emptyList(),
  val personalRecords: PersonalRecords = PersonalRecords(),
  val weeklyBuckets: List<PeriodBucket> = emptyList(),
  val monthlyBuckets: List<PeriodBucket> = emptyList(),
  val currentWeekMinutes: Int = 0,
  val previousWeekMinutes: Int = 0,
  val currentMonthMinutes: Int = 0,
  val previousMonthMinutes: Int = 0,
)

@Immutable
data class GoalReferenceProgress(
  val goal: FlexibleGoal,
  val currentValue: Double,
  val displaySummary: String,
  val gaugeFraction: Float,
)

@Immutable
data class WorkoutSuggestion(
  val activityType: ActivityType,
  val headline: String,
  val detail: String,
  val suggestedSplit: ResistanceSplit? = null,
)

@Immutable
data class RecoveryNote(
  val title: String,
  val message: String,
  val recentMuscleGroups: List<MuscleGroup>,
)

@Immutable
@Serializable
data class ActiveSessionDraft(
  val activityType: ActivityType,
  val startedAtEpochMs: Long,
  val elapsedSeconds: Long = 0L,
  val accumulatedElapsedMs: Long = elapsedSeconds * 1000L,
  val lastSyncWallMs: Long = startedAtEpochMs,
  val isRunning: Boolean = true,
  val trackingMinimal: Boolean = false,
  val speedKmh: Double = 4.5,
  val inclinePercent: Double = 1.0,
  val distanceKm: Double = 0.0,
  val intensity: TreadmillIntensity = TreadmillIntensity.OPEN,
  val fiveMinStarterActive: Boolean = false,
  val softCuePromptedOnce: Boolean = false,
  val resistanceSplit: ResistanceSplit = ResistanceSplit.OPEN,
  val routineId: String? = null,
  val routineName: String? = null,
  val exerciseLogs: List<ExerciseLogEntry> = emptyList(),
  val mobilityAreas: List<String> = emptyList(),
  val notes: String = "",
)

@Immutable
@Serializable
data class WorkupExportBundle(
  val schemaVersion: Int = 1,
  val exportedAtEpochMs: Long,
  val sessions: List<WorkoutSession>,
  val exercises: List<ExerciseDefinition>,
  val routines: List<WorkoutRoutine>,
  val goals: List<FlexibleGoal>,
  val preferences: UserPreferences,
)
