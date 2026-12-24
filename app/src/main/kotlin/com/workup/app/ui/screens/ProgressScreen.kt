package com.workup.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workup.app.domain.ActivityType
import com.workup.app.domain.DistanceUnit
import com.workup.app.domain.PeriodBucket
import com.workup.app.domain.ProgressCalculator
import com.workup.app.domain.WeightUnit
import com.workup.app.domain.WorkoutSession
import com.workup.app.ui.WorkupUiState
import com.workup.app.ui.kinetic.EqualizerTrendChart
import com.workup.app.ui.kinetic.KineticButton
import com.workup.app.ui.kinetic.KineticButtonStyle
import com.workup.app.ui.kinetic.KineticChip
import com.workup.app.ui.kinetic.KineticFlatDivider
import com.workup.app.ui.kinetic.KineticNavRow
import com.workup.app.ui.kinetic.KineticSectionHeader
import com.workup.app.ui.kinetic.MuscleRadarWeb
import com.workup.app.ui.kinetic.OrbitalTelemetryDeck
import com.workup.app.ui.kinetic.PhysicalSlab
import com.workup.app.ui.kinetic.SlabDirection
import com.workup.app.ui.kinetic.SlabVariant
import com.workup.app.ui.kinetic.SubSceneHeader
import com.workup.app.ui.kinetic.TelemetryPulseScope
import com.workup.app.ui.theme.LocalKineticPalette
import com.workup.app.ui.theme.WorkupFonts
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class LogVizMode(val label: String) {
  EQ("EQ BARS"),
  RADAR("RADAR"),
  WAVE("WAVE"),
}

/**
 * 2000s Telemetry Cockpit Progress hub.
 * Packs concentric orbital ring, stepped LED meters, and a 3-mode visual switchboard
 * (EQ Bars / Muscle Radar / Pulse Wave) into one compact, zero-scroll overview.
 */
@Composable
fun ProgressScreen(
  state: WorkupUiState,
  onOpenWorkouts: () -> Unit,
  onOpenHistory: () -> Unit,
  onOpenRecords: () -> Unit,
) {
  val palette = LocalKineticPalette.current
  val prefs = state.snapshot.preferences
  val prog = state.snapshot.progress
  val scrollState = rememberScrollState()
  var vizMode by remember { mutableStateOf(LogVizMode.EQ) }
  var trendMode by remember { mutableStateOf("WEEKLY") }

  val prCount = (if (prog.personalRecords.longestWalkSeconds > 0L) 1 else 0) +
    prog.personalRecords.heaviestWeightByExercise.size

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(scrollState)
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    KineticSectionHeader(
      title = "Progress",
      trailingText = "${state.snapshot.sessions.size} SAVED",
    )

    // 1. 2000s Orbital Telemetry Cockpit (replaces plain number grid)
    PhysicalSlab(
      direction = SlabDirection.LEFT,
      staggerIndex = 0,
      variant = SlabVariant.INK,
      contentPadding = 12.dp,
    ) {
      OrbitalTelemetryDeck(
        progress = prog,
        distanceUnit = prefs.distanceUnit,
        weightUnit = prefs.weightUnit,
      )
    }

    // 2. 2000s Visual Telemetry Switchboard (EQ Bars / Muscle Radar / Pulse Wave)
    if (prefs.trendsEnabled) {
      PhysicalSlab(
        direction = SlabDirection.RIGHT,
        staggerIndex = 1,
        variant = SlabVariant.WHITE,
        contentPadding = 12.dp,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            LogVizMode.entries.forEach { mode ->
              KineticChip(
                label = mode.label,
                selected = vizMode == mode,
                onClick = { vizMode = mode },
                modifier = Modifier.testTag("viz_mode_${mode.name.lowercase()}"),
              )
            }
          }
          if (vizMode == LogVizMode.EQ) {
            KineticChip(
              label = if (trendMode == "WEEKLY") "WK" else "MO",
              selected = false,
              onClick = { trendMode = if (trendMode == "WEEKLY") "MONTHLY" else "WEEKLY" },
              modifier = Modifier.testTag("toggle_trend_window"),
            )
          }
        }

        Spacer(Modifier.height(10.dp))

        when (vizMode) {
          LogVizMode.EQ -> {
            val buckets: List<PeriodBucket> =
              if (trendMode == "WEEKLY") prog.weeklyBuckets else prog.monthlyBuckets
            EqualizerTrendChart(buckets = buckets)
            if (prefs.periodComparisonEnabled) {
              Spacer(Modifier.height(6.dp))
              val compText = if (trendMode == "WEEKLY") {
                "This week ${prog.currentWeekMinutes}m  •  Prior ${prog.previousWeekMinutes}m"
              } else {
                "This month ${prog.currentMonthMinutes}m  •  Prior ${prog.previousMonthMinutes}m"
              }
              Text(
                text = compText,
                fontFamily = WorkupFonts.JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                color = palette.ink2,
              )
            }
          }

          LogVizMode.RADAR -> {
            MuscleRadarWeb(muscleGroupSets = prog.muscleGroupSets)
          }

          LogVizMode.WAVE -> {
            TelemetryPulseScope(points = prog.recentPulsePoints)
          }
        }
      }
    }

    // 3. Clean Directory Slab -> Nested Sub-Scenes
    PhysicalSlab(
      direction = SlabDirection.BOTTOM,
      staggerIndex = 2,
      variant = SlabVariant.WHITE,
      contentPadding = 0.dp,
    ) {
      KineticNavRow(
        title = "Weight workouts",
        detail = "${state.snapshot.routines.size} routines • ${state.snapshot.exercises.size} moves",
        cta = "OPEN",
        ctaStyle = KineticButtonStyle.MINT,
        ctaTestTag = "open_workouts_button",
        onClick = onOpenWorkouts,
      )
      KineticFlatDivider()
      KineticNavRow(
        title = "Session history",
        detail = if (state.snapshot.sessions.isEmpty()) "None yet" else "${state.snapshot.sessions.size} saved",
        cta = "VIEW",
        ctaTestTag = "open_history_button",
        onClick = onOpenHistory,
      )
      KineticFlatDivider()
      KineticNavRow(
        title = "Personal records",
        detail = if (prCount == 0) "Walk & lift PRs" else "$prCount recorded",
        cta = "VIEW",
        ctaStyle = KineticButtonStyle.SUBTLE,
        ctaTestTag = "open_records_button",
        onClick = onOpenRecords,
      )
    }
  }
}

