package com.workup.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/**
 * Pure autonomy-supportive behavioural logic.
 * - Identical warm greeting regardless of absence length (never mentions days away).
 * - Optional, dismissible suggestions that respect physical recovery and stop suggesting
 *   dismissed activities for the current interaction without permanently disliking them.
 * - Never auto-increases resistance weights or reps.
 * - Notifications strictly gated on explicit opt-in with zero escalation.
 */
object AutonomyEngine {

  /**
   * Returns a normal, friendly greeting that is completely independent of how long
   * the user has been absent.
   */
  fun greetingForAppOpen(nowEpochMs: Long = System.currentTimeMillis()): String {
    val index = abs((nowEpochMs / 86_400_000L).toInt()) % WorkupCopy.appOpenGreetings.size
    return WorkupCopy.appOpenGreetings[index]
  }

  /**
   * Computes optional, non-pressuring recovery notes based on recent resistance training
   * within the last 36 hours so demanding lifting isn't prescribed back-to-back.
   */
  fun computeRecoveryNote(
    sessions: List<WorkoutSession>,
    preferences: UserPreferences,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): RecoveryNote? {
    if (!preferences.recoveryGuidanceEnabled) return null
    val cutoffMs = nowEpochMs - 36L * 3600L * 1000L
    val recentLifts = sessions.filter {
      it.activityType == ActivityType.WEIGHT_TRAINING && it.endedAtEpochMs >= cutoffMs
    }
    if (recentLifts.isEmpty()) return null

    val muscles = recentLifts
      .flatMap { it.resistanceDetails?.exercises.orEmpty() }
      .flatMap { it.muscleGroups }
      .distinct()

    if (muscles.isEmpty()) {
      return RecoveryNote(
        title = "Recovery note (optional)",
        message = "You did a weight session recently. Walking, mobility, or rest are all easy ways to let muscles recover.",
        recentMuscleGroups = emptyList(),
      )
    }

    val labels = muscles.take(3).joinToString(", ") { it.label.lowercase() }
    val hasLower = muscles.any { it == MuscleGroup.QUADS_GLUTES || it == MuscleGroup.HAMSTRINGS_CALVES }
    val hasUpper = muscles.any {
      it == MuscleGroup.CHEST || it == MuscleGroup.BACK || it == MuscleGroup.SHOULDERS || it == MuscleGroup.ARMS
    }

    val suggestionBit = when {
      hasLower && !hasUpper -> "An easy walk, upper body, stretching, or rest could feel good today."
      hasUpper && !hasLower -> "An easy walk, lower body, stretching, or rest could feel good today."
      else -> "Light walking, mobility, or rest give those muscles comfortable space to recover."
    }

    return RecoveryNote(
      title = "Recovery note (optional)",
      message = "Recently trained: $labels. $suggestionBit",
      recentMuscleGroups = muscles,
    )
  }

