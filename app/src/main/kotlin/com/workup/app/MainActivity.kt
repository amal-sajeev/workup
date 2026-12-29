package com.workup.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.workup.app.domain.TreadmillIntensity
import com.workup.app.ui.WorkupSubScene
import com.workup.app.ui.WorkupTab
import com.workup.app.ui.WorkupUiState
import com.workup.app.ui.WorkupViewModel
import com.workup.app.ui.kinetic.CutInTransitionOverlay
import com.workup.app.ui.kinetic.KineticBottomDock
import com.workup.app.ui.kinetic.KineticStageBackdrop
import com.workup.app.ui.kinetic.SkewParallelogramShape
import com.workup.app.ui.kinetic.openExternalTutorialUrl
import com.workup.app.ui.screens.ActiveSessionScreen
import com.workup.app.ui.screens.CustomExerciseScene
import com.workup.app.ui.screens.ExerciseLibraryScene
import com.workup.app.ui.screens.GoalEditorScene
import com.workup.app.ui.screens.GoalsScreen
import com.workup.app.ui.screens.HistoryScene
import com.workup.app.ui.screens.HomeScreen
import com.workup.app.ui.screens.LogWalkScene
import com.workup.app.ui.screens.NotificationsScene
import com.workup.app.ui.screens.PreferencesScene
import com.workup.app.ui.screens.PrivacyDataScene
import com.workup.app.ui.screens.ProgressScreen
import com.workup.app.ui.screens.RecordsScene
import com.workup.app.ui.screens.RoutineBuilderScene
import com.workup.app.ui.screens.SettingsScreen
import com.workup.app.ui.screens.WeightStartScene
import com.workup.app.ui.screens.WorkoutsHubScene
import com.workup.app.ui.theme.LocalAnimationsEnabled
import com.workup.app.ui.theme.LocalKineticPalette
import com.workup.app.ui.theme.WorkupFonts
import com.workup.app.ui.theme.WorkupTheme
import com.workup.app.ui.theme.WorkupType

private sealed interface MainStageKey {
  val depth: Int
  data class Tab(val tab: WorkupTab) : MainStageKey {
    override val depth: Int = 0
  }
  data class Sub(val scene: WorkupSubScene, override val depth: Int) : MainStageKey
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    // Reuse process-scoped repository so config changes never leak SQLiteOpenHelper instances
    val app = application as WorkupApplication
    val vmFactory = WorkupViewModel.Factory(applicationContext, app.repository)

    setContent {
      val vm: WorkupViewModel = viewModel(factory = vmFactory)
      WorkupAppRoot(
        viewModel = vm,
        onCloseApp = { finish() },
      )
    }
  }
}

