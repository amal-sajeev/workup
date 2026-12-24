package com.workup.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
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
import com.workup.app.ui.kinetic.PhysicalSlab
import com.workup.app.ui.kinetic.SlabDirection
import com.workup.app.ui.kinetic.SlabVariant
import com.workup.app.ui.kinetic.SubSceneHeader
import com.workup.app.ui.kinetic.SubSceneStickyFooter
import com.workup.app.ui.kinetic.YoutubeTutorialButton
import com.workup.app.ui.theme.LocalAnimationsEnabled
import com.workup.app.ui.theme.LocalKineticPalette
import com.workup.app.ui.theme.WorkupFonts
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

  // Dedicated full-focus Safety Check scene when user taps Unwell?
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
          initialOffsetX = { dir * (it / 2) },
          animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
        ) + fadeIn(tween(160))) togetherWith
          (slideOutHorizontally(
            targetOffsetX = { -dir * (it / 2) },
            animationSpec = tween(180),
          ) + fadeOut(tween(140)))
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
        onCreate = onCreateCustomExercise,
        onBack = { subScene = SessionSubScene.PICK_EXERCISE },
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
  var showNoteInput by remember { mutableStateOf(draft.notes.isNotBlank()) }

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
            fontFamily = WorkupFonts.DelaGothic,
            fontSize = 18.sp,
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

      // Live Readout Slab (compact, zero duplicate Save button)
      PhysicalSlab(
        direction = SlabDirection.LEFT,
        staggerIndex = 0,
        variant = SlabVariant.INK,
        contentPadding = 12.dp,
      ) {
        if (draft.trackingMinimal) {
          Text(
            text = "Moving at your own pace.",
            fontFamily = WorkupFonts.DelaGothic,
            fontSize = 20.sp,
            color = palette.inkHighlight,
          )
        } else {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = ProgressCalculator.formatClock(draft.elapsedSeconds),
              fontFamily = WorkupFonts.JetBrainsMono,
              fontWeight = FontWeight.Bold,
              fontSize = 40.sp,
              color = palette.inkHighlight,
            )
            if (draft.activityType == ActivityType.TREADMILL_WALK) {
              Text(
                text = ProgressCalculator.formatDistance(draft.distanceKm, prefs.distanceUnit),
                fontFamily = WorkupFonts.Anton,
                fontSize = 26.sp,
                color = palette.onInk,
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
            onClick = onTogglePaused,
          )
          KineticButton(
            text = if (draft.trackingMinimal) "NUMBERS" else "HIDE",
            onClick = onToggleMinimalTracking,
          )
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

      // Optional Note Input (collapsed until tapped)
      if (showNoteInput) {
        PhysicalSlab(
          direction = SlabDirection.TOP,
          staggerIndex = 0,
          variant = SlabVariant.WHITE,
          contentPadding = 10.dp,
        ) {
          OutlinedTextField(
            value = draft.notes,
            onValueChange = onUpdateNotes,
            label = { Text("Session note") },
            singleLine = true,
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

    // Sticky Bottom Action Bar (Save / Rest / Discard always 1 tap away without scrolling!)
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
        fontFamily = WorkupFonts.DelaGothic,
        fontSize = 18.sp,
        color = palette.calmRestFg,
      )
      Spacer(Modifier.height(8.dp))
      Text(
        text = WorkupCopy.safetyCheckGuidance,
        fontFamily = WorkupFonts.InterTight,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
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

  val filtered = remember(allExercises, filter, diffFilter) {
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
      .sortedWith(compareByDescending<ExerciseDefinition> { it.isFavourite }.thenBy { it.difficulty.level })
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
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
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Text(
              text = if (ex.isFavourite) "★ ${ex.name}" else ex.name,
              fontFamily = WorkupFonts.InterTight,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 14.5.sp,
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
                fontFamily = WorkupFonts.JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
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
              .background(palette.accentBtnBg)
              .padding(horizontal = 10.dp, vertical = 10.dp),
          ) {
            Text(
              text = "ADD",
              fontFamily = WorkupFonts.Anton,
              fontSize = 12.5.sp,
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
      Column {
        Text("SPEED", fontFamily = WorkupFonts.JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = palette.ink3)
        Text(
          text = ProgressCalculator.formatSpeed(draft.speedKmh, distanceUnit),
          fontFamily = WorkupFonts.Anton,
          fontSize = 24.sp,
          color = palette.ink,
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KineticButton(
          text = "− 0.5",
          onClick = { onUpdateTreadmill(draft.speedKmh - 0.5, null, TreadmillIntensity.CUSTOM, null) },
        )
        KineticButton(
          text = "+ 0.5",
          style = KineticButtonStyle.MINT,
          onClick = { onUpdateTreadmill(draft.speedKmh + 0.5, null, TreadmillIntensity.CUSTOM, null) },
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
      Column {
        Text("INCLINE", fontFamily = WorkupFonts.JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = palette.ink3)
        Text(
          text = String.format(Locale.US, "%.1f %%", draft.inclinePercent),
          fontFamily = WorkupFonts.Anton,
          fontSize = 24.sp,
          color = palette.ink,
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KineticButton(
          text = "− 0.5",
          onClick = { onUpdateTreadmill(null, draft.inclinePercent - 0.5, TreadmillIntensity.CUSTOM, null) },
        )
        KineticButton(
          text = "+ 0.5",
          style = KineticButtonStyle.MINT,
          onClick = { onUpdateTreadmill(null, draft.inclinePercent + 0.5, TreadmillIntensity.CUSTOM, null) },
        )
      }
    }
  }
}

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
  val weightStepKg = if (weightUnit == WeightUnit.LB) 2.26796 else 2.5
  val defMap = remember(allExercises) { allExercises.associateBy { it.id } }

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
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Text(
            text = entry.exerciseName,
            fontFamily = WorkupFonts.DelaGothic,
            fontSize = 15.5.sp,
            color = palette.ink,
            maxLines = 1,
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
          onClick = { onRemoveExercise(exIdx) },
        )
      }

      Spacer(Modifier.height(8.dp))

      entry.sets.forEachIndexed { setIdx, set ->
        if (setIdx > 0) KineticFlatDivider()
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "S${setIdx + 1}",
            fontFamily = WorkupFonts.Anton,
            fontSize = 14.sp,
            color = palette.ink3,
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            KineticButton(
              text = "−",
              onClick = { onUpdateSet(exIdx, setIdx, set.reps, (set.weightKg - weightStepKg).coerceAtLeast(0.0)) },
            )
            Text(
              text = ProgressCalculator.formatWeight(set.weightKg, weightUnit),
              fontFamily = WorkupFonts.JetBrainsMono,
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp,
              color = palette.ink,
            )
            KineticButton(
              text = "+",
              onClick = { onUpdateSet(exIdx, setIdx, set.reps, set.weightKg + weightStepKg) },
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            KineticButton(
              text = "−",
              onClick = { onUpdateSet(exIdx, setIdx, (set.reps - 1).coerceAtLeast(0), set.weightKg) },
            )
            Text(
              text = "${set.reps}r",
              fontFamily = WorkupFonts.JetBrainsMono,
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp,
              color = palette.ink,
            )
            KineticButton(
              text = "+",
              onClick = { onUpdateSet(exIdx, setIdx, set.reps + 1, set.weightKg) },
            )
          }
          KineticButton(
            text = "×",
            style = KineticButtonStyle.SUBTLE,
            onClick = { onRemoveSet(exIdx, setIdx) },
          )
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