/**
 * Dedicated Session History scene with activity filters and LazyColumn.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScene(
  state: WorkupUiState,
  onDeleteSession: (String) -> Unit,
  onBack: () -> Unit,
) {
  val palette = LocalKineticPalette.current
  val prefs = state.snapshot.preferences
  var filter by remember { mutableStateOf<ActivityType?>(null) }

  val filtered = remember(state.snapshot.sessions, filter) {
    if (filter == null) state.snapshot.sessions
    else state.snapshot.sessions.filter { it.activityType == filter }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    SubSceneHeader(
      title = "History",
      onBack = onBack,
      trailingContent = {
        Text(
          text = "${filtered.size} SAVED",
          fontFamily = WorkupFonts.JetBrainsMono,
          fontWeight = FontWeight.Bold,
          fontSize = 11.5.sp,
          color = palette.ink2,
        )
      },
    )

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      KineticChip(label = "All", selected = filter == null, onClick = { filter = null })
      ActivityType.entries.forEach { act ->
        KineticChip(label = act.shortCode, selected = filter == act, onClick = { filter = act })
      }
    }

    if (filtered.isEmpty()) {
      PhysicalSlab(
        direction = SlabDirection.BOTTOM,
        staggerIndex = 0,
        variant = SlabVariant.WHITE,
      ) {
        Text(
          text = "No saved sessions yet.",
          fontFamily = WorkupFonts.InterTight,
          fontWeight = FontWeight.SemiBold,
          fontSize = 14.5.sp,
          color = palette.ink2,
        )
      }
    } else {
      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .border(2.dp, palette.border)
          .background(palette.plateWhite),
      ) {
        itemsIndexed(filtered, key = { _, s -> s.id }) { idx, session ->
          if (idx > 0) KineticFlatDivider()
          SessionHistoryRow(
            session = session,
            distanceUnit = prefs.distanceUnit,
            weightUnit = prefs.weightUnit,
            onDelete = { onDeleteSession(session.id) },
            modifier = Modifier.padding(horizontal = 12.dp),
          )
        }
      }
    }
  }
}

/**
 * Dedicated Personal Records scene.
 */
