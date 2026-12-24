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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workup.app.domain.ActivityType
import com.workup.app.domain.FlexibleGoal
import com.workup.app.domain.GoalMetric
import com.workup.app.domain.GoalWindow
import com.workup.app.ui.WorkupUiState
import com.workup.app.ui.kinetic.KineticButton
import com.workup.app.ui.kinetic.KineticButtonStyle
import com.workup.app.ui.kinetic.KineticChip
import com.workup.app.ui.kinetic.KineticFlatDivider
import com.workup.app.ui.kinetic.KineticSectionHeader
import com.workup.app.ui.kinetic.PhysicalSlab
import com.workup.app.ui.kinetic.SegmentedGauge
import com.workup.app.ui.kinetic.SlabDirection
import com.workup.app.ui.kinetic.SlabVariant
import com.workup.app.ui.kinetic.SubSceneHeader
import com.workup.app.ui.kinetic.SubSceneStickyFooter
import com.workup.app.ui.theme.LocalKineticPalette
import com.workup.app.ui.theme.WorkupFonts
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
      .padding(horizontal = 14.dp, vertical = 12.dp),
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
          fontFamily = WorkupFonts.DelaGothic,
          fontSize = 18.sp,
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
          text = "No goals set.",
          fontFamily = WorkupFonts.InterTight,
          fontWeight = FontWeight.Bold,
          fontSize = 14.5.sp,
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
              fontFamily = WorkupFonts.DelaGothic,
              fontSize = 16.sp,
              color = palette.ink,
              modifier = Modifier.weight(1f),
            )
            Text(
              text = goal.window.label.uppercase(),
              fontFamily = WorkupFonts.JetBrainsMono,
              fontWeight = FontWeight.Bold,
              fontSize = 10.sp,
              color = palette.ink2,
            )
          }
          Spacer(Modifier.height(6.dp))
          Text(
            text = ref.displaySummary,
            fontFamily = WorkupFonts.JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp,
            color = palette.ink,
          )
          Spacer(Modifier.height(6.dp))
          SegmentedGauge(
            fraction = ref.gaugeFraction,
            height = 12.dp,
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
 * Dedicated Flexible Goal Creator / Editor scene with pinned Save footer.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalEditorScene(
  initial: FlexibleGoal?,
  onSave: (FlexibleGoal) -> Unit,
  onBack: () -> Unit,
) {
  var title by remember(initial?.id) { mutableStateOf(initial?.title ?: "Weekly movement") }
  var metric by remember(initial?.id) { mutableStateOf(initial?.metric ?: GoalMetric.ANY_MOVEMENT_MINUTES) }
  var window by remember(initial?.id) { mutableStateOf(initial?.window ?: GoalWindow.WEEKLY) }
  var minText by remember(initial?.id) { mutableStateOf(initial?.minTarget?.toString() ?: "20") }
  var maxText by remember(initial?.id) { mutableStateOf(initial?.maxTarget?.toString() ?: "60") }
  var allowed by remember(initial?.id) {
    mutableStateOf(
      initial?.allowedActivities?.toSet() ?: setOf(
        ActivityType.TREADMILL_WALK,
        ActivityType.WEIGHT_TRAINING,
        ActivityType.MOBILITY_STRETCHING,
      ),
    )
  }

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
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = minText,
            onValueChange = { minText = it },
            label = { Text("Min (${metric.unitLabel})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = maxText,
            onValueChange = { maxText = it },
            label = { Text("Max (${metric.unitLabel})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(Modifier.height(10.dp))
        KineticFlatDivider()
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          GoalMetric.entries.forEach { m ->
            KineticChip(label = m.label, selected = metric == m, onClick = { metric = m })
          }
        }
        Spacer(Modifier.height(8.dp))
        KineticFlatDivider()
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          GoalWindow.entries.forEach { w ->
            KineticChip(label = w.label, selected = window == w, onClick = { window = w })
          }
        }
        Spacer(Modifier.height(8.dp))
        KineticFlatDivider()
        Spacer(Modifier.height(8.dp))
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
                if (next.isNotEmpty()) allowed = next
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
          onSave(
            FlexibleGoal(
              id = initial?.id ?: "goal_${UUID.randomUUID()}",
              title = title.trim(),
              metric = metric,
              allowedActivities = allowed.toList(),
              minTarget = minText.toDoubleOrNull()?.coerceAtLeast(0.0),
              maxTarget = maxText.toDoubleOrNull()?.coerceAtLeast(0.0),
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
