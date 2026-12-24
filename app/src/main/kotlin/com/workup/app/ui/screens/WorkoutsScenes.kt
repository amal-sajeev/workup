package com.workup.app.ui.screens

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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workup.app.domain.ExerciseDefinition
import com.workup.app.domain.ExerciseDifficulty
import com.workup.app.domain.MuscleGroup
import com.workup.app.domain.ResistanceSplit
import com.workup.app.domain.WorkoutRoutine
import com.workup.app.ui.WorkupUiState
import com.workup.app.ui.kinetic.DifficultyBadge
import com.workup.app.ui.kinetic.KineticButton
import com.workup.app.ui.kinetic.KineticButtonStyle
import com.workup.app.ui.kinetic.KineticChip
import com.workup.app.ui.kinetic.KineticFlatDivider
import com.workup.app.ui.kinetic.KineticNavRow
import com.workup.app.ui.kinetic.PhysicalSlab
import com.workup.app.ui.kinetic.PowerStartButton
import com.workup.app.ui.kinetic.SlabDirection
import com.workup.app.ui.kinetic.SlabVariant
import com.workup.app.ui.kinetic.SubSceneHeader
import com.workup.app.ui.kinetic.SubSceneStickyFooter
import com.workup.app.ui.kinetic.YoutubeTutorialButton
import com.workup.app.ui.theme.LocalKineticPalette
import com.workup.app.ui.theme.WorkupFonts
import java.util.Locale
import java.util.UUID

/**
 * Dedicated manual walk logging scene (keeps Home clean and scroll-free).
 */