@Composable
fun WorkupAppRoot(
  viewModel: WorkupViewModel,
  onCloseApp: () -> Unit = {},
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val state by viewModel.uiState.collectAsState()
  val prefs = state.snapshot.preferences

  // Catch up wall-clock live timer & midnight-crossing date buckets immediately on foreground
  DisposableEffect(lifecycleOwner, viewModel) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.onAppForegrounded()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // SAF exporters & importer (100% local user-owned files)
  val jsonExportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(viewModel.exportJson().toByteArray(Charsets.UTF_8))
        }
      }.onSuccess {
        viewModel.showStatusBanner("Exported JSON backup.")
      }.onFailure {
        viewModel.showStatusBanner("Could not write export file.")
      }
    }
  }

  val jsonImportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      val raw = runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
      }.getOrNull()
      if (raw != null) {
        viewModel.importJson(raw, replaceExisting = false)
      } else {
        viewModel.showStatusBanner("Could not read that backup file.")
      }
    }
  }

  val csvExportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/csv"),
  ) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(viewModel.exportCsv().toByteArray(Charsets.UTF_8))
        }
      }.onSuccess {
        viewModel.showStatusBanner("Exported CSV session log.")
      }.onFailure {
        viewModel.showStatusBanner("Could not write CSV file.")
      }
    }
  }

  // Notification permission requested ONLY when user explicitly switches notifications ON
  val notifPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      viewModel.updateNotificationSettings {
        it.copy(enabled = true, walkCheckInEnabled = true)
      }
      viewModel.showStatusBanner("Optional check-ins enabled. Adjust timing anytime.")
    } else {
      viewModel.updateNotificationSettings { it.copy(enabled = false) }
      viewModel.showStatusBanner("Notifications stay off.")
    }
  }

  val onRequestNotificationToggle: (Boolean) -> Unit = { enable ->
    if (!enable) {
      viewModel.updateNotificationSettings { it.copy(enabled = false) }
      viewModel.showStatusBanner("Notifications turned off.")
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (granted) {
        viewModel.updateNotificationSettings {
          it.copy(
            enabled = true,
            walkCheckInEnabled = if (!it.walkCheckInEnabled && !it.mobilityCheckInEnabled && !it.quietCheckInEnabled) true else it.walkCheckInEnabled,
          )
        }
      } else {
        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    } else {
      viewModel.updateNotificationSettings {
        it.copy(
          enabled = true,
          walkCheckInEnabled = if (!it.walkCheckInEnabled && !it.mobilityCheckInEnabled && !it.quietCheckInEnabled) true else it.walkCheckInEnabled,
        )
      }
    }
  }

  val onOpenTutorial: (String) -> Unit = { url ->
    if (!openExternalTutorialUrl(context, url)) {
      viewModel.showStatusBanner("Could not open YouTube tutorial on this device.")
    }
  }

  WorkupTheme(
    themeStyle = prefs.themeStyle,
    animationsEnabled = prefs.animationsEnabled,
  ) {
    WorkupAppShell(
      state = state,
      viewModel = viewModel,
      onCloseApp = onCloseApp,
      onExportJson = { jsonExportLauncher.launch("workup-backup.json") },
      onImportJson = { jsonImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
      onExportCsv = { csvExportLauncher.launch("workup-sessions.csv") },
      onRequestNotificationToggle = onRequestNotificationToggle,
      onOpenTutorial = onOpenTutorial,
    )
  }
}

@Composable
private fun WorkupAppShell(
  state: WorkupUiState,
  viewModel: WorkupViewModel,
  onCloseApp: () -> Unit,
  onExportJson: () -> Unit,
  onImportJson: () -> Unit,
  onExportCsv: () -> Unit,
  onRequestNotificationToggle: (Boolean) -> Unit,
  onOpenTutorial: (String) -> Unit,
) {
  val palette = LocalKineticPalette.current
  val animationsEnabled = LocalAnimationsEnabled.current
  val prefs = state.snapshot.preferences
  val view = LocalView.current
  SideEffect {
    val window = (view.context as? android.app.Activity)?.window
    if (window != null) {
      val controller = WindowCompat.getInsetsController(window, view)
      controller.isAppearanceLightStatusBars = !palette.isDark
      controller.isAppearanceLightNavigationBars = !palette.isDark
    }
  }

  val visibleTabs = remember(prefs.goalsEnabled) {
    buildList {
      add(WorkupTab.HOME)
      add(WorkupTab.PROGRESS)
      if (prefs.goalsEnabled) add(WorkupTab.GOALS)
      add(WorkupTab.SETTINGS)
    }
  }

  val stageKey: MainStageKey = state.currentSubScene?.let {
    MainStageKey.Sub(it, state.subSceneStack.size)
  } ?: MainStageKey.Tab(state.currentTab)

  val currentSub = state.currentSubScene
  val echoWord = when {
    state.activeSession != null -> state.activeSession.activityType.shortCode
    currentSub != null -> when (currentSub) {
      WorkupSubScene.LogWalk -> "WALK"
      WorkupSubScene.WeightStart,
      WorkupSubScene.Workouts,
      is WorkupSubScene.RoutineBuilder,
      WorkupSubScene.ExerciseLibrary,
      WorkupSubScene.CustomExercise,
      -> "LIFT"
      WorkupSubScene.History -> "LOG"
      WorkupSubScene.Records -> "PRS"
      is WorkupSubScene.GoalEditor -> "GOAL"
      WorkupSubScene.Preferences,
      WorkupSubScene.Notifications,
      WorkupSubScene.PrivacyData,
      -> "SETUP"
    }
    else -> state.currentTab.code
  }

  // Honor Android system Back gesture / button cleanly across sub-scenes and tabs
  BackHandler(
    enabled = state.showSafetySheet ||
      (state.activeSession == null && state.subSceneStack.isNotEmpty()) ||
      (state.activeSession == null && state.currentTab != WorkupTab.HOME) ||
      (state.activeSession == null && state.decideLaterActive),
  ) {
    when {
      state.showSafetySheet -> viewModel.dismissSafetySheet()
      state.activeSession == null && state.subSceneStack.isNotEmpty() -> viewModel.popSubScene()
      state.activeSession == null && state.currentTab != WorkupTab.HOME -> viewModel.selectTab(WorkupTab.HOME)
      state.activeSession == null && state.decideLaterActive -> viewModel.clearDecideLater()
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    // Cached 2000s dot-grid stage (0fps idle GPU cost)
    KineticStageBackdrop(echoWord = echoWord)

    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // 2000s Kinetic Top Bar (brand lockup + accessible Theme & Motion pills)
      KineticTopBar(
        themeLabel = prefs.themeStyle.shortLabel,
        themeFullLabel = prefs.themeStyle.label,
        animationsEnabled = prefs.animationsEnabled,
        onCycleTheme = { viewModel.cycleThemeStyle() },
        onToggleAnimations = { viewModel.setAnimationsEnabled(!prefs.animationsEnabled) },
      )

      // Calm Non-Blocking Status Banner (with 1-tap UNDO when a session was deleted)
      var cachedBannerText by remember { mutableStateOf("") }
      var cachedCanUndo by remember { mutableStateOf(false) }
      if (state.statusBanner != null) {
        cachedBannerText = state.statusBanner
        cachedCanUndo = state.bannerCanUndoDelete
      }
      AnimatedVisibility(
        visible = state.statusBanner != null,
        enter = if (animationsEnabled) {
          slideInVertically(
            initialOffsetY = { -it },
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 500f),
          )
        } else {
          fadeIn(tween(0))
        },
        exit = if (animationsEnabled) {
          slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = tween(180),
          )
        } else {
          fadeOut(tween(0))
        },
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(palette.plateMint)
            .border(1.5.dp, palette.border)
            .clickable { viewModel.dismissStatusBanner() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = cachedBannerText,
            style = WorkupType.Detail.copy(fontWeight = FontWeight.Bold),
            color = palette.ink,
            modifier = Modifier.weight(1f),
          )
          if (cachedCanUndo) {
            Box(
              modifier = Modifier
                .background(palette.primaryBtnBg)
                .border(1.5.dp, palette.border)
                .clickable(role = Role.Button) { viewModel.undoLastDeletedSession() }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
              Text(
                text = "UNDO",
                style = WorkupType.Button.copy(fontSize = 13.sp),
                color = palette.primaryBtnFg,
              )
            }
          }
          Text(
            text = "OK",
            style = WorkupType.Button.copy(fontSize = 13.sp),
            color = palette.accentDeep,
          )
        }
      }

      // Main Stage Content (centered max-width 640dp for tablet/landscape readability)
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
      ) {
        Box(
          modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize(),
        ) {
          val activeDraft = state.activeSession
          if (activeDraft != null) {
            ActiveSessionScreen(
              state = state,
              draft = activeDraft,
              onTogglePaused = { viewModel.toggleSessionPaused() },
              onToggleMinimalTracking = { viewModel.toggleSessionMinimalTracking() },
              onToggleRestTimer = { viewModel.toggleRestTimer() },
              onResetRestTimer = { viewModel.resetRestTimer() },
              onUpdateTreadmill = { s, i, p, d -> viewModel.updateTreadmillSettings(s, i, p, d) },
              onContinueAfterFiveMin = { viewModel.continueAfterFiveMinCue() },
              onAddExercise = { viewModel.addExerciseToActiveSession(it) },
              onCreateCustomExercise = { name, muscles, diff ->
                viewModel.addCustomExercise(
                  name = name,
                  muscleGroups = muscles,
                  difficulty = diff,
                  alsoAddToActiveSession = true,
                )
              },
              onOpenTutorial = onOpenTutorial,
              onRemoveExercise = { viewModel.removeExerciseFromActiveSession(it) },
              onAddSet = { viewModel.addSetToActiveExercise(it) },
              onUpdateSet = { ex, set, reps, wt -> viewModel.updateActiveSet(ex, set, reps, wt) },
              onRemoveSet = { ex, set -> viewModel.removeSetFromActiveExercise(ex, set) },
              onToggleMobilityArea = { viewModel.toggleMobilityAreaInActiveSession(it) },
              onUpdateNotes = { viewModel.updateActiveSessionNotes(it) },
              onOpenSafetyCheck = { viewModel.openSafetyCheck() },
              onDismissSafetyCheck = { viewModel.dismissSafetySheet() },
              onSaveSession = { discomfort -> viewModel.saveActiveSession(discomfort) },
              onAbandonSession = { toRest -> viewModel.abandonActiveSession(toRest) },
            )
          } else {
            AnimatedContent(
              targetState = stageKey,
              transitionSpec = {
                if (animationsEnabled) {
                  val target = targetState
                  val initial = initialState
                  val forward = when {
                    target.depth != initial.depth -> target.depth > initial.depth
                    target is MainStageKey.Tab && initial is MainStageKey.Tab ->
                      target.tab.ordinal >= initial.tab.ordinal
                    else -> true
                  }
                  val dir = if (forward) 1 else -1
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
              label = "mainStage",
            ) { key ->
              when (key) {
                is MainStageKey.Tab -> when (key.tab) {
                  WorkupTab.HOME -> HomeScreen(
                    state = state,
                    onStartOpenWalk = { viewModel.startTreadmillSession(fiveMinStarter = false, intensity = TreadmillIntensity.OPEN) },
                    onStartFiveMinWalk = { viewModel.startTreadmillSession(fiveMinStarter = true, intensity = TreadmillIntensity.EASY) },
                    onOpenLogWalk = { viewModel.pushSubScene(WorkupSubScene.LogWalk) },
                    onOpenWeightStart = { viewModel.pushSubScene(WorkupSubScene.WeightStart) },
                    onStartResistance = { split, routineId -> viewModel.startResistanceSession(split, routineId) },
                    onStartMobility = { viewModel.startMobilitySession() },
                    onChooseRest = { viewModel.chooseRest() },
                    onChooseDecideLater = { viewModel.chooseDecideLater() },
                    onClearDecideLater = { viewModel.clearDecideLater() },
                    onDismissSuggestion = { viewModel.dismissCurrentSuggestion() },
                    onOpenProgress = { viewModel.selectTab(WorkupTab.PROGRESS) },
                    onCloseApp = onCloseApp,
                  )

                  WorkupTab.PROGRESS -> ProgressScreen(
                    state = state,
                    onOpenWorkouts = { viewModel.pushSubScene(WorkupSubScene.Workouts) },
                    onOpenHistory = { viewModel.pushSubScene(WorkupSubScene.History) },
                    onOpenRecords = { viewModel.pushSubScene(WorkupSubScene.Records) },
                  )

                  WorkupTab.GOALS -> GoalsScreen(
                    state = state,
                    onOpenGoalEditor = { id -> viewModel.pushSubScene(WorkupSubScene.GoalEditor(id)) },
                    onTogglePauseGoal = { viewModel.togglePauseGoal(it) },
                    onDeleteGoal = { viewModel.deleteGoal(it) },
                    onSetGoalsEnabled = { viewModel.setGoalsEnabled(it) },
                  )

                  WorkupTab.SETTINGS -> SettingsScreen(
                    state = state,
                    onSetThemeStyle = { viewModel.setThemeStyle(it) },
                    onSetAnimationsEnabled = { viewModel.setAnimationsEnabled(it) },
                    onSetDistanceUnit = { viewModel.setDistanceUnit(it) },
                    onSetWeightUnit = { viewModel.setWeightUnit(it) },
                    onOpenPreferences = { viewModel.pushSubScene(WorkupSubScene.Preferences) },
                    onOpenNotifications = { viewModel.pushSubScene(WorkupSubScene.Notifications) },
                    onOpenPrivacyData = { viewModel.pushSubScene(WorkupSubScene.PrivacyData) },
                  )
                }

                is MainStageKey.Sub -> when (val sub = key.scene) {
                  WorkupSubScene.LogWalk -> LogWalkScene(
                    defaultSpeedKmh = prefs.preferredTreadmillSpeedKmh,
                    defaultIncline = prefs.preferredTreadmillInclinePercent,
                    distanceUnit = prefs.distanceUnit,
                    onSave = { dur, spd, inc, note -> viewModel.logQuickWalk(dur, spd, inc, notes = note) },
                    onBack = { viewModel.popSubScene() },
                  )

                  WorkupSubScene.WeightStart -> WeightStartScene(
                    state = state,
                    onStartResistance = { split, routineId -> viewModel.startResistanceSession(split, routineId) },
                    onOpenNewRoutine = { viewModel.pushSubScene(WorkupSubScene.RoutineBuilder(null)) },
                    onOpenWorkoutsHub = { viewModel.pushSubScene(WorkupSubScene.Workouts) },
                    onBack = { viewModel.popSubScene() },
                  )

                  WorkupSubScene.Workouts -> WorkoutsHubScene(
                    state = state,
                    onStartRoutine = { split, routineId -> viewModel.startResistanceSession(split, routineId) },
                    onOpenNewRoutine = { viewModel.pushSubScene(WorkupSubScene.RoutineBuilder(null)) },
                    onEditRoutine = { id -> viewModel.pushSubScene(WorkupSubScene.RoutineBuilder(id)) },
                    onOpenExerciseLibrary = { viewModel.pushSubScene(WorkupSubScene.ExerciseLibrary) },
                    onBack = { viewModel.popSubScene() },
                  )

                  is WorkupSubScene.RoutineBuilder -> RoutineBuilderScene(
                    existingRoutine = sub.routineId?.let { id -> state.snapshot.routines.find { it.id == id } },
                    exercises = state.snapshot.exercises,
                    onSaveRoutine = { viewModel.saveRoutine(it) },
                    onDeleteRoutine = { viewModel.deleteRoutine(it) },
                    onOpenCustomExercise = { viewModel.pushSubScene(WorkupSubScene.CustomExercise) },
                    onOpenTutorial = onOpenTutorial,
                    onBack = { viewModel.popSubScene() },
                  )

                  WorkupSubScene.ExerciseLibrary -> ExerciseLibraryScene(
                    exercises = state.snapshot.exercises,
                    onToggleFavourite = { viewModel.toggleFavouriteExercise(it) },
                    onDeleteCustom = { viewModel.deleteCustomExercise(it) },
                    onOpenCustomExercise = { viewModel.pushSubScene(WorkupSubScene.CustomExercise) },
                    onOpenTutorial = onOpenTutorial,
                    onBack = { viewModel.popSubScene() },
                  )

                  WorkupSubScene.CustomExercise -> CustomExerciseScene(
                    onCreate = { name, muscles, diff -> viewModel.addCustomExercise(name, muscles, diff) },
                    onBack = { viewModel.popSubScene() },
                  )

                  WorkupSubScene.History -> HistoryScene(
                    state = state,
                    onDeleteSession = { viewModel.deleteSession(it) },
                    onBack = { viewModel.popSubScene() },
                  )

                  WorkupSubScene.Records -> RecordsScene(
                    state = state,
                    onBack = { viewModel.popSubScene() },
                  )

                  is WorkupSubScene.GoalEditor -> GoalEditorScene(
                    initial = sub.goalId?.let { id -> state.snapshot.goals.find { it.id == id } },
                    distanceUnit = prefs.distanceUnit,
                    onSave = { viewModel.saveGoal(it) },
                    onBack = { viewModel.popSubScene() },
                  )

                  WorkupSubScene.Preferences -> PreferencesScene(
                    state = state,
                    onSetGoalsEnabled = { viewModel.setGoalsEnabled(it) },
                    onSetSuggestionsEnabled = { viewModel.setSuggestionsEnabled(it) },
                    onSetTrendsEnabled = { viewModel.setTrendsEnabled(it) },
                    onSetPeriodComparisonEnabled = { viewModel.setPeriodComparisonEnabled(it) },
                    onSetRecoveryGuidanceEnabled = { viewModel.setRecoveryGuidanceEnabled(it) },
                    onSetHideLiveMetricsByDefault = { viewModel.setHideLiveMetricsByDefault(it) },
                    onBack = { viewModel.popSubScene() },
                  )

                  WorkupSubScene.Notifications -> NotificationsScene(
                    state = state,
                    onRequestNotificationToggle = onRequestNotificationToggle,
                    onUpdateNotifications = { viewModel.updateNotificationSettings(it) },
                    onBack = { viewModel.popSubScene() },
                  )

                  WorkupSubScene.PrivacyData -> PrivacyDataScene(
                    onExportJson = onExportJson,
                    onImportJson = onImportJson,
                    onExportCsv = onExportCsv,
                    onDeleteAllData = { viewModel.deleteAllData() },
                    onBack = { viewModel.popSubScene() },
                  )
                }
              }
            }
          }
        }
      }

      // 2000s Skewed Bottom Navigation Dock
      if (state.activeSession == null && state.subSceneStack.isEmpty()) {
        KineticBottomDock(
          tabs = visibleTabs,
          currentTab = state.currentTab,
          onSelect = { viewModel.selectTab(it) },
        )
      }
    }

    // 5-part Mechanical Title Stinger Overlay with Physical Backing Card
    CutInTransitionOverlay(cutIn = state.cutIn)
  }
}

