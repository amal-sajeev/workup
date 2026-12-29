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
import com.workup.app.WorkupApplication
import com.workup.app.data.SqliteWorkupStorage
import com.workup.app.domain.AutonomyEngine
import com.workup.app.domain.NotificationKind
import com.workup.app.domain.NotificationSettings
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Strictly opt-in, neutral notification scheduler.
 * - Notifications are DISABLED by default.
 * - When disabled, cancels all pending work so zero notifications can ever be generated.
 * - When explicitly enabled, schedules a single non-escalating reminder for the next
 *   user-selected day/time slot, rotating cleanly across enabled check-in types.
 * - After delivering one check-in on a given day, NEVER repeats on that same day, and
 *   quietly queues the next future selected day so opt-in check-ins keep working reliably.
 */
object GentleNotificationScheduler {
  const val CHANNEL_ID = "workup_gentle_checkins"
  const val WORK_TAG = "workup_optional_checkin"
  private const val UNIQUE_WORK_NAME = "workup_single_gentle_checkin"

  fun syncSchedule(
    context: Context,
    settings: NotificationSettings,
    startTomorrow: Boolean = false,
  ) {
    val wm = WorkManager.getInstance(context.applicationContext)
    val enabledKinds = enabledKindsFor(settings)
    if (!settings.enabled || enabledKinds.isEmpty()) {
      wm.cancelAllWorkByTag(WORK_TAG)
      wm.cancelUniqueWork(UNIQUE_WORK_NAME)
      return
    }

    val now = ZonedDateTime.now()
    val nextSlot = computeNextSlot(settings, now, startTomorrow = startTomorrow)
    val delayMs = Duration.between(now, nextSlot).toMillis().coerceAtLeast(60_000L)
    val chosenKind = chooseNotificationKind(settings, nextSlot.toLocalDate()) ?: return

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

  fun enabledKindsFor(settings: NotificationSettings): List<NotificationKind> = buildList {
    if (settings.walkCheckInEnabled) add(NotificationKind.WALK_CHECK_IN)
    if (settings.mobilityCheckInEnabled) add(NotificationKind.MOBILITY_CHECK_IN)
    if (settings.quietCheckInEnabled) add(NotificationKind.QUIET_CHECK_IN)
  }

  /**
   * Deterministic rotation across all enabled check-in types so Mobility and Quiet check-ins
   * are never starved when Walk check-in is also enabled.
   */
  fun chooseNotificationKind(settings: NotificationSettings, targetDate: LocalDate): NotificationKind? {
    val enabled = enabledKindsFor(settings)
    if (enabled.isEmpty()) return null
    val index = (targetDate.dayOfYear % enabled.size + enabled.size) % enabled.size
    return enabled[index]
  }

  fun computeNextSlot(
    settings: NotificationSettings,
    now: ZonedDateTime,
    startTomorrow: Boolean = false,
  ): ZonedDateTime {
    val validDays = settings.selectedDaysOfWeek.ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) }.toSet()
    val hour = settings.preferredHour.coerceIn(0, 23)
    val minute = settings.preferredMinute.coerceIn(0, 59)
    val startOffset = if (startTomorrow) 1L else 0L

    for (offsetDays in startOffset..8L) {
      val candidate = now.plusDays(offsetDays)
        .withHour(hour)
        .withMinute(minute)
        .withSecond(0)
        .withNano(0)
      val afterThreshold = startTomorrow || candidate.isAfter(now.plusMinutes(1))
      if (afterThreshold && candidate.dayOfWeek.value in validDays) {
        return candidate
      }
    }
    return now.plusDays(1).withHour(hour).withMinute(minute).withSecond(0).withNano(0)
  }

  fun computeDelayToNextSlotMs(
    settings: NotificationSettings,
    now: ZonedDateTime,
    startTomorrow: Boolean = false,
  ): Long {
    val nextSlot = computeNextSlot(settings, now, startTomorrow = startTomorrow)
    return Duration.between(now, nextSlot).toMillis().coerceAtLeast(60_000L)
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
    val app = applicationContext as? WorkupApplication
    val ownedStorage = if (app == null) SqliteWorkupStorage(applicationContext) else null
    val storage = app?.storage ?: ownedStorage!!

    return try {
      val prefs = storage.loadPreferences()
      val settings = prefs.notificationSettings
      val kindName = inputData.getString(KEY_KIND) ?: NotificationKind.WALK_CHECK_IN.name
      val kind = runCatching { NotificationKind.valueOf(kindName) }.getOrDefault(NotificationKind.WALK_CHECK_IN)
      val nowMs = System.currentTimeMillis()

      if (!settings.enabled || GentleNotificationScheduler.enabledKindsFor(settings).isEmpty()) {
        return Result.success()
      }

      // Strict guard: never emit unless explicitly enabled and allowed today without repeating
      if (!AutonomyEngine.canEmitNotification(settings, kind, nowMs)) {
        GentleNotificationScheduler.syncSchedule(applicationContext, settings, startTomorrow = true)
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
        .setSmallIcon(R.drawable.ic_stat_workup)
        .setContentTitle("Workup")
        .setContentText(message)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .build()

      NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)

      // Mark date sent so we NEVER repeat or escalate if the user ignores this notification
      val todayKey = LocalDate.now().toString()
      val updatedSettings = settings.copy(lastSentDateKey = todayKey)
      if (app != null) {
        app.repository.updatePreferences { it.copy(notificationSettings = updatedSettings) }
      } else {
        storage.savePreferences(prefs.copy(notificationSettings = updatedSettings))
      }

      // Quietly queue the next valid FUTURE day (never the same day!) so opt-in check-ins continue
      GentleNotificationScheduler.syncSchedule(applicationContext, updatedSettings, startTomorrow = true)
      Result.success()
    } finally {
      ownedStorage?.close()
    }
  }

  companion object {
    const val KEY_KIND = "notification_kind"
    private const val NOTIFICATION_ID = 2001
  }
}