@Composable
fun LogWalkScene(
  defaultSpeedKmh: Double,
  defaultIncline: Double,
  onSave: (durationSec: Long, speedKmh: Double, incline: Double, notes: String) -> Unit,
  onBack: () -> Unit,
) {
  var minutesText by remember { mutableStateOf("5") }
  var speedText by remember { mutableStateOf(String.format(Locale.US, "%.1f", defaultSpeedKmh)) }
  var inclineText by remember { mutableStateOf(String.format(Locale.US, "%.1f", defaultIncline)) }
  var noteText by remember { mutableStateOf("") }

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
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      SubSceneHeader(title = "Log a walk", onBack = onBack)

      PhysicalSlab(
        direction = SlabDirection.LEFT,
        staggerIndex = 0,
        variant = SlabVariant.WHITE,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = minutesText,
            onValueChange = { minutesText = it },
            label = { Text("Minutes") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = speedText,
            onValueChange = { speedText = it },
            label = { Text("km/h") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = inclineText,
            onValueChange = { inclineText = it },
            label = { Text("Incline %") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
          value = noteText,
          onValueChange = { noteText = it },
          label = { Text("Note (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    SubSceneStickyFooter {
      KineticButton(
        text = "SAVE WALK",
        style = KineticButtonStyle.PRIMARY,
        onClick = {
          val mins = minutesText.toDoubleOrNull()?.coerceAtLeast(0.1) ?: 2.0
          val spd = speedText.toDoubleOrNull()?.coerceIn(0.5, 20.0) ?: defaultSpeedKmh
          val inc = inclineText.toDoubleOrNull()?.coerceIn(0.0, 20.0) ?: defaultIncline
          onSave((mins * 60.0).toLong().coerceAtLeast(1L), spd, inc, noteText)
          onBack()
        },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("save_log_walk_button"),
      )
    }
  }
}

/**
 * Dedicated Weight Training launcher scene from Home -> Weight training.
 * One-tap Open Session, quick splits, saved routines, or jump straight to Custom Workout Builder.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeightStartScene(
  state: WorkupUiState,
  onStartResistance: (ResistanceSplit, String?) -> Unit,
  onOpenNewRoutine: () -> Unit,
  onOpenWorkoutsHub: () -> Unit,
  onBack: () -> Unit,
) {
  val palette = LocalKineticPalette.current

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    SubSceneHeader(title = "Weight training", onBack = onBack)

    // 1. Immediate open session + splits
    PhysicalSlab(
      direction = SlabDirection.LEFT,
      staggerIndex = 0,
      variant = SlabVariant.MINT,
    ) {
      PowerStartButton(
        label = "START OPEN LIFT",
        subLabel = "NO PLAN NEEDED",
        onClick = { onStartResistance(ResistanceSplit.OPEN, null) },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("start_open_lift_button"),
      )
      Spacer(Modifier.height(10.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        KineticButton(
          text = "UPPER",
          onClick = { onStartResistance(ResistanceSplit.UPPER_BODY, null) },
        )
        KineticButton(
          text = "LOWER",
          onClick = { onStartResistance(ResistanceSplit.LOWER_BODY, null) },
        )
        KineticButton(
          text = "FULL BODY",
          onClick = { onStartResistance(ResistanceSplit.FULL_BODY, null) },
        )
      }
    }

    // 2. Saved workouts + Create custom workout
    PhysicalSlab(
      direction = SlabDirection.RIGHT,
      staggerIndex = 1,
      variant = SlabVariant.WHITE,
      contentPadding = 0.dp,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Workouts",
          fontFamily = WorkupFonts.DelaGothic,
          fontSize = 16.sp,
          color = palette.ink,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          KineticButton(
            text = "+ CUSTOM",
            style = KineticButtonStyle.MINT,
            onClick = onOpenNewRoutine,
            modifier = Modifier.testTag("weight_start_new_workout_button"),
          )
          KineticButton(
            text = "MANAGE",
            style = KineticButtonStyle.SUBTLE,
            onClick = onOpenWorkoutsHub,
          )
        }
      }

      if (state.snapshot.routines.isEmpty()) {
        KineticFlatDivider()
        Text(
          text = "No saved workouts yet.",
          fontFamily = WorkupFonts.InterTight,
          fontWeight = FontWeight.SemiBold,
          fontSize = 14.sp,
          color = palette.ink2,
          modifier = Modifier.padding(14.dp),
        )
      } else {
        val sorted = remember(state.snapshot.routines) {
          state.snapshot.routines.sortedByDescending { it.isFavourite }
        }
        sorted.forEach { routine ->
          KineticFlatDivider()
          KineticNavRow(
            title = if (routine.isFavourite) "★ ${routine.name}" else routine.name,
            detail = "${routine.split.label} • ${routine.exerciseIds.size} moves",
            cta = "GO",
            ctaStyle = KineticButtonStyle.MINT,
            onClick = { onStartResistance(routine.split, routine.id) },
          )
        }
      }
    }
  }
}

/**
 * Dedicated Weight Workouts hub scene (from LOG -> Weight workouts).
 * Zero exercise-chip clutter: lists saved routines cleanly and delegates creation/editing
 * and the exercise library to focused nested scenes.
 */
@Composable
fun WorkoutsHubScene(
  state: WorkupUiState,
  onStartRoutine: (ResistanceSplit, String) -> Unit,
  onOpenNewRoutine: () -> Unit,
  onEditRoutine: (String) -> Unit,
  onOpenExerciseLibrary: () -> Unit,
  onBack: () -> Unit,
) {
  val palette = LocalKineticPalette.current

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    SubSceneHeader(title = "Weight workouts", onBack = onBack)

    // Action bar: Create custom workout OR browse Exercise Library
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
          text = "+ NEW WORKOUT",
          style = KineticButtonStyle.PRIMARY,
          onClick = onOpenNewRoutine,
          modifier = Modifier
            .weight(1f)
            .testTag("new_workout_button"),
        )
        KineticButton(
          text = "EXERCISES (${state.snapshot.exercises.size})",
          style = KineticButtonStyle.DEFAULT,
          onClick = onOpenExerciseLibrary,
          modifier = Modifier
            .weight(1f)
            .testTag("open_exercises_button"),
        )
      }
    }

    // Saved Routines (clean 2-button rows: EDIT + GO, zero crowded icon triplets)
    PhysicalSlab(
      direction = SlabDirection.RIGHT,
      staggerIndex = 1,
      variant = SlabVariant.WHITE,
      contentPadding = 0.dp,
    ) {
      if (state.snapshot.routines.isEmpty()) {
        Text(
          text = "No saved workouts yet.",
          fontFamily = WorkupFonts.InterTight,
          fontWeight = FontWeight.SemiBold,
          fontSize = 14.sp,
          color = palette.ink2,
          modifier = Modifier.padding(14.dp),
        )
      } else {
        val sorted = remember(state.snapshot.routines) {
          state.snapshot.routines.sortedByDescending { it.isFavourite }
        }
        sorted.forEachIndexed { idx, routine ->
          if (idx > 0) KineticFlatDivider()
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onEditRoutine(routine.id) }
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = if (routine.isFavourite) "★ ${routine.name}" else routine.name,
                fontFamily = WorkupFonts.InterTight,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${routine.split.label} • ${routine.exerciseIds.size} moves",
                fontFamily = WorkupFonts.JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = palette.ink2,
              )
            }
            KineticButton(
              text = "EDIT",
              style = KineticButtonStyle.SUBTLE,
              onClick = { onEditRoutine(routine.id) },
            )
            KineticButton(
              text = "GO",
              style = KineticButtonStyle.MINT,
              onClick = { onStartRoutine(routine.split, routine.id) },
            )
          }
        }
      }
    }
  }
}

