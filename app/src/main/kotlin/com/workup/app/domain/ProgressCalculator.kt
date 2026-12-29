package com.workup.app.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure cumulative progress and non-judgmental goal reference calculations.
 * Never computes streaks, missed days, penalties, or pass/fail verdicts.
 */
object ProgressCalculator {

  const val KM_TO_MI = 0.621371
  const val KG_TO_LB = 2.20462

  fun kmToUnit(km: Double, unit: DistanceUnit): Double =
    if (unit == DistanceUnit.MI) km * KM_TO_MI else km

  fun unitToKm(value: Double, unit: DistanceUnit): Double =
    if (unit == DistanceUnit.MI) value / KM_TO_MI else value

  fun kgToUnit(kg: Double, unit: WeightUnit): Double =
    if (unit == WeightUnit.LB) kg * KG_TO_LB else kg

  fun unitToKg(value: Double, unit: WeightUnit): Double =
    if (unit == WeightUnit.LB) value / KG_TO_LB else value

  fun speedUnitLabel(unit: DistanceUnit): String =
    if (unit == DistanceUnit.MI) "mph" else "km/h"

  fun computeCumulativeProgress(
    sessions: List<WorkoutSession>,
    nowEpochMs: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): CumulativeProgress {
    var totalWalkSec = 0L
    var totalWalkKm = 0.0
    var totalLiftSec = 0L
    var totalMobilitySec = 0L
    var walkCount = 0
    var liftCount = 0
    var mobilityCount = 0
    var restCount = 0
    var totalSets = 0
    var totalReps = 0
    var totalWeightKg = 0.0
    val exerciseNames = LinkedHashSet<String>()
    val muscleGroupSets = MuscleGroup.entries.associateWith { 0 }.toMutableMap()

    var longestWalkSec = 0L
    var farthestWalkKm = 0.0
    val heaviestByExercise = LinkedHashMap<String, Double>()
    val mostRepsByExercise = LinkedHashMap<String, Int>()

    for (session in sessions) {
      when (session.activityType) {
        ActivityType.TREADMILL_WALK -> {
          walkCount++
          totalWalkSec += session.durationSeconds.coerceAtLeast(0L)
          val dist = session.treadmillDetails?.distanceKm?.coerceAtLeast(0.0) ?: 0.0
          totalWalkKm += dist
          if (session.durationSeconds > longestWalkSec) longestWalkSec = session.durationSeconds
          if (dist > farthestWalkKm) farthestWalkKm = dist
        }
        ActivityType.WEIGHT_TRAINING -> {
          liftCount++
          totalLiftSec += session.durationSeconds.coerceAtLeast(0L)
          val details = session.resistanceDetails
          if (details != null) {
            for (ex in details.exercises) {
              if (ex.exerciseName.isNotBlank()) {
                exerciseNames.add(ex.exerciseName)
              }
              val setCount = ex.sets.size
              for (mg in ex.muscleGroups) {
                muscleGroupSets[mg] = (muscleGroupSets[mg] ?: 0) + setCount
              }
              for (set in ex.sets) {
                totalSets++
                val reps = set.reps.coerceAtLeast(0)
                val weight = set.weightKg.coerceAtLeast(0.0)
                totalReps += reps
                totalWeightKg += weight * reps
                val prevWeight = heaviestByExercise[ex.exerciseName] ?: 0.0
                if (weight > prevWeight) {
                  heaviestByExercise[ex.exerciseName] = weight
                }
                val prevReps = mostRepsByExercise[ex.exerciseName] ?: 0
                if (reps > prevReps) {
                  mostRepsByExercise[ex.exerciseName] = reps
                }
              }
            }
          }
        }
        ActivityType.MOBILITY_STRETCHING -> {
          mobilityCount++
          totalMobilitySec += session.durationSeconds.coerceAtLeast(0L)
        }
        ActivityType.REST -> {
          restCount++
        }
      }
    }

    val pulsePoints = sessions
      .filter { it.activityType != ActivityType.REST }
      .sortedBy { it.startedAtEpochMs }
      .takeLast(12)
      .map { s ->
        SessionPulsePoint(
          activityType = s.activityType,
          durationMinutes = (s.durationSeconds.coerceAtLeast(1L) / 60f),
          durationSeconds = s.durationSeconds.coerceAtLeast(0L),
        )
      }

    val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weeklyBuckets = (3 downTo 0).map { weeksAgo ->
      val start = weekStart.minusWeeks(weeksAgo.toLong())
      val end = start.plusDays(6)
      buildBucket(
        label = if (weeksAgo == 0) "This wk" else start.format(DateTimeFormatter.ofPattern("MMM d", Locale.US)),
        sessions = sessions.filter {
          val d = Instant.ofEpochMilli(it.startedAtEpochMs).atZone(zoneId).toLocalDate()
          !d.isBefore(start) && !d.isAfter(end)
        },
      )
    }

    val monthStart = today.withDayOfMonth(1)
    val monthlyBuckets = (3 downTo 0).map { monthsAgo ->
      val start = monthStart.minusMonths(monthsAgo.toLong())
      val end = start.plusMonths(1).minusDays(1)
      buildBucket(
        label = start.format(DateTimeFormatter.ofPattern("MMM", Locale.US)),
        sessions = sessions.filter {
          val d = Instant.ofEpochMilli(it.startedAtEpochMs).atZone(zoneId).toLocalDate()
          !d.isBefore(start) && !d.isAfter(end)
        },
      )
    }

    return CumulativeProgress(
      totalWalkingSeconds = totalWalkSec,
      totalWalkingDistanceKm = totalWalkKm,
      totalResistanceSeconds = totalLiftSec,
      totalMobilitySeconds = totalMobilitySec,
      walkingSessionCount = walkCount,
      resistanceSessionCount = liftCount,
      mobilitySessionCount = mobilityCount,
      restEntryCount = restCount,
      totalSets = totalSets,
      totalReps = totalReps,
      totalWeightLiftedKg = totalWeightKg,
      exercisesPerformed = exerciseNames.toList(),
      muscleGroupSets = muscleGroupSets,
      recentPulsePoints = pulsePoints,
      personalRecords = PersonalRecords(
        longestWalkSeconds = longestWalkSec,
        farthestWalkKm = farthestWalkKm,
        heaviestWeightByExercise = heaviestByExercise,
        mostRepsByExercise = mostRepsByExercise,
      ),
      weeklyBuckets = weeklyBuckets,
      monthlyBuckets = monthlyBuckets,
      currentWeekMinutes = weeklyBuckets.lastOrNull()?.totalMovementMinutes ?: 0,
      previousWeekMinutes = weeklyBuckets.getOrNull(weeklyBuckets.size - 2)?.totalMovementMinutes ?: 0,
      currentMonthMinutes = monthlyBuckets.lastOrNull()?.totalMovementMinutes ?: 0,
      previousMonthMinutes = monthlyBuckets.getOrNull(monthlyBuckets.size - 2)?.totalMovementMinutes ?: 0,
    )
  }