@Composable
fun RecordsScene(
  state: WorkupUiState,
  onBack: () -> Unit,
) {
  val palette = LocalKineticPalette.current
  val prefs = state.snapshot.preferences
  val prs = state.snapshot.progress.personalRecords

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    SubSceneHeader(title = "Records", onBack = onBack)

    if (prs.longestWalkSeconds == 0L && prs.heaviestWeightByExercise.isEmpty()) {
      PhysicalSlab(
        direction = SlabDirection.LEFT,
        staggerIndex = 0,
        variant = SlabVariant.WHITE,
      ) {
        Text(
          text = "No records yet. Saved walks and lifts appear here automatically.",
          fontFamily = WorkupFonts.InterTight,
          fontWeight = FontWeight.SemiBold,
          fontSize = 14.5.sp,
          color = palette.ink2,
        )
      }
    } else {
      if (prs.longestWalkSeconds > 0L) {
        PhysicalSlab(
          direction = SlabDirection.LEFT,
          staggerIndex = 0,
          variant = SlabVariant.MINT,
        ) {
          Text(
            text = "Walking",
            fontFamily = WorkupFonts.DelaGothic,
            fontSize = 16.sp,
            color = palette.ink,
          )
          Spacer(Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column {
              Text("LONGEST", fontFamily = WorkupFonts.JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = palette.ink2)
              Text(
                text = ProgressCalculator.formatDuration(prs.longestWalkSeconds),
                fontFamily = WorkupFonts.Anton,
                fontSize = 24.sp,
                color = palette.ink,
              )
            }
            Column {
              Text("FARTHEST", fontFamily = WorkupFonts.JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = palette.ink2)
              Text(
                text = ProgressCalculator.formatDistance(prs.farthestWalkKm, prefs.distanceUnit),
                fontFamily = WorkupFonts.Anton,
                fontSize = 24.sp,
                color = palette.ink,
              )
            }
          }
        }
      }

      if (prs.heaviestWeightByExercise.isNotEmpty()) {
        PhysicalSlab(
          direction = SlabDirection.RIGHT,
          staggerIndex = 1,
          variant = SlabVariant.WHITE,
          contentPadding = 0.dp,
        ) {
          prs.heaviestWeightByExercise.entries.forEachIndexed { idx, (exName, maxKg) ->
            if (idx > 0) KineticFlatDivider()
            val mostReps = prs.mostRepsByExercise[exName] ?: 0
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = exName,
                fontFamily = WorkupFonts.InterTight,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.5.sp,
                color = palette.ink,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = "${ProgressCalculator.formatWeight(maxKg, prefs.weightUnit)}  •  ${mostReps}r",
                fontFamily = WorkupFonts.JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                color = palette.ink2,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SessionHistoryRow(
  session: WorkoutSession,
  distanceUnit: DistanceUnit,
  weightUnit: WeightUnit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalKineticPalette.current
  val dateStr = remember(session.startedAtEpochMs) {
    Instant.ofEpochMilli(session.startedAtEpochMs)
      .atZone(ZoneId.systemDefault())
      .format(DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.US))
  }

  val detailLine = when (session.activityType) {
    ActivityType.TREADMILL_WALK -> {
      val td = session.treadmillDetails
      val dur = ProgressCalculator.formatDuration(session.durationSeconds)
      val dist = td?.let { ProgressCalculator.formatDistance(it.distanceKm, distanceUnit) } ?: ""
      "$dur • $dist"
    }
    ActivityType.WEIGHT_TRAINING -> {
      val rd = session.resistanceDetails
      val setCount = rd?.exercises?.sumOf { it.sets.size } ?: 0
      val vol = rd?.exercises?.sumOf { ex -> ex.sets.sumOf { it.weightKg * it.reps } } ?: 0.0
      "${ProgressCalculator.formatDuration(session.durationSeconds)} • $setCount sets • ${
        ProgressCalculator.formatWeight(vol, weightUnit)
      }"
    }
    ActivityType.MOBILITY_STRETCHING -> ProgressCalculator.formatDuration(session.durationSeconds)
    ActivityType.REST -> "Rest"
  }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
      modifier = Modifier
        .background(palette.bandBg)
        .padding(horizontal = 7.dp, vertical = 4.dp),
    ) {
      Text(
        text = session.activityType.shortCode,
        fontFamily = WorkupFonts.Anton,
        fontSize = 12.sp,
        color = palette.inkHighlight,
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = detailLine,
          fontFamily = WorkupFonts.JetBrainsMono,
          fontWeight = FontWeight.Bold,
          fontSize = 12.sp,
          color = palette.ink,
        )
        Text(
          text = dateStr,
          fontFamily = WorkupFonts.JetBrainsMono,
          fontWeight = FontWeight.Bold,
          fontSize = 10.5.sp,
          color = palette.ink2,
        )
      }
      if (session.notes.isNotBlank()) {
        Text(
          text = session.notes,
          fontFamily = WorkupFonts.InterTight,
          fontWeight = FontWeight.SemiBold,
          fontSize = 12.5.sp,
          color = palette.ink2,
        )
      }
    }
    KineticButton(
      text = "×",
      style = KineticButtonStyle.SUBTLE,
      onClick = onDelete,
    )
  }
}