private enum class MuscleFilter(val label: String) {
  ALL("All"),
  UPPER("Upper"),
  LOWER("Lower"),
  CORE("Core"),
}

private fun ExerciseDefinition.matchesFilter(filter: MuscleFilter): Boolean = when (filter) {
  MuscleFilter.ALL -> true
  MuscleFilter.UPPER -> muscleGroups.any {
    it == MuscleGroup.CHEST || it == MuscleGroup.BACK || it == MuscleGroup.SHOULDERS || it == MuscleGroup.ARMS
  }
  MuscleFilter.LOWER -> muscleGroups.any {
    it == MuscleGroup.QUADS_GLUTES || it == MuscleGroup.HAMSTRINGS_CALVES
  }
  MuscleFilter.CORE -> MuscleGroup.CORE in muscleGroups
}

/**
 * Dedicated Custom Weight Workout Builder / Editor scene.
 * Replaces the old inline chip-flood with muscle filters, scannable toggle rows, and a sticky save bar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutineBuilderScene(
  existingRoutine: WorkoutRoutine?,
  exercises: List<ExerciseDefinition>,
  onSaveRoutine: (WorkoutRoutine) -> Unit,
  onDeleteRoutine: (String) -> Unit,
  onOpenCustomExercise: () -> Unit,
  onOpenTutorial: (String) -> Unit,
  onBack: () -> Unit,
) {
  val palette = LocalKineticPalette.current
  var name by remember(existingRoutine?.id) { mutableStateOf(existingRoutine?.name ?: "") }
  var split by remember(existingRoutine?.id) { mutableStateOf(existingRoutine?.split ?: ResistanceSplit.FULL_BODY) }
  var isFav by remember(existingRoutine?.id) { mutableStateOf(existingRoutine?.isFavourite ?: false) }
  var chosenIds by remember(existingRoutine?.id) {
    mutableStateOf(existingRoutine?.exerciseIds?.toSet() ?: emptySet())
  }
  var filter by remember { mutableStateOf(MuscleFilter.ALL) }

  val visibleExercises = remember(exercises, filter) {
    exercises
      .filter { it.matchesFilter(filter) }
      .sortedByDescending { it.isFavourite }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .imePadding(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      SubSceneHeader(
        title = if (existingRoutine == null) "New workout" else "Edit workout",
        onBack = onBack,
        trailingContent = {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (existingRoutine != null) {
              KineticButton(
                text = if (isFav) "★" else "☆",
                style = if (isFav) KineticButtonStyle.MINT else KineticButtonStyle.SUBTLE,
                onClick = { isFav = !isFav },
              )
            }
            KineticButton(
              text = "+ MOVE",
              style = KineticButtonStyle.SUBTLE,
              onClick = onOpenCustomExercise,
            )
          }
        },
      )

      // Compact Name + Split card (stays pinned above the exercise picker list)
      PhysicalSlab(
        direction = SlabDirection.LEFT,
        staggerIndex = 0,
        variant = SlabVariant.WHITE,
        contentPadding = 10.dp,
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Workout name") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("routine_name_input"),
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf(ResistanceSplit.UPPER_BODY, ResistanceSplit.LOWER_BODY, ResistanceSplit.FULL_BODY).forEach { sp ->
            KineticChip(label = sp.label, selected = split == sp, onClick = { split = sp })
          }
        }
      }

      // Muscle filter bar
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        MuscleFilter.entries.forEach { mf ->
          KineticChip(label = mf.label, selected = filter == mf, onClick = { filter = mf })
        }
      }
    }

    // Scannable selectable exercise list (bordered LazyColumn — smooth, compact, zero ragged chip wall!)
    LazyColumn(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 4.dp)
        .border(2.dp, palette.border)
        .background(palette.plateWhite),
      verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
      itemsIndexed(visibleExercises, key = { _, ex -> ex.id }) { idx, ex ->
        val selected = ex.id in chosenIds
        if (idx > 0) KineticFlatDivider()
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) palette.plateMint else palette.plateWhite)
            .clickable {
              chosenIds = if (selected) chosenIds - ex.id else chosenIds + ex.id
            }
            .padding(horizontal = 12.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier = Modifier
              .background(if (selected) palette.chipSelectedBg else palette.subtleBtnBg)
              .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = if (selected) "✓" else "+",
              fontFamily = WorkupFonts.Anton,
              fontSize = 13.sp,
              color = if (selected) palette.chipSelectedFg else palette.subtleBtnFg,
            )
          }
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
            modifier = Modifier.testTag("builder_tutorial_${ex.id}"),
          )
        }
      }
    }

    // Sticky Footer with Save (+ Delete when editing)
    SubSceneStickyFooter {
      if (existingRoutine != null) {
        KineticButton(
          text = "DELETE",
          style = KineticButtonStyle.SUBTLE,
          onClick = {
            onDeleteRoutine(existingRoutine.id)
            onBack()
          },
        )
      }
      KineticButton(
        text = if (existingRoutine == null) {
          "SAVE WORKOUT (${chosenIds.size})"
        } else {
          "UPDATE (${chosenIds.size})"
        },
        style = KineticButtonStyle.PRIMARY,
        enabled = name.isNotBlank() && chosenIds.isNotEmpty(),
        onClick = {
          onSaveRoutine(
            WorkoutRoutine(
              id = existingRoutine?.id ?: "routine_${UUID.randomUUID()}",
              name = name.trim(),
              split = split,
              exerciseIds = chosenIds.toList(),
              isFavourite = isFav,
            ),
          )
          onBack()
        },
        modifier = Modifier
          .weight(1f)
          .testTag("save_routine_button"),
      )
    }
  }
}

/**
 * Dedicated Exercise Library scene with muscle & difficulty filters, favourite toggles,
 * and 1-tap short YouTube form tutorial links.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseLibraryScene(
  exercises: List<ExerciseDefinition>,
  onToggleFavourite: (String) -> Unit,
  onDeleteCustom: (String) -> Unit,
  onOpenCustomExercise: () -> Unit,
  onOpenTutorial: (String) -> Unit,
  onBack: () -> Unit,
) {
  val palette = LocalKineticPalette.current
  var filter by remember { mutableStateOf(MuscleFilter.ALL) }
  var difficultyFilter by remember { mutableStateOf<ExerciseDifficulty?>(null) }

  val filtered = remember(exercises, filter, difficultyFilter) {
    exercises
      .filter { it.matchesFilter(filter) }
      .filter { difficultyFilter == null || it.difficulty == difficultyFilter }
      .sortedWith(compareByDescending<ExerciseDefinition> { it.isFavourite }.thenBy { it.difficulty.level })
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    SubSceneHeader(
      title = "Exercises (${filtered.size})",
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
      MuscleFilter.entries.forEach { mf ->
        KineticChip(label = mf.label, selected = filter == mf, onClick = { filter = mf })
      }
    }

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      KineticChip(
        label = "Any level",
        selected = difficultyFilter == null,
        onClick = { difficultyFilter = null },
      )
      ExerciseDifficulty.entries.forEach { diff ->
        KineticChip(
          label = diff.label,
          selected = difficultyFilter == diff,
          onClick = { difficultyFilter = diff },
        )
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
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Text(
              text = ex.name,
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
            modifier = Modifier.testTag("tutorial_btn_${ex.id}"),
          )
          KineticButton(
            text = if (ex.isFavourite) "★" else "☆",
            style = if (ex.isFavourite) KineticButtonStyle.MINT else KineticButtonStyle.DEFAULT,
            onClick = { onToggleFavourite(ex.id) },
          )
          if (ex.isCustom) {
            KineticButton(
              text = "×",
              style = KineticButtonStyle.SUBTLE,
              onClick = { onDeleteCustom(ex.id) },
            )
          }
        }
      }
    }
  }
}

/**
 * Dedicated Custom Exercise creator scene (reused from Workouts, Routine Builder, and Live Lift).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomExerciseScene(
  onCreate: (name: String, muscles: List<MuscleGroup>, difficulty: ExerciseDifficulty) -> Unit,
  onBack: () -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var muscles by remember { mutableStateOf(setOf(MuscleGroup.BACK)) }
  var difficulty by remember { mutableStateOf(ExerciseDifficulty.BEGINNER) }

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
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      SubSceneHeader(title = "New exercise", onBack = onBack)

      PhysicalSlab(
        direction = SlabDirection.LEFT,
        staggerIndex = 0,
        variant = SlabVariant.WHITE,
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Exercise name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        KineticFlatDivider()
        Spacer(Modifier.height(10.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ExerciseDifficulty.entries.forEach { diff ->
            KineticChip(
              label = diff.label,
              selected = difficulty == diff,
              onClick = { difficulty = diff },
            )
          }
        }
        Spacer(Modifier.height(10.dp))
        KineticFlatDivider()
        Spacer(Modifier.height(10.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          MuscleGroup.entries.forEach { mg ->
            KineticChip(
              label = mg.label,
              selected = mg in muscles,
              onClick = {
                muscles = if (mg in muscles) muscles - mg else muscles + mg
              },
            )
          }
        }
      }
    }

    SubSceneStickyFooter {
      KineticButton(
        text = "ADD EXERCISE",
        style = KineticButtonStyle.PRIMARY,
        enabled = name.isNotBlank(),
        onClick = {
          onCreate(name, muscles.toList(), difficulty)
          onBack()
        },
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}