  /**
   * Produces at most ONE gentle, optional suggestion — or null if disabled or all candidates
   * were dismissed during this interaction.
   * Never recommends catching up on missed workouts and never prescribes heavy back-to-back lifting.
   */
  fun optionalSuggestion(
    sessions: List<WorkoutSession>,
    preferences: UserPreferences,
    dismissedInCurrentInteraction: Set<ActivityType>,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): WorkoutSuggestion? {
    if (!preferences.suggestionsEnabled) return null

    val cutoffMs = nowEpochMs - 24L * 3600L * 1000L
    val liftedRecently = sessions.any {
      it.activityType == ActivityType.WEIGHT_TRAINING && it.endedAtEpochMs >= cutoffMs
    }
    val recentMuscles = sessions
      .filter { it.activityType == ActivityType.WEIGHT_TRAINING && it.endedAtEpochMs >= cutoffMs }
      .flatMap { it.resistanceDetails?.exercises.orEmpty() }
      .flatMap { it.muscleGroups }
      .toSet()

    val candidates = buildList {
      if (liftedRecently) {
        add(
          WorkoutSuggestion(
            activityType = ActivityType.TREADMILL_WALK,
            headline = "Easy 5-minute walk?",
            detail = "Optional gentle movement while muscles recover.",
          ),
        )
        add(
          WorkoutSuggestion(
            activityType = ActivityType.MOBILITY_STRETCHING,
            headline = "Light stretch?",
            detail = "A few quiet minutes of mobility if it sounds nice.",
          ),
        )
        add(
          WorkoutSuggestion(
            activityType = ActivityType.REST,
            headline = "Take a rest day?",
            detail = "Rest is fine too — recovery counts.",
          ),
        )
      } else {
        add(
          WorkoutSuggestion(
            activityType = ActivityType.TREADMILL_WALK,
            headline = "Go for a short walk?",
            detail = "Start with 5 minutes or stop whenever you like.",
          ),
        )
        val split = when {
          MuscleGroup.QUADS_GLUTES in recentMuscles -> ResistanceSplit.UPPER_BODY
          MuscleGroup.CHEST in recentMuscles || MuscleGroup.BACK in recentMuscles -> ResistanceSplit.LOWER_BODY
          else -> ResistanceSplit.FULL_BODY
        }
        add(
          WorkoutSuggestion(
            activityType = ActivityType.WEIGHT_TRAINING,
            headline = "Casual ${split.label.lowercase()} sets?",
            detail = "Optional — pick any exercises you feel like.",
            suggestedSplit = split,
          ),
        )
        add(
          WorkoutSuggestion(
            activityType = ActivityType.MOBILITY_STRETCHING,
            headline = "Easy mobility flow?",
            detail = "No target, just loosening up.",
          ),
        )
      }
    }

    return candidates.firstOrNull { it.activityType !in dismissedInCurrentInteraction }
  }

  /**
   * Returns starting set values for an exercise purely from what the user previously chose.
   * NEVER automatically increases weight or reps!
   */
  fun startingSetForExercise(exercise: ExerciseDefinition): ResistanceSet {
    return ResistanceSet(
      reps = exercise.lastUsedReps ?: 8,
      weightKg = exercise.lastUsedWeightKg ?: 0.0,
    )
  }

  /**
   * Strictly checks whether a gentle notification is permitted.
   * Disabled by default; never repeats/escalates on the same day if ignored; never checks inactivity.
   */
  fun canEmitNotification(
    settings: NotificationSettings,
    type: NotificationKind,
    nowEpochMs: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): Boolean {
    if (!settings.enabled) return false
    val typeEnabled = when (type) {
      NotificationKind.WALK_CHECK_IN -> settings.walkCheckInEnabled
      NotificationKind.MOBILITY_CHECK_IN -> settings.mobilityCheckInEnabled
      NotificationKind.QUIET_CHECK_IN -> settings.quietCheckInEnabled
    }
    if (!typeEnabled) return false

    val localDate = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
    val dayOfWeekValue = localDate.dayOfWeek.value // 1=Mon..7=Sun
    if (settings.selectedDaysOfWeek.isNotEmpty() && dayOfWeekValue !in settings.selectedDaysOfWeek) {
      return false
    }

    // Never send repeated reminders after the user already got one on this date
    val todayKey = localDate.toString()
    if (settings.lastSentDateKey == todayKey) return false

    return true
  }

  fun neutralNotificationCopy(type: NotificationKind): String {
    return when (type) {
      NotificationKind.WALK_CHECK_IN -> WorkupCopy.neutralNotifications.getValue("walk")
      NotificationKind.MOBILITY_CHECK_IN -> WorkupCopy.neutralNotifications.getValue("mobility")
      NotificationKind.QUIET_CHECK_IN -> WorkupCopy.neutralNotifications.getValue("quiet")
    }
  }
}

enum class NotificationKind {
  WALK_CHECK_IN,
  MOBILITY_CHECK_IN,
  QUIET_CHECK_IN,
}
