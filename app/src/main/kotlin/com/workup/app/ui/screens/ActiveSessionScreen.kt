package com.workup.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workup.app.domain.ActiveSessionDraft
import com.workup.app.domain.ActivityType
import com.workup.app.domain.DistanceUnit
import com.workup.app.domain.ExerciseDefinition
import com.workup.app.domain.ExerciseDifficulty
import com.workup.app.domain.MuscleGroup
import com.workup.app.domain.ProgressCalculator
import com.workup.app.domain.TreadmillIntensity
import com.workup.app.domain.WeightUnit
import com.workup.app.domain.WorkupCopy
import com.workup.app.ui.WorkupUiState
import com.workup.app.ui.kinetic.DifficultyBadge
import com.workup.app.ui.kinetic.KineticButton
import com.workup.app.ui.kinetic.KineticButtonStyle
import com.workup.app.ui.kinetic.KineticChip
import com.workup.app.ui.kinetic.KineticFlatDivider
import com.workup.app.ui.kinetic.KineticSectionHeader
import com.workup.app.ui.kinetic.KineticTextField
import com.workup.app.ui.kinetic.PhysicalSlab
import com.workup.app.ui.kinetic.SlabDirection
import com.workup.app.ui.kinetic.SlabVariant
import com.workup.app.ui.kinetic.SubSceneHeader
import com.workup.app.ui.kinetic.SubSceneStickyFooter
import com.workup.app.ui.kinetic.YoutubeTutorialButton
import com.workup.app.ui.theme.LocalAnimationsEnabled
import com.workup.app.ui.theme.LocalKineticPalette
import com.workup.app.ui.theme.WorkupFonts
import com.workup.app.ui.theme.WorkupType
import java.util.Locale

