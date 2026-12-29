package com.workup.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.workup.app.data.SqliteWorkupStorage
import com.workup.app.domain.ActivityType
import com.workup.app.domain.TreadmillDetails
import com.workup.app.domain.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkupInstrumentedTest {

  private val clearDbRule = object : ExternalResource() {
    override fun before() {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val app = context.applicationContext as? WorkupApplication
      if (app != null) {
        app.repository.deleteAllUserData()
      } else {
        context.deleteDatabase("workup_local.db")
      }
    }
  }

  private val composeRule = createAndroidComposeRule<MainActivity>()

  @get:Rule
  val chain: RuleChain = RuleChain.outerRule(clearDbRule).around(composeRule)

  @Test
  fun sqliteStoragePersistsSavedSessionAcrossCloseAndReopen() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "workup_test_durability.db"
    context.deleteDatabase(dbName)

    val s1 = SqliteWorkupStorage(context, dbName)
    s1.insertSession(
      WorkoutSession(
        id = "walk_persist_1",
        activityType = ActivityType.TREADMILL_WALK,
        startedAtEpochMs = 1_760_000_000_000L,
        endedAtEpochMs = 1_760_000_120_000L,
        durationSeconds = 120L,
        treadmillDetails = TreadmillDetails(speedKmh = 4.5, inclinePercent = 1.0, distanceKm = 0.15),
        notes = "Two-minute test walk",
      ),
    )
    s1.close()

    // Reopen fresh instance simulating app close & relaunch (Acceptance Test 15)
    val s2 = SqliteWorkupStorage(context, dbName)
    val loaded = s2.loadSessions()
    assertEquals(1, loaded.size)
    assertEquals("walk_persist_1", loaded.first().id)
    assertEquals(120L, loaded.first().durationSeconds)
    assertEquals("Two-minute test walk", loaded.first().notes)
    s2.close()
    context.deleteDatabase(dbName)
  }

  @Test
  fun homeScreenShowsAllFiveActivityChoicesAndImmediateStartWithoutGuilt() {
    composeRule.onNodeWithTag("start_walk_button").assertIsDisplayed()
    composeRule.onNodeWithTag("start_5min_walk_button").assertIsDisplayed()

    composeRule.onNodeWithTag("choice_weights").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("choice_mobility").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("choice_rest").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("choice_decide_later").performScrollTo().assertIsDisplayed()

    assertTrue(composeRule.onAllNodesWithText("streak", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeRule.onAllNodesWithText("overdue", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeRule.onAllNodesWithText("missed", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
  }

  @Test
  fun startWalkStopEarlyAndSaveRecordsValidSession() {
    composeRule.onNodeWithTag("start_walk_button").performClick()
    composeRule.onNodeWithTag("quick_save_session_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("start_walk_button").assertIsDisplayed()
  }

  @Test
  fun suggestionCanBeDismissedAndGoalDeletedWithoutJustification() {
    // Dismiss optional suggestion on Home
    composeRule.onNodeWithTag("dismiss_suggestion_button").performScrollTo().performClick()
    composeRule.waitForIdle()

    // Add a goal via dedicated GoalEditorScene and immediately delete it without justification
    composeRule.onNodeWithText("GOALS").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("add_goal_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("SAVE FLEXIBLE GOAL").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("DELETE").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("No goals set", substring = true).assertIsDisplayed()
  }

  @Test
  fun nestedSubScenesOpenCleanlyForCustomWorkoutsAndSetup() {
    // LOG hub shows 2000s visualization switchboard & Weight workouts entry without flooding exercise chips
    composeRule.onNodeWithText("LOG").performClick()
    composeRule.waitForIdle()
    assertTrue(composeRule.onAllNodesWithText("Dumbbell Chest Press").fetchSemanticsNodes().isEmpty())
    composeRule.onNodeWithTag("viz_mode_eq").assertIsDisplayed()
    composeRule.onNodeWithTag("viz_mode_radar").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("viz_mode_wave").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("open_workouts_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()

    // Open Exercise library and confirm difficulty rating + YouTube tutorial button render
    composeRule.onNodeWithTag("open_exercises_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("tutorial_btn_ex_pushups").assertIsDisplayed()
    composeRule.onNodeWithTag("subscene_back_button").performClick()
    composeRule.waitForIdle()

    // Open dedicated Custom Workout builder scene
    composeRule.onNodeWithTag("new_workout_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("routine_name_input").assertIsDisplayed()
    composeRule.onNodeWithTag("save_routine_button").assertIsDisplayed()

    // Navigate cleanly back twice to LOG hub
    composeRule.onNodeWithTag("subscene_back_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("subscene_back_button").performClick()
    composeRule.waitForIdle()

    // SETUP directory opens dedicated Notifications sub-scene cleanly
    composeRule.onNodeWithText("SETUP").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("open_preferences_button").assertIsDisplayed()
    composeRule.onNodeWithTag("open_privacy_button").assertIsDisplayed()
    composeRule.onNodeWithTag("open_notifications_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("toggle_notifications").assertIsDisplayed()
    composeRule.onNodeWithTag("subscene_back_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("toggle_animations").assertIsDisplayed()
  }

  @Test
  fun restChoiceAndSettingsDisableAnimationsWork() {
    composeRule.onNodeWithTag("choice_rest").performScrollTo().performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithText("SETUP").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("toggle_animations").assertIsDisplayed().performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithText("STATIC").assertIsDisplayed()
    assertTrue(composeRule.onAllNodesWithText("kibo", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
  }
}
