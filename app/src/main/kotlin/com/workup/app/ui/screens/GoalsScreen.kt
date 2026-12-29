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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.workup.app.domain.ActivityType
import com.workup.app.domain.DistanceUnit
import com.workup.app.domain.FlexibleGoal
import com.workup.app.domain.GoalMetric
import com.workup.app.domain.GoalWindow
import com.workup.app.domain.ProgressCalculator
import com.workup.app.ui.WorkupUiState
import com.workup.app.ui.kinetic.KineticButton
import com.workup.app.ui.kinetic.KineticButtonStyle
import com.workup.app.ui.kinetic.KineticChip
import com.workup.app.ui.kinetic.KineticFlatDivider
import com.workup.app.ui.kinetic.KineticSectionHeader
import com.workup.app.ui.kinetic.KineticTextField
import com.workup.app.ui.kinetic.PhysicalSlab
import com.workup.app.ui.kinetic.SegmentedGauge
import com.workup.app.ui.kinetic.SlabDirection
import com.workup.app.ui.kinetic.SlabVariant
import com.workup.app.ui.kinetic.SubSceneHeader
import com.workup.app.ui.kinetic.SubSceneStickyFooter
import com.workup.app.ui.theme.LocalKineticPalette
import com.workup.app.ui.theme.WorkupType
import java.util.Locale
import java.util.UUID

/**
 * Clean Goals overview — delegates creating/editing a goal to dedicated GoalEditorScene.
 */