private enum class SessionSubScene {
  MAIN,
  PICK_EXERCISE,
  CUSTOM_EXERCISE,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveSessionScreen(
  state: WorkupUiState,
  draft: ActiveSessionDraft,
  onTogglePaused: () -> Unit,
  onToggleMinimalTracking: () -> Unit,
  onToggleRestTimer: () -> Unit,
  onResetRestTimer: () -> Unit,
  onUpdateTreadmill: (speedKmh: Double?, incline: Double?, intensity: TreadmillIntensity?, distKm: Double?) -> Unit,
  onContinueAfterFiveMin: () -> Unit,
  onAddExercise: (ExerciseDefinition) -> Unit,
  onCreateCustomExercise: (name: String, muscles: List<MuscleGroup>, difficulty: ExerciseDifficulty) -> Unit,
  onOpenTutorial: (String) -> Unit,
  onRemoveExercise: (Int) -> Unit,
  onAddSet: (Int) -> Unit,
  onUpdateSet: (exerciseIdx: Int, setIdx: Int, reps: Int, weightKg: Double) -> Unit,
  onRemoveSet: (exerciseIdx: Int, setIdx: Int) -> Unit,
  onToggleMobilityArea: (String) -> Unit,
  onUpdateNotes: (String) -> Unit,
  onOpenSafetyCheck: () -> Unit,
  onDismissSafetyCheck: () -> Unit,
  onSaveSession: (stoppedForDiscomfort: Boolean) -> Unit,
  onAbandonSession: (switchToRest: Boolean) -> Unit,
) {
  val animationsEnabled = LocalAnimationsEnabled.current
  var subScene by remember { mutableStateOf(SessionSubScene.MAIN) }

  if (state.showSafetySheet) {
    SafetyCheckScene(
      onStopAndRest = { onAbandonSession(true) },
      onSaveSoFar = { onSaveSession(true) },
      onDismiss = onDismissSafetyCheck,
    )
    return
  }

  BackHandler(enabled = subScene != SessionSubScene.MAIN) {
    subScene = when (subScene) {
      SessionSubScene.CUSTOM_EXERCISE -> SessionSubScene.PICK_EXERCISE
      SessionSubScene.PICK_EXERCISE -> SessionSubScene.MAIN
      SessionSubScene.MAIN -> SessionSubScene.MAIN
    }
  }

  AnimatedContent(
    targetState = subScene,
    transitionSpec = {
      if (animationsEnabled) {
        val pushing = targetState.ordinal >= initialState.ordinal
        val dir = if (pushing) 1 else -1
        (slideInHorizontally(
          initialOffsetX = { dir * (it / 3) },
          animationSpec = tween(180),
        ) + fadeIn(tween(150))) togetherWith
          (slideOutHorizontally(
            targetOffsetX = { -dir * (it / 4) },
            animationSpec = tween(150),
          ) + fadeOut(tween(120)))
      } else {
        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
      }
    },
    label = "activeSessionSubScene",
  ) { scene ->
    when (scene) {
      SessionSubScene.MAIN -> ActiveSessionMainView(
        state = state,
        draft = draft,
        onTogglePaused = onTogglePaused,
        onToggleMinimalTracking = onToggleMinimalTracking,
        onToggleRestTimer = onToggleRestTimer,
        onResetRestTimer = onResetRestTimer,
        onUpdateTreadmill = onUpdateTreadmill,
        onContinueAfterFiveMin = onContinueAfterFiveMin,
        onOpenPickExercise = { subScene = SessionSubScene.PICK_EXERCISE },
        onOpenCustomExercise = { subScene = SessionSubScene.CUSTOM_EXERCISE },
        onOpenTutorial = onOpenTutorial,
        onRemoveExercise = onRemoveExercise,
        onAddSet = onAddSet,
        onUpdateSet = onUpdateSet,
        onRemoveSet = onRemoveSet,
        onToggleMobilityArea = onToggleMobilityArea,
        onUpdateNotes = onUpdateNotes,
        onOpenSafetyCheck = onOpenSafetyCheck,
        onSaveSession = onSaveSession,
        onAbandonSession = onAbandonSession,
      )

      SessionSubScene.PICK_EXERCISE -> PickExerciseScene(
        allExercises = state.snapshot.exercises,
        onSelectExercise = {
          onAddExercise(it)
          subScene = SessionSubScene.MAIN
        },
        onOpenCustomExercise = { subScene = SessionSubScene.CUSTOM_EXERCISE },
        onOpenTutorial = onOpenTutorial,
        onBack = { subScene = SessionSubScene.MAIN },
      )

      SessionSubScene.CUSTOM_EXERCISE -> CustomExerciseScene(
        onCreate = { name, muscles, diff ->
          onCreateCustomExercise(name, muscles, diff)
        },
        onBack = { subScene = SessionSubScene.MAIN },
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveSessionMainView(
  state: WorkupUiState,
  draft: ActiveSessionDraft,
  onTogglePaused: () -> Unit,
  onToggleMinimalTracking: () -> Unit,
  onToggleRestTimer: () -> Unit,
  onResetRestTimer: () -> Unit,
  onUpdateTreadmill: (speedKmh: Double?, incline: Double?, intensity: TreadmillIntensity?, distKm: Double?) -> Unit,
  onContinueAfterFiveMin: () -> Unit,
  onOpenPickExercise: () -> Unit,
  onOpenCustomExercise: () -> Unit,
  onOpenTutorial: (String) -> Unit,
  onRemoveExercise: (Int) -> Unit,
  onAddSet: (Int) -> Unit,
  onUpdateSet: (exerciseIdx: Int, setIdx: Int, reps: Int, weightKg: Double) -> Unit,
  onRemoveSet: (exerciseIdx: Int, setIdx: Int) -> Unit,
  onToggleMobilityArea: (String) -> Unit,
  onUpdateNotes: (String) -> Unit,
  onOpenSafetyCheck: () -> Unit,
  onSaveSession: (stoppedForDiscomfort: Boolean) -> Unit,
  onAbandonSession: (switchToRest: Boolean) -> Unit,
) {
  val palette = LocalKineticPalette.current
  val prefs = state.snapshot.preferences
  var showNoteInput by rememberSaveable { mutableStateOf(draft.notes.isNotBlank()) }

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
      KineticSectionHeader(
        title = draft.routineName ?: draft.activityType.displayName,
        trailingText = if (draft.isRunning) "LIVE" else "PAUSED",
      )

      // Single non-repeating optional 5-minute cue
      if (state.showKeepGoingCue) {
        PhysicalSlab(
          direction = SlabDirection.TOP,
          variant = SlabVariant.MINT,
        ) {
          Text(
            text = WorkupCopy.keepGoingPrompt,
            style = WorkupType.CardTitle,
            color = palette.ink,
          )
          Spacer(Modifier.height(10.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KineticButton(text = "KEEP GOING", onClick = onContinueAfterFiveMin)
            KineticButton(
              text = WorkupCopy.saveSessionCta.uppercase(),
              style = KineticButtonStyle.PRIMARY,
              onClick = { onSaveSession(false) },
            )
          }
        }
      }

      // Live Readout Slab with clear PAUSED cue + optional calm rest stopwatch for lifting
      PhysicalSlab(
        direction = SlabDirection.LEFT,
        staggerIndex = 0,
        variant = SlabVariant.INK,
        contentPadding = 12.dp,
      ) {
        if (draft.trackingMinimal) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Moving at your own pace.",
              style = WorkupType.CardTitle,
              color = palette.inkHighlight,
              modifier = Modifier.weight(1f),
            )
            if (!draft.isRunning) {
              PausedBadge()
            }
          }
        } else {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = ProgressCalculator.formatClock(draft.elapsedSeconds),
                  style = WorkupType.DataHero,
                  color = palette.inkHighlight,
                )
                if (!draft.isRunning) {
                  PausedBadge()
                }
              }
            }
            if (draft.activityType == ActivityType.TREADMILL_WALK) {
              Text(
                text = ProgressCalculator.formatDistance(draft.distanceKm, prefs.distanceUnit),
                style = WorkupType.DataDisplay,
                color = palette.onInk,
              )
            }
          }
        }

