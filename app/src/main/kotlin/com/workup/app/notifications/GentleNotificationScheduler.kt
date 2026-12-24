package com.workup.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.workup.app.MainActivity
import com.workup.app.R
import com.workup.app.data.SqliteWorkupStorage
import com.workup.app.domain.AutonomyEngine
import com.workup.app.domain.NotificationKind
import com.workup.app.domain.NotificationSettings
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Strictly opt-in, neutral notification scheduler.
 * - Notifications are DISABLED by default.
 * - When disabled, cancels all pending work so zero notifications can ever be generated.
 * - When explicitly enabled, schedules a single non-escalating reminder for the next
 *   user-selected time slot. Never mentions inactivity, missed goals, or streaks.
 */
object GentleNotificationScheduler {
  const val CHANNEL_ID = "workup_gentle_checkins"
  const val WORK_TAG = "workup_optional_checkin"
  private const val UNIQUE_WORK_NAME = "workup_single_gentle_checkin"

  fun syncSchedule(context: Context, settings: NotificationSettings) {
    val wm = WorkManager.getInstance(context.applicationContext)
    if (!settings.enabled || !hasAnyTypeEnabled(settings)) {
      wm.cancelAllWorkByTag(WORK_TAG)
      wm.cancelUniqueWork(UNIQUE_WORK_NAME)
      return
    }

    val chosenKind = when {
      settings.walkCheckInEnabled -> NotificationKind.WALK_CHECK_IN
      settings.mobilityCheckInEnabled -> NotificationKind.MOBILITY_CHECK_IN
      else -> NotificationKind.QUIET_CHECK_IN
    }

    val delayMs = computeDelayToNextSlotMs(settings, ZonedDateTime.now())
    val input = Data.Builder()
      .putString(GentleCheckInWorker.KEY_KIND, chosenKind.name)
      .build()

    val request = OneTimeWorkRequestBuilder<GentleCheckInWorker>()
      .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
      .setInputData(input)
      .addTag(WORK_TAG)
      .build()

    wm.enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
  }

  private fun hasAnyTypeEnabled(settings: NotificationSettings): Boolean =
    settings.walkCheckInEnabled || settings.mobilityCheckInEnabled || settings.quietCheckInEnabled

  fun computeDelayToNextSlotMs(settings: NotificationSettings, now: ZonedDateTime): Long {
    val validDays = settings.selectedDaysOfWeek.ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) }.toSet()
    val hour = settings.preferredHour.coerceIn(0, 23)
    val minute = settings.preferredMinute.coerceIn(0, 59)

    for (offsetDays in 0L..7L) {
      val candidate = now.plusDays(offsetDays)
        .withHour(hour)
        .withMinute(minute)
        .withSecond(0)
        .withNano(0)
      if (candidate.isAfter(now.plusMinutes(1)) && candidate.dayOfWeek.value in validDays) {
        return Duration.between(now, candidate).toMillis().coerceAtLeast(60_000L)
      }
    }
    return TimeUnit.DAYS.toMillis(1)
  }

  fun ensureChannel(context: Context) {
    val channel = NotificationChannel(
      CHANNEL_ID,
      "Optional check-ins",
      NotificationManager.IMPORTANCE_LOW,
    ).apply {
      description = "Optional, neutral check-ins configured by you."
    }
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    nm.createNotificationChannel(channel)
  }
}

class GentleCheckInWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val storage = SqliteWorkupStorage(applicationContext)
    val prefs = storage.loadPreferences()
    val settings = prefs.notificationSettings
    val kindName = inputData.getString(KEY_KIND) ?: NotificationKind.WALK_CHECK_IN.name
    val kind = runCatching { NotificationKind.valueOf(kindName) }.getOrDefault(NotificationKind.WALK_CHECK_IN)
    val nowMs = System.currentTimeMillis()

    // Strict guard: never emit unless explicitly enabled and allowed today without repeating
    if (!AutonomyEngine.canEmitNotification(settings, kind, nowMs)) {
      return Result.success()
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        applicationContext,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) return Result.success()
    }

    GentleNotificationScheduler.ensureChannel(applicationContext)

    val intent = Intent(applicationContext, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
      applicationContext,
      0,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val message = AutonomyEngine.neutralNotificationCopy(kind)
    val notification = NotificationCompat.Builder(applicationContext, GentleNotificationScheduler.CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle("Workup")
      .setContentText(message)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()

    NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)

    // Mark date sent so we NEVER repeat or escalate if the user ignores this notification
    val todayKey = java.time.LocalDate.now().toString()
    val updatedSettings = settings.copy(lastSentDateKey = todayKey)
    storage.savePreferences(prefs.copy(notificationSettings = updatedSettings))

    // Note: intentionally does NOT chain another reminder for the same day.
    return Result.success()
  }

  companion object {
    const val KEY_KIND = "notification_kind"
    private const val NOTIFICATION_ID = 2001
  }
}