@Composable
fun GoalsScreen(
  state: WorkupUiState,
  onOpenGoalEditor: (goalId: String?) -> Unit,
  onTogglePauseGoal: (String) -> Unit,
  onDeleteGoal: (String) -> Unit,
  onSetGoalsEnabled: (Boolean) -> Unit,
) {
  val palette = LocalKineticPalette.current
  val prefs = state.snapshot.preferences
  val scrollState = rememberScrollState()

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(scrollState)
      .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    KineticSectionHeader(title = "Goals")

    if (!prefs.goalsEnabled) {
      PhysicalSlab(
        direction = SlabDirection.TOP,
        variant = SlabVariant.CALM_REST,
      ) {
        Text(
          text = "Goal tracking is off.",
          style = WorkupType.CardTitle,
          color = palette.calmRestFg,
        )
        Spacer(Modifier.height(10.dp))
        KineticButton(
          text = "ENABLE GOALS",
          style = KineticButtonStyle.MINT,
          onClick = { onSetGoalsEnabled(true) },
        )
      }
      return@Column
    }

    // Action Bar Slab
    PhysicalSlab(
      direction = SlabDirection.LEFT,
      staggerIndex = 0,
      variant = SlabVariant.MINT,
      contentPadding = 12.dp,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        KineticButton(
          text = "+ ADD GOAL",
          style = KineticButtonStyle.PRIMARY,
          onClick = { onOpenGoalEditor(null) },
          modifier = Modifier
            .weight(1f)
            .testTag("add_goal_button"),
        )
        KineticButton(
          text = "DISABLE GOALS",
          style = KineticButtonStyle.SUBTLE,
          onClick = { onSetGoalsEnabled(false) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Existing Goals
    if (state.snapshot.goalReferences.isEmpty()) {
      PhysicalSlab(
        direction = SlabDirection.BOTTOM,
        staggerIndex = 1,
        variant = SlabVariant.WHITE,
      ) {
        Text(
          text = "No goals set. Add a flexible reference anytime — or leave this empty.",
          style = WorkupType.Body,
          color = palette.ink,
        )
      }
    } else {
      state.snapshot.goalReferences.forEachIndexed { idx, ref ->
        val goal = ref.goal
        PhysicalSlab(
          direction = if (idx % 2 == 0) SlabDirection.RIGHT else SlabDirection.LEFT,
          staggerIndex = idx + 1,
          variant = if (goal.paused) SlabVariant.CALM_REST else SlabVariant.WHITE,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = goal.title,
              style = WorkupType.CardTitle,
              color = palette.ink,
              modifier = Modifier.weight(1f),
            )
            Text(
              text = goal.window.label.uppercase(),
              style = WorkupType.DataLabel,
              color = palette.ink2,
            )
          }
          Spacer(Modifier.height(6.dp))
          Text(
            text = ref.displaySummary,
            style = WorkupType.Detail,
            color = palette.ink,
          )
          Spacer(Modifier.height(8.dp))
          SegmentedGauge(
            fraction = ref.gaugeFraction,
            height = 14.dp,
            altTone = goal.paused,
          )
          Spacer(Modifier.height(10.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KineticButton(
              text = "EDIT",
              onClick = { onOpenGoalEditor(goal.id) },
            )
            KineticButton(
              text = if (goal.paused) "RESUME" else "PAUSE",
              style = KineticButtonStyle.MINT,
              onClick = { onTogglePauseGoal(goal.id) },
            )
            KineticButton(
              text = "DELETE",
              style = KineticButtonStyle.SUBTLE,
              onClick = { onDeleteGoal(goal.id) },
              modifier = Modifier.testTag("delete_goal_${goal.id}"),
            )
          }
        }
      }
    }
  }
}

/**
 * Dedicated Flexible Goal Creator / Editor scene with rotation-safe inputs,
 * DistanceUnit conversion for walking distance, and sharp 2000s KineticTextFields.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalEditorScene(
  initial: FlexibleGoal?,
  distanceUnit: DistanceUnit,
  onSave: (FlexibleGoal) -> Unit,
  onBack: () -> Unit,
) {
  fun formatInitialTarget(raw: Double?, m: GoalMetric): String {
    if (raw == null) return ""
    val display = if (m == GoalMetric.WALK_DISTANCE_KM) ProgressCalculator.kmToUnit(raw, distanceUnit) else raw
    return if (display % 1.0 == 0.0) display.toInt().toString() else String.format(Locale.US, "%.1f", display)
  }

  val startMetric = initial?.metric ?: GoalMetric.ANY_MOVEMENT_MINUTES
  var title by rememberSaveable(initial?.id) { mutableStateOf(initial?.title ?: "Weekly movement") }
  var metricName by rememberSaveable(initial?.id) { mutableStateOf(startMetric.name) }
  var windowName by rememberSaveable(initial?.id) { mutableStateOf((initial?.window ?: GoalWindow.WEEKLY).name) }
  var minText by rememberSaveable(initial?.id) {
    mutableStateOf(if (initial != null) formatInitialTarget(initial.minTarget, startMetric) else "20")
  }
  var maxText by rememberSaveable(initial?.id) {
    mutableStateOf(if (initial != null) formatInitialTarget(initial.maxTarget, startMetric) else "60")
  }
  var allowedNames by rememberSaveable(initial?.id) {
    mutableStateOf(
      (initial?.allowedActivities ?: listOf(
        ActivityType.TREADMILL_WALK,
        ActivityType.WEIGHT_TRAINING,
        ActivityType.MOBILITY_STRETCHING,
      )).map { it.name },
    )
  }

  val metric = GoalMetric.valueOf(metricName)
  val window = GoalWindow.valueOf(windowName)
  val allowed = allowedNames.map { ActivityType.valueOf(it) }.toSet()
  val unitDisplay = if (metric == GoalMetric.WALK_DISTANCE_KM) distanceUnit.symbol else metric.unitLabel

  Column(
    modifier = Modifier
      .fillMaxSize()
      .imePadding(),
  ) {
    Column(
      modifier = Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      SubSceneHeader(
        title = if (initial == null) "New goal" else "Edit goal",
        onBack = onBack,
      )

      PhysicalSlab(
        direction = SlabDirection.LEFT,
        staggerIndex = 0,
        variant = SlabVariant.WHITE,
        contentPadding = 12.dp,
      ) {
        KineticTextField(
          value = title,
          onValueChange = { title = it },
          label = "Goal name",
          placeholder = "e.g. Easy weekly walks",
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          KineticTextField(
            value = minText,
            onValueChange = { minText = it },
            label = "Min ($unitDisplay)",
            placeholder = "Optional",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f),
          )
          KineticTextField(
            value = maxText,
            onValueChange = { maxText = it },
            label = "Max ($unitDisplay)",
            placeholder = "Optional",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(Modifier.height(12.dp))
        KineticFlatDivider()
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          GoalMetric.entries.forEach { m ->
            KineticChip(
              label = m.label,
              selected = metric == m,
              onClick = {
                if (m != metric) {
                  val oldUnit = metric.unitLabel
                  metricName = m.name
                  // Avoid carrying nonsensical numbers across incompatible units (e.g. 60 min -> 60 sessions)
                  if (oldUnit != m.unitLabel) {
                    minText = ""
                    maxText = ""
                  }
                }
              },
            )
          }
        }
        Spacer(Modifier.height(10.dp))
        KineticFlatDivider()
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          GoalWindow.entries.forEach { w ->
            KineticChip(label = w.label, selected = window == w, onClick = { windowName = w.name })
          }
        }
        Spacer(Modifier.height(10.dp))
        KineticFlatDivider()
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(
            ActivityType.TREADMILL_WALK,
            ActivityType.WEIGHT_TRAINING,
            ActivityType.MOBILITY_STRETCHING,
          ).forEach { act ->
            KineticChip(
              label = act.displayName,
              selected = act in allowed,
              onClick = {
                val next = if (act in allowed) allowed - act else allowed + act
                if (next.isNotEmpty()) allowedNames = next.map { it.name }
              },
            )
          }
        }
      }
    }

    SubSceneStickyFooter {
      KineticButton(
        text = if (initial == null) "SAVE FLEXIBLE GOAL" else "UPDATE GOAL",
        style = KineticButtonStyle.PRIMARY,
        enabled = title.isNotBlank(),
        onClick = {
          val rawMin = minText.toDoubleOrNull()?.coerceAtLeast(0.0)
          val rawMax = maxText.toDoubleOrNull()?.coerceAtLeast(0.0)
          val storedMin = rawMin?.let {
            if (metric == GoalMetric.WALK_DISTANCE_KM) ProgressCalculator.unitToKm(it, distanceUnit) else it
          }
          val storedMax = rawMax?.let {
            if (metric == GoalMetric.WALK_DISTANCE_KM) ProgressCalculator.unitToKm(it, distanceUnit) else it
          }
          val (finalMin, finalMax) = if (storedMin != null && storedMax != null && storedMin > storedMax) {
            storedMax to storedMin
          } else {
            storedMin to storedMax
          }
          onSave(
            FlexibleGoal(
              id = initial?.id ?: "goal_${UUID.randomUUID()}",
              title = title.trim(),
              metric = metric,
              allowedActivities = allowed.toList(),
              minTarget = finalMin,
              maxTarget = finalMax,
              window = window,
              paused = initial?.paused ?: false,
              createdAtEpochMs = initial?.createdAtEpochMs ?: System.currentTimeMillis(),
            ),
          )
          onBack()
        },
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}