        // Optional calm passive rest stopwatch during weight training
        if (draft.activityType == ActivityType.WEIGHT_TRAINING && (state.restTimerRunning || state.restTimerSeconds > 0L)) {
          Spacer(Modifier.height(8.dp))
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(palette.bandBg)
              .border(1.2.dp, palette.inkHighlight)
              .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "REST STOPWATCH  ${ProgressCalculator.formatClock(state.restTimerSeconds)}",
              style = WorkupType.DataValue,
              color = palette.inkHighlight,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              KineticButton(
                text = if (state.restTimerRunning) "STOP" else "START",
                style = KineticButtonStyle.MINT,
                onClick = onToggleRestTimer,
              )
              KineticButton(
                text = "RESET",
                style = KineticButtonStyle.SUBTLE,
                onClick = onResetRestTimer,
              )
            }
          }
        }

        Spacer(Modifier.height(10.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          KineticButton(
            text = if (draft.isRunning) "PAUSE" else "RESUME",
            style = if (!draft.isRunning) KineticButtonStyle.MINT else KineticButtonStyle.DEFAULT,
            onClick = onTogglePaused,
          )
          KineticButton(
            text = if (draft.trackingMinimal) "NUMBERS" else "HIDE",
            onClick = onToggleMinimalTracking,
          )
          if (draft.activityType == ActivityType.WEIGHT_TRAINING && !state.restTimerRunning && state.restTimerSeconds == 0L) {
            KineticButton(
              text = "REST TIMER",
              style = KineticButtonStyle.DEFAULT,
              onClick = onToggleRestTimer,
            )
          }
          KineticButton(
            text = if (showNoteInput) "HIDE NOTE" else "NOTE",
            style = if (draft.notes.isNotBlank()) KineticButtonStyle.MINT else KineticButtonStyle.DEFAULT,
            onClick = { showNoteInput = !showNoteInput },
          )
          KineticButton(
            text = "UNWELL?",
            style = KineticButtonStyle.SUBTLE,
            onClick = onOpenSafetyCheck,
            modifier = Modifier.testTag("safety_check_button"),
          )
        }
      }

      // Optional Note Input (sharp KineticTextField)
      if (showNoteInput) {
        PhysicalSlab(
          direction = SlabDirection.TOP,
          staggerIndex = 0,
          variant = SlabVariant.WHITE,
          contentPadding = 10.dp,
        ) {
          KineticTextField(
            value = draft.notes,
            onValueChange = onUpdateNotes,
            label = "Session note",
            placeholder = "Optional note...",
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }

      // Activity Controls
      when (draft.activityType) {
        ActivityType.TREADMILL_WALK -> {
          TreadmillControlsSlab(
            draft = draft,
            distanceUnit = prefs.distanceUnit,
            onUpdateTreadmill = onUpdateTreadmill,
          )
        }

        ActivityType.WEIGHT_TRAINING -> {
          ResistanceSessionSlabs(
            draft = draft,
            allExercises = state.snapshot.exercises,
            weightUnit = prefs.weightUnit,
            onOpenPickExercise = onOpenPickExercise,
            onOpenCustomExercise = onOpenCustomExercise,
            onOpenTutorial = onOpenTutorial,
            onRemoveExercise = onRemoveExercise,
            onAddSet = onAddSet,
            onUpdateSet = onUpdateSet,
            onRemoveSet = onRemoveSet,
          )
        }

        ActivityType.MOBILITY_STRETCHING -> {
          PhysicalSlab(
            direction = SlabDirection.RIGHT,
            staggerIndex = 1,
            variant = SlabVariant.WHITE,
          ) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              WorkupCopy.mobilityFocusOptions.forEach { area ->
                KineticChip(
                  label = area,
                  selected = area in draft.mobilityAreas,
                  onClick = { onToggleMobilityArea(area) },
                )
              }
            }
          }
        }

        ActivityType.REST -> Unit
      }
    }

    // Sticky Bottom Action Bar
    SubSceneStickyFooter {
      KineticButton(
        text = WorkupCopy.saveSessionCta.uppercase(),
        style = KineticButtonStyle.PRIMARY,
        onClick = { onSaveSession(false) },
        modifier = Modifier
          .weight(1.3f)
          .testTag("quick_save_session_button"),
      )
      KineticButton(
        text = "REST",
        style = KineticButtonStyle.MINT,
        onClick = { onAbandonSession(true) },
      )
      KineticButton(
        text = "DISCARD",
        style = KineticButtonStyle.SUBTLE,
        onClick = { onAbandonSession(false) },
      )
    }
  }
}