  private fun buildBucket(label: String, sessions: List<WorkoutSession>): PeriodBucket {
    var walkSec = 0L
    var liftSec = 0L
    var mobilitySec = 0L
    var liftCount = 0
    var mobilityCount = 0
    var totalMovementSec = 0L
    for (s in sessions) {
      when (s.activityType) {
        ActivityType.TREADMILL_WALK -> {
          walkSec += s.durationSeconds.coerceAtLeast(0L)
          totalMovementSec += s.durationSeconds.coerceAtLeast(0L)
        }
        ActivityType.WEIGHT_TRAINING -> {
          liftCount++
          liftSec += s.durationSeconds.coerceAtLeast(0L)
          totalMovementSec += s.durationSeconds.coerceAtLeast(0L)
        }
        ActivityType.MOBILITY_STRETCHING -> {
          mobilityCount++
          mobilitySec += s.durationSeconds.coerceAtLeast(0L)
          totalMovementSec += s.durationSeconds.coerceAtLeast(0L)
        }
        ActivityType.REST -> {
          // Rest is honoured neutrally without lowering or penalising any movement total.
        }
      }
    }
    return PeriodBucket(
      label = label,
      walkMinutes = (walkSec / 60L).toInt(),
      resistanceMinutes = (liftSec / 60L).toInt(),
      mobilityMinutes = (mobilitySec / 60L).toInt(),
      resistanceSessions = liftCount,
      mobilitySessions = mobilityCount,
      totalMovementMinutes = (totalMovementSec / 60L).toInt(),
      walkSeconds = walkSec,
      resistanceSeconds = liftSec,
      mobilitySeconds = mobilitySec,
      totalMovementSeconds = totalMovementSec,
    )
  }

