package com.workup.app.domain

/**
 * Centralised, autonomy-supportive copy catalog.
 * Tone: friendly, casual, matter-of-fact, encouraging without pressure, non-judgmental.
 * Never references streaks, absence duration, failure, obligations, or diagnoses.
 */
object WorkupCopy {

  val appOpenGreetings: List<String> = listOf(
    "Good to see you.",
    "Hey there. Pick something that sounds good.",
    "Welcome back. Start whenever you're ready.",
    "Good to have you here. No rush at all.",
    "Hi. Fancy a walk, a stretch, or just hanging out?",
  )

  val homeStartHeadline = "Start whenever you're ready"
  val homeStartSubtitle = "Pick something that sounds good, or decide later."
  val quickWalkCta = "Go for a walk"
  val fiveMinWalkCta = "Try a short session"
  val fiveMinWalkDetail = "Optional 5-minute gentle cue — stop or keep going anytime."
  val keepGoingPrompt = "Want to keep going?"
  val saveSessionCta = "Save session"
  val switchActivityCta = "Fancy doing something else?"

  val sessionStartedReactions: Map<ActivityType, String> = mapOf(
    ActivityType.TREADMILL_WALK to "Nice pace. Stop whenever you like.",
    ActivityType.WEIGHT_TRAINING to "Take your time between sets.",
    ActivityType.MOBILITY_STRETCHING to "Easy, comfortable range of motion.",
    ActivityType.REST to "Rest is fine too.",
  )

  val sessionSavedConfirmations: Map<ActivityType, List<String>> = mapOf(
    ActivityType.TREADMILL_WALK to listOf(
      "Nice walk. That session is saved.",
      "Walk saved. Good work moving at your own pace.",
    ),
    ActivityType.WEIGHT_TRAINING to listOf(
      "That session is saved.",
      "Lifting session saved. Good time to hydrate and rest.",
    ),
    ActivityType.MOBILITY_STRETCHING to listOf(
      "Nice stretch. That session is saved.",
      "Mobility session saved.",
    ),
    ActivityType.REST to listOf(
      "Rest is fine too. Logged for your notes.",
      "Rest noted. Taking a breather is part of the rhythm.",
    ),
  )

  val restConfirmations: List<String> = listOf(
    "Rest is fine too.",
    "Taking it easy today works.",
    "Good to rest. Feel free to hang out or close the app whenever.",
  )

  val decideLaterMessage = "No decision needed right now. Browse around or head out whenever you like."

  val neutralNotifications: Map<String, String> = mapOf(
    "walk" to "Fancy a walk today?",
    "mobility" to "A short stretch is there if you feel like it.",
    "quiet" to "Workup is here whenever you want to log a walk, lift, or rest.",
  )

  val safetyCheckHeadline = "Pause and check in with your body"
  val safetyCheckGuidance =
    "If you are feeling sharp pain, dizziness, lightheadedness, chest discomfort, or generally unwell, stop exercising right away. Take a rest, drink some water, and seek appropriate medical guidance if symptoms continue or concern you."

  val mobilityFocusOptions: List<String> = listOf(
    "Neck & shoulders",
    "Upper back & chest",
    "Hips & glutes",
    "Hamstrings & calves",
    "Ankles & feet",
    "Gentle full-body unwind",
  )

  /**
   * Exposed for automated tone/compliance verification tests.
   */
  fun allUserFacingStrings(): List<String> = buildList {
    addAll(appOpenGreetings)
    add(homeStartHeadline)
    add(homeStartSubtitle)
    add(quickWalkCta)
    add(fiveMinWalkCta)
    add(fiveMinWalkDetail)
    add(keepGoingPrompt)
    add(saveSessionCta)
    add(switchActivityCta)
    addAll(sessionStartedReactions.values)
    sessionSavedConfirmations.values.forEach { addAll(it) }
    addAll(restConfirmations)
    add(decideLaterMessage)
    addAll(neutralNotifications.values)
    add(safetyCheckHeadline)
    add(safetyCheckGuidance)
    addAll(mobilityFocusOptions)
  }
}