@Composable
private fun PausedBadge() {
  val palette = LocalKineticPalette.current
  Box(
    modifier = Modifier
      .background(palette.stingerTagBg)
      .border(1.5.dp, palette.inkHighlight)
      .padding(horizontal = 8.dp, vertical = 4.dp),
  ) {
    Text(
      text = "PAUSED",
      style = WorkupType.DataLabel,
      color = palette.stingerTagFg,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SafetyCheckScene(
  onStopAndRest: () -> Unit,
  onSaveSoFar: () -> Unit,
  onDismiss: () -> Unit,
) {
  val palette = LocalKineticPalette.current

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    SubSceneHeader(title = "Check in", onBack = onDismiss)

    PhysicalSlab(
      direction = SlabDirection.TOP,
      staggerIndex = 0,
      variant = SlabVariant.CALM_REST,
    ) {
      Text(
        text = WorkupCopy.safetyCheckHeadline,
        style = WorkupType.CardTitle,
        color = palette.calmRestFg,
      )
      Spacer(Modifier.height(8.dp))
      Text(
        text = WorkupCopy.safetyCheckGuidance,
        style = WorkupType.Body,
        color = palette.calmRestFg,
      )
      Spacer(Modifier.height(14.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        KineticButton(
          text = "STOP & REST",
          style = KineticButtonStyle.PRIMARY,
          onClick = onStopAndRest,
        )
        KineticButton(
          text = "SAVE SO FAR",
          style = KineticButtonStyle.MINT,
          onClick = onSaveSoFar,
        )
        KineticButton(
          text = "BACK TO SESSION",
          style = KineticButtonStyle.SUBTLE,
          onClick = onDismiss,
        )
      }
    }
  }
}

private enum class PickerMuscleFilter(val label: String) {
  ALL("All"),
  UPPER("Upper"),
  LOWER("Lower"),
  CORE("Core"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickExerciseScene(
  allExercises: List<ExerciseDefinition>,
  onSelectExercise: (ExerciseDefinition) -> Unit,
  onOpenCustomExercise: () -> Unit,
  onOpenTutorial: (String) -> Unit,
  onBack: () -> Unit,
) {
  val palette = LocalKineticPalette.current
  var filter by remember { mutableStateOf(PickerMuscleFilter.ALL) }
  var diffFilter by remember { mutableStateOf<ExerciseDifficulty?>(null) }
  var searchQuery by rememberSaveable { mutableStateOf("") }

  val filtered = remember(allExercises, filter, diffFilter, searchQuery) {
    val q = searchQuery.trim().lowercase(Locale.US)
    allExercises
      .filter { ex ->
        when (filter) {
          PickerMuscleFilter.ALL -> true
          PickerMuscleFilter.UPPER -> ex.muscleGroups.any {
            it == MuscleGroup.CHEST || it == MuscleGroup.BACK || it == MuscleGroup.SHOULDERS || it == MuscleGroup.ARMS
          }
          PickerMuscleFilter.LOWER -> ex.muscleGroups.any {
            it == MuscleGroup.QUADS_GLUTES || it == MuscleGroup.HAMSTRINGS_CALVES
          }
          PickerMuscleFilter.CORE -> MuscleGroup.CORE in ex.muscleGroups
        }
      }
      .filter { diffFilter == null || it.difficulty == diffFilter }
      .filter { ex ->
        q.isEmpty() || ex.name.lowercase(Locale.US).contains(q) ||
          ex.muscleGroups.any { it.label.lowercase(Locale.US).contains(q) || it.shortCode.lowercase(Locale.US).contains(q) }
      }
      .sortedWith(compareByDescending<ExerciseDefinition> { it.isFavourite }.thenBy { it.difficulty.level })
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    SubSceneHeader(
      title = "Add exercise",
      onBack = onBack,
      trailingContent = {
        KineticButton(
          text = "+ CUSTOM",
          style = KineticButtonStyle.MINT,
          onClick = onOpenCustomExercise,
        )
      },
    )

    KineticTextField(
      value = searchQuery,
      onValueChange = { searchQuery = it },
      label = "Search exercises",
      placeholder = "Type a movement or muscle...",
      trailingClear = true,
      modifier = Modifier.fillMaxWidth(),
    )

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      PickerMuscleFilter.entries.forEach { f ->
        KineticChip(label = f.label, selected = filter == f, onClick = { filter = f })
      }
    }

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      KineticChip(label = "Any level", selected = diffFilter == null, onClick = { diffFilter = null })
      ExerciseDifficulty.entries.forEach { diff ->
        KineticChip(label = diff.label, selected = diffFilter == diff, onClick = { diffFilter = diff })
      }
    }

    LazyColumn(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .border(2.dp, palette.border)
        .background(palette.plateWhite),
    ) {
      itemsIndexed(filtered, key = { _, ex -> ex.id }) { idx, ex ->
        if (idx > 0) KineticFlatDivider()
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelectExercise(ex) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = if (ex.isFavourite) "★ ${ex.name}" else ex.name,
              style = WorkupType.RowTitle,
              color = palette.ink,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              DifficultyBadge(difficulty = ex.difficulty)
              Text(
                text = ex.muscleGroups.joinToString(" • ") { it.shortCode },
                style = WorkupType.DataLabel,
                color = palette.ink2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          YoutubeTutorialButton(
            url = ex.resolvedTutorialUrl(),
            onClickOpen = onOpenTutorial,
          )
          Box(
            modifier = Modifier
              .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
              .background(palette.accentBtnBg)
              .border(1.5.dp, palette.border)
              .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "ADD",
              style = WorkupType.Button,
              color = palette.accentBtnFg,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TreadmillControlsSlab(
  draft: ActiveSessionDraft,
  distanceUnit: DistanceUnit,
  onUpdateTreadmill: (speedKmh: Double?, incline: Double?, intensity: TreadmillIntensity?, distKm: Double?) -> Unit,
) {
  val palette = LocalKineticPalette.current
  // Clean unit-native 0.5 step (0.5 km/h in KM, 0.5 mph = 0.80467 km/h in MI)
  val speedStepKmh = if (distanceUnit == DistanceUnit.MI) 0.5 / ProgressCalculator.KM_TO_MI else 0.5

  PhysicalSlab(
    direction = SlabDirection.RIGHT,
    staggerIndex = 1,
    variant = SlabVariant.WHITE,
    contentPadding = 12.dp,
  ) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      TreadmillIntensity.entries.forEach { preset ->
        KineticChip(
          label = preset.label,
          selected = draft.intensity == preset,
          onClick = {
            if (preset == TreadmillIntensity.CUSTOM || preset == TreadmillIntensity.OPEN) {
              onUpdateTreadmill(null, null, preset, null)
            } else {
              onUpdateTreadmill(preset.defaultSpeedKmh, preset.defaultInclinePercent, preset, null)
            }
          },
        )
      }
    }

    Spacer(Modifier.height(10.dp))
    KineticFlatDivider()
    Spacer(Modifier.height(10.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("SPEED", style = WorkupType.DataLabel, color = palette.ink3)
        Text(
          text = ProgressCalculator.formatSpeed(draft.speedKmh, distanceUnit),
          style = WorkupType.DataMetric,
          color = palette.ink,
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KineticButton(
          text = "− 0.5",
          contentDescription = "Decrease speed by 0.5 ${ProgressCalculator.speedUnitLabel(distanceUnit)}",
          onClick = { onUpdateTreadmill(draft.speedKmh - speedStepKmh, null, TreadmillIntensity.CUSTOM, null) },
        )
        KineticButton(
          text = "+ 0.5",
          style = KineticButtonStyle.MINT,
          contentDescription = "Increase speed by 0.5 ${ProgressCalculator.speedUnitLabel(distanceUnit)}",
          onClick = { onUpdateTreadmill(draft.speedKmh + speedStepKmh, null, TreadmillIntensity.CUSTOM, null) },
        )
      }
    }

    Spacer(Modifier.height(10.dp))
    KineticFlatDivider()
    Spacer(Modifier.height(10.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("INCLINE", style = WorkupType.DataLabel, color = palette.ink3)
        Text(
          text = String.format(Locale.US, "%.1f %%", draft.inclinePercent),
          style = WorkupType.DataMetric,
          color = palette.ink,
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KineticButton(
          text = "− 0.5",
          contentDescription = "Decrease incline by 0.5 percent",
          onClick = { onUpdateTreadmill(null, draft.inclinePercent - 0.5, TreadmillIntensity.CUSTOM, null) },
        )
        KineticButton(
          text = "+ 0.5",
          style = KineticButtonStyle.MINT,
          contentDescription = "Increase incline by 0.5 percent",
          onClick = { onUpdateTreadmill(null, draft.inclinePercent + 0.5, TreadmillIntensity.CUSTOM, null) },
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResistanceSessionSlabs(
  draft: ActiveSessionDraft,
  allExercises: List<ExerciseDefinition>,
  weightUnit: WeightUnit,
  onOpenPickExercise: () -> Unit,
  onOpenCustomExercise: () -> Unit,
  onOpenTutorial: (String) -> Unit,
  onRemoveExercise: (Int) -> Unit,
  onAddSet: (Int) -> Unit,
  onUpdateSet: (exerciseIdx: Int, setIdx: Int, reps: Int, weightKg: Double) -> Unit,
  onRemoveSet: (exerciseIdx: Int, setIdx: Int) -> Unit,
) {
  val palette = LocalKineticPalette.current
  val weightStepKg = if (weightUnit == WeightUnit.LB) ProgressCalculator.unitToKg(5.0, WeightUnit.LB) else 2.5
  val stepLabel = if (weightUnit == WeightUnit.LB) "5" else "2.5"
  val defMap = remember(allExercises) { allExercises.associateBy { it.id } }

  // Tracks which (exerciseIdx, setIdx) currently has inline numeric weight entry expanded
  var editingWeightKey by remember { mutableStateOf<Pair<Int, Int>?>(null) }
  var weightInputText by remember { mutableStateOf("") }

  PhysicalSlab(
    direction = SlabDirection.RIGHT,
    staggerIndex = 1,
    variant = SlabVariant.WHITE,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      KineticButton(
        text = "+ EXERCISE",
        style = KineticButtonStyle.MINT,
        onClick = onOpenPickExercise,
        modifier = Modifier
          .weight(1f)
          .testTag("active_add_exercise_button"),
      )
      KineticButton(
        text = "+ CUSTOM",
        style = KineticButtonStyle.SUBTLE,
        onClick = onOpenCustomExercise,
        modifier = Modifier.weight(1f),
      )
    }
  }

  draft.exerciseLogs.forEachIndexed { exIdx, entry ->
    val def = defMap[entry.exerciseId]
    val tutorialUrl = def?.resolvedTutorialUrl() ?: ExerciseDefinition(
      id = entry.exerciseId,
      name = entry.exerciseName,
      muscleGroups = entry.muscleGroups,
    ).resolvedTutorialUrl()
    PhysicalSlab(
      direction = if (exIdx % 2 == 0) SlabDirection.LEFT else SlabDirection.RIGHT,
      staggerIndex = 0,
      variant = SlabVariant.WHITE,
      contentPadding = 12.dp,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = entry.exerciseName,
            style = WorkupType.CardTitle,
            color = palette.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          if (def != null) {
            DifficultyBadge(difficulty = def.difficulty)
          }
        }
        YoutubeTutorialButton(
          url = tutorialUrl,
          onClickOpen = onOpenTutorial,
        )
        KineticButton(
          text = "×",
          style = KineticButtonStyle.SUBTLE,
          contentDescription = "Remove ${entry.exerciseName}",
          onClick = {
            editingWeightKey = null
            onRemoveExercise(exIdx)
          },
        )
      }

      Spacer(Modifier.height(10.dp))

      entry.sets.forEachIndexed { setIdx, set ->
        if (setIdx > 0) KineticFlatDivider()
        val key = exIdx to setIdx
        val isEditingWeight = editingWeightKey == key

        // Spacious 2-line physical set block — zero horizontal overflow on 320-411dp phones & 1.3x font scale!
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          // Line 1: Set tag + Tappable Weight readout (tap to type exact number) + Reps readout + Remove
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier = Modifier
                .background(palette.bandBg)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
              Text(
                text = "S${setIdx + 1}",
                fontFamily = WorkupFonts.Anton,
                fontSize = 14.sp,
                color = palette.inkHighlight,
              )
            }
            Box(
              modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 44.dp)
                .background(if (isEditingWeight) palette.plateMint else palette.panelElevated)
                .border(1.5.dp, if (isEditingWeight) palette.slashAccent else palette.border)
                .clickable(role = Role.Button) {
                  if (isEditingWeight) {
                    editingWeightKey = null
                  } else {
                    val displayVal = ProgressCalculator.kgToUnit(set.weightKg, weightUnit)
                    weightInputText = if (displayVal == 0.0) "" else String.format(Locale.US, "%.1f", displayVal)
                    editingWeightKey = key
                  }
                }
                .semantics { contentDescription = "Set ${setIdx + 1} weight ${ProgressCalculator.formatWeight(set.weightKg, weightUnit)}. Tap to type weight." }
                .padding(horizontal = 10.dp, vertical = 8.dp),
              contentAlignment = Alignment.CenterStart,
            ) {
              Text(
                text = "${ProgressCalculator.formatWeight(set.weightKg, weightUnit)}  •  ${set.reps} reps",
                style = WorkupType.DataValue,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            KineticButton(
              text = "×",
              style = KineticButtonStyle.SUBTLE,
              contentDescription = "Remove set ${setIdx + 1}",
              onClick = {
                if (isEditingWeight) editingWeightKey = null
                onRemoveSet(exIdx, setIdx)
              },
            )
          }

          // Optional inline numeric weight keypad + quick-add chips (tap readout above to open)
          if (isEditingWeight) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .background(palette.panelElevated)
                .border(1.5.dp, palette.border)
                .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                KineticTextField(
                  value = weightInputText,
                  onValueChange = { weightInputText = it },
                  label = "Weight (${weightUnit.symbol})",
                  placeholder = "0.0",
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                  modifier = Modifier.weight(1f),
                )
                KineticButton(
                  text = "SET",
                  style = KineticButtonStyle.PRIMARY,
                  onClick = {
                    val parsed = weightInputText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    onUpdateSet(exIdx, setIdx, set.reps, ProgressCalculator.unitToKg(parsed, weightUnit))
                    editingWeightKey = null
                  },
                )
              }
              val quickBumps = if (weightUnit == WeightUnit.LB) listOf(5.0, 10.0, 25.0) else listOf(2.5, 5.0, 10.0)
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                quickBumps.forEach { bump ->
                  val label = if (bump % 1.0 == 0.0) "+${bump.toInt()} ${weightUnit.symbol}" else "+$bump ${weightUnit.symbol}"
                  KineticChip(
                    label = label,
                    selected = false,
                    onClick = {
                      val nextKg = set.weightKg + ProgressCalculator.unitToKg(bump, weightUnit)
                      onUpdateSet(exIdx, setIdx, set.reps, nextKg)
                      val nextDisp = ProgressCalculator.kgToUnit(nextKg, weightUnit)
                      weightInputText = String.format(Locale.US, "%.1f", nextDisp)
                    },
                  )
                }
              }
            }
          }

          // Line 2: Dedicated roomy Weight stepper + Reps stepper (48dp touch targets, zero cramping)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              KineticButton(
                text = "−$stepLabel",
                contentDescription = "Decrease weight by $stepLabel ${weightUnit.symbol}",
                onClick = { onUpdateSet(exIdx, setIdx, set.reps, (set.weightKg - weightStepKg).coerceAtLeast(0.0)) },
                modifier = Modifier.weight(1f),
              )
              KineticButton(
                text = "+$stepLabel",
                style = KineticButtonStyle.MINT,
                contentDescription = "Increase weight by $stepLabel ${weightUnit.symbol}",
                onClick = { onUpdateSet(exIdx, setIdx, set.reps, set.weightKg + weightStepKg) },
                modifier = Modifier.weight(1f),
              )
            }
            Row(
              modifier = Modifier.weight(1f),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              KineticButton(
                text = "−1r",
                contentDescription = "Decrease reps by 1",
                onClick = { onUpdateSet(exIdx, setIdx, (set.reps - 1).coerceAtLeast(0), set.weightKg) },
                modifier = Modifier.weight(1f),
              )
              KineticButton(
                text = "+1r",
                style = KineticButtonStyle.MINT,
                contentDescription = "Increase reps by 1",
                onClick = { onUpdateSet(exIdx, setIdx, set.reps + 1, set.weightKg) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }

      Spacer(Modifier.height(6.dp))
      KineticButton(
        text = "+ SET",
        style = KineticButtonStyle.MINT,
        onClick = { onAddSet(exIdx) },
      )
    }
  }
}