  /**
   * Computes a purely descriptive, non-pass/fail reference view for a user-defined goal.
   */
  fun evaluateGoalReference(
    goal: FlexibleGoal,
    sessions: List<WorkoutSession>,
    distanceUnit: DistanceUnit = DistanceUnit.KM,
    nowEpochMs: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): GoalReferenceProgress {
    val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
    val filteredByWindow = when (goal.window) {
      GoalWindow.FLEXIBLE -> sessions
      GoalWindow.WEEKLY -> {
        val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        sessions.filter {
          !Instant.ofEpochMilli(it.startedAtEpochMs).atZone(zoneId).toLocalDate().isBefore(start)
        }
      }
      GoalWindow.MONTHLY -> {
        val start = today.withDayOfMonth(1)
        sessions.filter {
          !Instant.ofEpochMilli(it.startedAtEpochMs).atZone(zoneId).toLocalDate().isBefore(start)
        }
      }
    }

    val allowed = goal.allowedActivities.toSet()
    val matching = filteredByWindow.filter { it.activityType in allowed }

    val rawValue: Double = when (goal.metric) {
      GoalMetric.WALK_MINUTES -> matching
        .filter { it.activityType == ActivityType.TREADMILL_WALK }
        .sumOf { it.durationSeconds } / 60.0
      GoalMetric.WALK_DISTANCE_KM -> {
        val km = matching
          .filter { it.activityType == ActivityType.TREADMILL_WALK }
          .sumOf { it.treadmillDetails?.distanceKm ?: 0.0 }
        if (distanceUnit == DistanceUnit.MI) km * 0.621371 else km
      }
      GoalMetric.WALK_SESSIONS -> matching
        .count { it.activityType == ActivityType.TREADMILL_WALK }
        .toDouble()
      GoalMetric.RESISTANCE_SESSIONS -> matching
        .count { it.activityType == ActivityType.WEIGHT_TRAINING }
        .toDouble()
      GoalMetric.ANY_MOVEMENT_SESSIONS -> matching
        .count { it.activityType != ActivityType.REST }
        .toDouble()
      GoalMetric.ANY_MOVEMENT_MINUTES -> matching
        .filter { it.activityType != ActivityType.REST }
        .sumOf { it.durationSeconds } / 60.0
    }

    val unitText = if (goal.metric == GoalMetric.WALK_DISTANCE_KM) distanceUnit.symbol else goal.metric.unitLabel
    val valueFormatted = formatMetricValue(rawValue, goal.metric)
    val convertedMin = goal.minTarget?.let {
      if (goal.metric == GoalMetric.WALK_DISTANCE_KM) kmToUnit(it, distanceUnit) else it
    }
    val convertedMax = goal.maxTarget?.let {
      if (goal.metric == GoalMetric.WALK_DISTANCE_KM) kmToUnit(it, distanceUnit) else it
    }
    val (normMin, normMax) = if (convertedMin != null && convertedMax != null && convertedMin > convertedMax) {
      convertedMax to convertedMin
    } else {
      convertedMin to convertedMax
    }

    val refDenominator = (normMax ?: normMin ?: 0.0).coerceAtLeast(0.0)
    val fraction = if (refDenominator > 0.0) {
      (rawValue / refDenominator).toFloat().coerceIn(0f, 1f)
    } else if (rawValue > 0.0) {
      1f
    } else {
      0f
    }

    val rangeDescription = when {
      normMin != null && normMax != null && normMax > normMin ->
        "reference range ${formatMetricValue(normMin, goal.metric)}–${formatMetricValue(normMax, goal.metric)} $unitText"
      normMin != null ->
        "reference around ${formatMetricValue(normMin, goal.metric)} $unitText"
      normMax != null ->
        "reference up to ${formatMetricValue(normMax, goal.metric)} $unitText"
      else ->
        "open reference"
    }

    val statusPrefix = if (goal.paused) "Paused • " else ""
    val summary = "$statusPrefix$valueFormatted $unitText logged ($rangeDescription)"

    return GoalReferenceProgress(
      goal = goal,
      currentValue = rawValue,
      displaySummary = summary,
      gaugeFraction = fraction,
    )
  }

  private fun formatMetricValue(value: Double, metric: GoalMetric): String {
    return when (metric) {
      GoalMetric.WALK_DISTANCE_KM -> String.format(Locale.US, "%.1f", value)
      GoalMetric.WALK_MINUTES, GoalMetric.ANY_MOVEMENT_MINUTES -> {
        if (value > 0.0 && value < 1.0) String.format(Locale.US, "%.1f", value)
        else value.roundToInt().toString()
      }
      else -> value.roundToInt().toString()
    }
  }

  fun formatDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return when {
      hrs > 0 -> String.format(Locale.US, "%dh %02dm", hrs, mins)
      mins > 0 -> String.format(Locale.US, "%dm %02ds", mins, secs)
      else -> "${secs}s"
    }
  }

  /**
   * Compact chart duration readout that honours sub-minute sessions (e.g. "40s" instead of "0m").
   */
  fun formatCompactChartDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    if (safe == 0L) return "0m"
    if (safe < 60L) return "${safe}s"
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    return if (hrs > 0) "${hrs}h${mins}m" else "${safe / 60}m"
  }

  fun formatClock(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) {
      String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
      String.format(Locale.US, "%02d:%02d", mins, secs)
    }
  }

  fun formatDistance(distanceKm: Double, unit: DistanceUnit): String {
    val value = if (unit == DistanceUnit.MI) distanceKm * 0.621371 else distanceKm
    return String.format(Locale.US, "%.2f %s", value.coerceAtLeast(0.0), unit.symbol)
  }

  fun formatSpeed(speedKmh: Double, unit: DistanceUnit): String {
    val value = if (unit == DistanceUnit.MI) speedKmh * 0.621371 else speedKmh
    val label = if (unit == DistanceUnit.MI) "mph" else "km/h"
    return String.format(Locale.US, "%.1f %s", value.coerceAtLeast(0.0), label)
  }

  fun formatWeight(weightKg: Double, unit: WeightUnit): String {
    val value = if (unit == WeightUnit.LB) weightKg * 2.20462 else weightKg
    return String.format(Locale.US, "%.1f %s", value.coerceAtLeast(0.0), unit.symbol)
  }

  fun estimateDistanceKm(speedKmh: Double, durationSeconds: Long): Double {
    if (speedKmh <= 0.0 || durationSeconds <= 0L) return 0.0
    return speedKmh * (durationSeconds / 3600.0)
  }
}
