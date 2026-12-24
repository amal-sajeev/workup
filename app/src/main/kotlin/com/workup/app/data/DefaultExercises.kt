package com.workup.app.data

import com.workup.app.domain.ExerciseDefinition
import com.workup.app.domain.ExerciseDifficulty
import com.workup.app.domain.MuscleGroup
import com.workup.app.domain.ResistanceSplit
import com.workup.app.domain.WorkoutRoutine

/**
 * Curated 30-exercise resistance catalog spanning Beginner, Intermediate, and Advanced difficulty
 * ratings, each paired with a verified short YouTube form tutorial (ATHLEAN-X & form specialists).
 */
object DefaultExercises {

  val builtinExercises: List<ExerciseDefinition> = listOf(
    // ---- Chest ----
    ExerciseDefinition(
      id = "ex_pushups",
      name = "Incline / Floor Push-Ups",
      muscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.ARMS),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/At8PRTDDhrU",
    ),
    ExerciseDefinition(
      id = "ex_db_press",
      name = "Dumbbell Chest Press",
      muscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.ARMS),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/q--6_PuEV_c",
    ),
    ExerciseDefinition(
      id = "ex_incline_db_press",
      name = "Incline Dumbbell Press",
      muscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.ARMS),
      difficulty = ExerciseDifficulty.INTERMEDIATE,
      tutorialUrl = "https://www.youtube.com/shorts/Bc_BTtk8J88",
    ),
    ExerciseDefinition(
      id = "ex_chest_fly",
      name = "Dumbbell Chest Fly",
      muscleGroups = listOf(MuscleGroup.CHEST),
      difficulty = ExerciseDifficulty.INTERMEDIATE,
      tutorialUrl = "https://www.youtube.com/shorts/ozAhti8BK6s",
    ),
    ExerciseDefinition(
      id = "ex_dips",
      name = "Chest / Tricep Dips",
      muscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.ARMS, MuscleGroup.SHOULDERS),
      difficulty = ExerciseDifficulty.ADVANCED,
      tutorialUrl = "https://www.youtube.com/shorts/9llvBAV4RHI",
    ),

    // ---- Back ----
    ExerciseDefinition(
      id = "ex_lat_pull",
      name = "Lat Pulldown / Band Pull",
      muscleGroups = listOf(MuscleGroup.BACK, MuscleGroup.ARMS),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/Oa1ta2lU3ZI",
    ),
    ExerciseDefinition(
      id = "ex_seated_row",
      name = "Seated Cable / Band Row",
      muscleGroups = listOf(MuscleGroup.BACK, MuscleGroup.ARMS),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/qD1WZ5pSuvk",
    ),
    ExerciseDefinition(
      id = "ex_face_pull",
      name = "Cable / Band Face Pull",
      muscleGroups = listOf(MuscleGroup.BACK, MuscleGroup.SHOULDERS),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/sHSY0Ao8QHs",
    ),
    ExerciseDefinition(
      id = "ex_db_row",
      name = "One-Arm Dumbbell Row",
      muscleGroups = listOf(MuscleGroup.BACK, MuscleGroup.ARMS),
      difficulty = ExerciseDifficulty.INTERMEDIATE,
      tutorialUrl = "https://www.youtube.com/shorts/q65uDGJ9ZPs",
    ),
    ExerciseDefinition(
      id = "ex_pullups",
      name = "Pull-Ups / Assisted Pull-Ups",
      muscleGroups = listOf(MuscleGroup.BACK, MuscleGroup.ARMS, MuscleGroup.CORE),
      difficulty = ExerciseDifficulty.ADVANCED,
      tutorialUrl = "https://www.youtube.com/shorts/--xpa4zE0TQ",
    ),

    // ---- Shoulders ----
    ExerciseDefinition(
      id = "ex_lat_raise",
      name = "Lateral Raises",
      muscleGroups = listOf(MuscleGroup.SHOULDERS),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/Kl3LEzQ5Zqs",
    ),
    ExerciseDefinition(
      id = "ex_rear_delt",
      name = "Rear Delt Reverse Fly",
      muscleGroups = listOf(MuscleGroup.SHOULDERS, MuscleGroup.BACK),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/7tgx6QHB0-A",
    ),
    ExerciseDefinition(
      id = "ex_ohp",
      name = "Seated Overhead Press",
      muscleGroups = listOf(MuscleGroup.SHOULDERS, MuscleGroup.ARMS),
      difficulty = ExerciseDifficulty.INTERMEDIATE,
      tutorialUrl = "https://www.youtube.com/shorts/egxa3qaYwNA",
    ),

    // ---- Arms ----
    ExerciseDefinition(
      id = "ex_bicep_curl",
      name = "Dumbbell Bicep Curls",
      muscleGroups = listOf(MuscleGroup.ARMS),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/VCw_uIxW8WE",
    ),
    ExerciseDefinition(
      id = "ex_hammer_curl",
      name = "Dumbbell Hammer Curls",
      muscleGroups = listOf(MuscleGroup.ARMS),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/lmIo_gVE8T4",
    ),
    ExerciseDefinition(
      id = "ex_tricep_ext",
      name = "Tricep Pushdown / Extension",
      muscleGroups = listOf(MuscleGroup.ARMS),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/IKQ_bKGT3LQ",
    ),
    ExerciseDefinition(
      id = "ex_overhead_tri",
      name = "Overhead Tricep Extension",
      muscleGroups = listOf(MuscleGroup.ARMS),
      difficulty = ExerciseDifficulty.INTERMEDIATE,
      tutorialUrl = "https://www.youtube.com/shorts/9LnuSq9D49w",
    ),

    // ---- Quads & Glutes ----
    ExerciseDefinition(
      id = "ex_glute_bridge",
      name = "Glute Bridge",
      muscleGroups = listOf(MuscleGroup.QUADS_GLUTES, MuscleGroup.HAMSTRINGS_CALVES),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/LEdVLzF6kR0",
    ),
    ExerciseDefinition(
      id = "ex_goblet_squat",
      name = "Goblet Squat",
      muscleGroups = listOf(MuscleGroup.QUADS_GLUTES, MuscleGroup.CORE),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/lRYBbchqxtI",
    ),
    ExerciseDefinition(
      id = "ex_leg_press",
      name = "Leg Press",
      muscleGroups = listOf(MuscleGroup.QUADS_GLUTES),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/TiUJA6Hunr0",
    ),
    ExerciseDefinition(
      id = "ex_reverse_lunge",
      name = "Reverse Lunges",
      muscleGroups = listOf(MuscleGroup.QUADS_GLUTES, MuscleGroup.HAMSTRINGS_CALVES),
      difficulty = ExerciseDifficulty.INTERMEDIATE,
      tutorialUrl = "https://www.youtube.com/shorts/71VE3ssaJuQ",
    ),
    ExerciseDefinition(
      id = "ex_split_squat",
      name = "Bulgarian Split Squat",
      muscleGroups = listOf(MuscleGroup.QUADS_GLUTES, MuscleGroup.HAMSTRINGS_CALVES),
      difficulty = ExerciseDifficulty.ADVANCED,
      tutorialUrl = "https://www.youtube.com/shorts/o7yFuIR9XVU",
    ),

    // ---- Hamstrings & Calves ----
    ExerciseDefinition(
      id = "ex_calf_raise",
      name = "Standing Calf Raises",
      muscleGroups = listOf(MuscleGroup.HAMSTRINGS_CALVES),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/oYCBXsoBpt8",
    ),
    ExerciseDefinition(
      id = "ex_hip_thrust",
      name = "Hip Thrust",
      muscleGroups = listOf(MuscleGroup.QUADS_GLUTES, MuscleGroup.HAMSTRINGS_CALVES),
      difficulty = ExerciseDifficulty.INTERMEDIATE,
      tutorialUrl = "https://www.youtube.com/shorts/_Gk_FuJURwA",
    ),
    ExerciseDefinition(
      id = "ex_rdl",
      name = "Romanian Deadlift",
      muscleGroups = listOf(MuscleGroup.HAMSTRINGS_CALVES, MuscleGroup.QUADS_GLUTES),
      difficulty = ExerciseDifficulty.INTERMEDIATE,
      tutorialUrl = "https://www.youtube.com/shorts/FA-Lj34jOPI",
    ),

    // ---- Core & Carries ----
    ExerciseDefinition(
      id = "ex_dead_bug",
      name = "Dead Bug / Core Hold",
      muscleGroups = listOf(MuscleGroup.CORE),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/cbcGYNPNmg0",
    ),
    ExerciseDefinition(
      id = "ex_plank",
      name = "Forearm Plank",
      muscleGroups = listOf(MuscleGroup.CORE),
      difficulty = ExerciseDifficulty.BEGINNER,
      tutorialUrl = "https://www.youtube.com/shorts/v25dawSzRTM",
    ),
    ExerciseDefinition(
      id = "ex_pallof_press",
      name = "Pallof Press",
      muscleGroups = listOf(MuscleGroup.CORE),
      difficulty = ExerciseDifficulty.INTERMEDIATE,
      tutorialUrl = "https://www.youtube.com/shorts/aqh6L6s3ZhI",
    ),
    ExerciseDefinition(
      id = "ex_farmers_walk",
      name = "Farmer's Carry",
      muscleGroups = listOf(MuscleGroup.CORE, MuscleGroup.ARMS, MuscleGroup.BACK),
      difficulty = ExerciseDifficulty.INTERMEDIATE,
      tutorialUrl = "https://www.youtube.com/shorts/1uOs1hP3u4A",
    ),
    ExerciseDefinition(
      id = "ex_hanging_knee",
      name = "Hanging Knee / Leg Raise",
      muscleGroups = listOf(MuscleGroup.CORE),
      difficulty = ExerciseDifficulty.ADVANCED,
      tutorialUrl = "https://www.youtube.com/shorts/155cGWBbWEA",
    ),
  )

  val starterRoutines: List<WorkoutRoutine> = listOf(
    WorkoutRoutine(
      id = "routine_upper_easy",
      name = "Simple Upper Body",
      split = ResistanceSplit.UPPER_BODY,
      exerciseIds = listOf("ex_db_press", "ex_db_row", "ex_ohp", "ex_face_pull"),
      notes = "Optional starting template — edit, reorder, or ignore anytime.",
    ),
    WorkoutRoutine(
      id = "routine_lower_easy",
      name = "Simple Lower Body",
      split = ResistanceSplit.LOWER_BODY,
      exerciseIds = listOf("ex_goblet_squat", "ex_rdl", "ex_glute_bridge", "ex_calf_raise"),
      notes = "Optional starting template — adjust weights and reps however you prefer.",
    ),
    WorkoutRoutine(
      id = "routine_full_easy",
      name = "Short Full Body",
      split = ResistanceSplit.FULL_BODY,
      exerciseIds = listOf("ex_goblet_squat", "ex_db_press", "ex_lat_pull", "ex_dead_bug"),
      notes = "Quick 4-move mix when you feel like touching a bit of everything.",
    ),
  )
}
