package com.workup.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.workup.app.domain.ActivityType
import com.workup.app.domain.ProgressCalculator
import com.workup.app.domain.ResistanceSplit
import com.workup.app.domain.WorkupCopy
import com.workup.app.ui.WorkupUiState
import com.workup.app.ui.kinetic.KineticButton
import com.workup.app.ui.kinetic.KineticButtonStyle
import com.workup.app.ui.kinetic.KineticFlatDivider
import com.workup.app.ui.kinetic.KineticNavRow
import com.workup.app.ui.kinetic.KineticSectionHeader
import com.workup.app.ui.kinetic.PhysicalSlab
import com.workup.app.ui.kinetic.PowerStartButton
import com.workup.app.ui.kinetic.SlabDirection
import com.workup.app.ui.kinetic.SlabVariant
import com.workup.app.ui.theme.LocalKineticPalette
import com.workup.app.ui.theme.WorkupType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
  state: WorkupUiState,
  onStartOpenWalk: () -> Unit,
  onStartFiveMinWalk: () -> Unit,
  onOpenLogWalk: () -> Unit,
  onOpenWeightStart: () -> Unit,
  onStartResistance: (ResistanceSplit, String?) -> Unit,
  onStartMobility: () -> Unit,
  onChooseRest: () -> Unit,
  onChooseDecideLater: () -> Unit,
  onClearDecideLater: () -> Unit,
  onDismissSuggestion: () -> Unit,
  onOpenProgress: () -> Unit,
  onCloseApp: () -> Unit,
) {
  val palette = LocalKineticPalette.current
  val prefs = state.snapshot.preferences
  val scrollState = rememberScrollState()

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(scrollState)
      .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    KineticSectionHeader(title = state.greeting)

    // 1. Immediate Start Slab (Treadmill walking hero)
    PhysicalSlab(
      direction = SlabDirection.LEFT,
      staggerIndex = 0,
      variant = SlabVariant.MINT,
      contentPadding = 12.dp,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        PowerStartButton(
          label = WorkupCopy.quickWalkCta.uppercase(),
          subLabel = ActivityType.TREADMILL_WALK.displayName.uppercase(),
          onClick = onStartOpenWalk,
          modifier = Modifier
            .weight(1.22f)
            .testTag("start_walk_button"),
        )
        Column(
          modifier = Modifier.weight(0.88f),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          KineticButton(
            text = "5-MIN WALK",
            onClick = onStartFiveMinWalk,
            style = KineticButtonStyle.DEFAULT,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("start_5min_walk_button"),
          )
          KineticButton(
            text = "LOG WALK",
            onClick = onOpenLogWalk,
            style = KineticButtonStyle.SUBTLE,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("open_log_walk_button"),
          )
        }
      }
    }

    // 2. Remaining 4 Required Activity Choices (zero inline form bloat)
    if (state.decideLaterActive) {
      PhysicalSlab(
        direction = SlabDirection.RIGHT,
        staggerIndex = 1,
        variant = SlabVariant.CALM_REST,
      ) {
        Text(
          text = "No decision needed right now.",
          style = WorkupType.CardTitle,
          color = palette.calmRestFg,
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          KineticButton(text = "SHOW ACTIVITIES", onClick = onClearDecideLater)
          KineticButton(text = "LEAVE APP", style = KineticButtonStyle.SUBTLE, onClick = onCloseApp)
        }
      }
    } else {
      PhysicalSlab(
        direction = SlabDirection.RIGHT,
        staggerIndex = 1,
        variant = SlabVariant.WHITE,
        contentPadding = 0.dp,
      ) {
        KineticNavRow(
          title = ActivityType.WEIGHT_TRAINING.displayName,
          cta = "LIFT",
          ctaTestTag = "choice_weights",
          onClick = onOpenWeightStart,
        )
        KineticFlatDivider()
        KineticNavRow(
          title = ActivityType.MOBILITY_STRETCHING.displayName,
          cta = "FLOW",
          ctaTestTag = "choice_mobility",
          onClick = onStartMobility,
        )
        KineticFlatDivider()
        KineticNavRow(
          title = ActivityType.REST.displayName,
          cta = "REST",
          ctaStyle = KineticButtonStyle.MINT,
          ctaTestTag = "choice_rest",
          onClick = onChooseRest,
        )
        KineticFlatDivider()
        KineticNavRow(
          title = "Decide later",
          cta = "LATER",
          ctaStyle = KineticButtonStyle.SUBTLE,
          ctaTestTag = "choice_decide_later",
          onClick = onChooseDecideLater,
        )
      }
    }

    // 3. Optional Dismissible Idea Strip (compact, readable)
    val suggestion = state.currentSuggestion
    if (suggestion != null && !state.decideLaterActive) {
      PhysicalSlab(
        direction = SlabDirection.LEFT,
        staggerIndex = 2,
        variant = SlabVariant.WHITE,
        contentPadding = 12.dp,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = suggestion.headline,
            style = WorkupType.RowTitle,
            color = palette.ink,
            modifier = Modifier.weight(1f),
          )
          KineticButton(
            text = "GO",
            style = KineticButtonStyle.MINT,
            contentDescription = "Try suggestion: ${suggestion.headline}",
            onClick = {
              when (suggestion.activityType) {
                ActivityType.TREADMILL_WALK -> onStartFiveMinWalk()
                ActivityType.WEIGHT_TRAINING -> onStartResistance(
                  suggestion.suggestedSplit ?: ResistanceSplit.OPEN,
                  null,
                )
                ActivityType.MOBILITY_STRETCHING -> onStartMobility()
                ActivityType.REST -> onChooseRest()
              }
            },
          )
          KineticButton(
            text = "NO",
            style = KineticButtonStyle.SUBTLE,
            contentDescription = "Dismiss suggestion",
            onClick = onDismissSuggestion,
            modifier = Modifier.testTag("dismiss_suggestion_button"),
          )
        }
      }
    }

    // 4. Optional Recovery Note (shown only after recent lifting)
    val recovery = state.snapshot.recoveryNote
    if (recovery != null) {
      PhysicalSlab(
        direction = SlabDirection.BOTTOM,
        staggerIndex = 3,
        variant = SlabVariant.CALM_REST,
        contentPadding = 12.dp,
      ) {
        Text(
          text = recovery.message,
          style = WorkupType.Body.copy(fontWeight = FontWeight.Bold),
          color = palette.calmRestFg,
        )
      }
    }

    // 5. Cumulative Totals Strip (tappable -> Progress)
    val prog = state.snapshot.progress
    PhysicalSlab(
      direction = SlabDirection.BOTTOM,
      staggerIndex = 3,
      variant = SlabVariant.INK,
      contentPadding = 12.dp,
      onClick = onOpenProgress,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CumulativeMiniStat(
          label = "WALK",
          value = ProgressCalculator.formatDuration(prog.totalWalkingSeconds),
          accent = palette.inkHighlight,
        )
        CumulativeMiniStat(
          label = "DIST",
          value = ProgressCalculator.formatDistance(prog.totalWalkingDistanceKm, prefs.distanceUnit),
          accent = palette.onInk,
        )
        CumulativeMiniStat(
          label = "SESSIONS",
          value = "${prog.walkingSessionCount + prog.resistanceSessionCount + prog.mobilitySessionCount}",
          accent = palette.inkHighlight,
        )
      }
    }
  }
}

@Composable
private fun CumulativeMiniStat(
  label: String,
  value: String,
  accent: Color,
) {
  val palette = LocalKineticPalette.current
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = label,
      style = WorkupType.DataLabel,
      color = palette.onInk2,
    )
    Text(
      text = value,
      style = WorkupType.DataMetric,
      color = accent,
    )
  }
}