@Composable
private fun KineticTopBar(
  themeLabel: String,
  themeFullLabel: String,
  animationsEnabled: Boolean,
  onCycleTheme: () -> Unit,
  onToggleAnimations: () -> Unit,
) {
  val palette = LocalKineticPalette.current
  val slant = remember { SkewParallelogramShape(6.dp) }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .background(palette.topbarBg)
      .drawBehind {
        drawLine(
          color = palette.border,
          start = Offset(0f, size.height),
          end = Offset(size.width, size.height),
          strokeWidth = 2.dp.toPx(),
        )
      }
      .padding(horizontal = 14.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = "WORKUP",
      fontFamily = WorkupFonts.DelaGothic,
      fontSize = 19.sp,
      color = palette.topbarFg,
    )

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Box(
        modifier = Modifier
          .defaultMinSize(minWidth = 60.dp, minHeight = 44.dp)
          .clip(slant)
          .background(palette.accentBtnBg)
          .border(1.5.dp, palette.border, slant)
          .clickable(role = Role.Button, onClick = onCycleTheme)
          .semantics { contentDescription = "Switch theme. Current theme: $themeFullLabel" }
          .padding(horizontal = 13.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = themeLabel,
          fontFamily = WorkupFonts.Anton,
          fontSize = 13.sp,
          letterSpacing = 0.8.sp,
          color = palette.accentBtnFg,
        )
      }
      Box(
        modifier = Modifier
          .defaultMinSize(minWidth = 72.dp, minHeight = 44.dp)
          .clip(slant)
          .background(if (animationsEnabled) palette.plateInk else palette.plateWhite)
          .border(1.5.dp, if (animationsEnabled) palette.inkHighlight else palette.border, slant)
          .clickable(role = Role.Button, onClick = onToggleAnimations)
          .semantics {
            contentDescription = if (animationsEnabled) "Animations on. Tap for static mode." else "Static mode. Tap to enable animations."
          }
          .padding(horizontal = 13.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (animationsEnabled) "KINETIC" else "STATIC",
          fontFamily = WorkupFonts.Anton,
          fontSize = 13.sp,
          letterSpacing = 0.8.sp,
          color = if (animationsEnabled) palette.inkHighlight else palette.ink,
        )
      }
    }
  }
}
