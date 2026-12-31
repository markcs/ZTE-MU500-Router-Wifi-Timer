package com.example.scheduler

import android.Manifest
import android.app.Notification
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
import com.example.MainActivity
import com.example.R

object TimerNotificationHelper {

  const val CHANNEL_STATUS_ID = "wifi_timer_status"
  const val CHANNEL_RESULT_ID = "wifi_timer_results"

  const val NOTIFICATION_ID_SCHEDULED = 1001
  const val NOTIFICATION_ID_EXECUTING = 1002
  const val NOTIFICATION_ID_RESULT = 1003
  const val NOTIFICATION_ID_GUARD = 1004

  fun ensureChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    runCatching {
      val manager = context.getSystemService(NotificationManager::class.java) ?: return
      val statusChannel =
        NotificationChannel(
          CHANNEL_STATUS_ID,
          context.getString(R.string.notif_channel_status_name),
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          description = context.getString(R.string.notif_channel_status_desc)
        }

      val resultChannel =
        NotificationChannel(
          CHANNEL_RESULT_ID,
          context.getString(R.string.notif_channel_result_name),
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          description = context.getString(R.string.notif_channel_result_desc)
        }

      manager.createNotificationChannel(statusChannel)
      manager.createNotificationChannel(resultChannel)
    }
  }

  fun canPostNotifications(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return runCatching {
        ContextCompat.checkSelfPermission(
          context,
          Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
      }
      .getOrDefault(false)
  }

  private fun notifySafely(context: Context, id: Int, notification: Notification) {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
          PackageManager.PERMISSION_GRANTED
    ) {
      return
    }
    try {
      NotificationManagerCompat.from(context).notify(id, notification)
    } catch (_: SecurityException) {
      // Permission revoked concurrently; skip without crashing.
    } catch (_: RuntimeException) {
      // Guard against OEM NotificationManager binder issues.
    }
  }

  fun showScheduledNotification(
    context: Context,
    baseUrl: String,
    triggerAtMillis: Long,
    guardUntilMillis: Long? = null,
  ) {
    ensureChannels(context)
    if (!canPostNotifications(context)) return

    val formattedTime = TimerScheduleCalculator.formatWallClockWithDay(triggerAtMillis)
    val body =
      if (guardUntilMillis != null && guardUntilMillis > triggerAtMillis) {
        val guardTime = TimerScheduleCalculator.formatWallClockWithDay(guardUntilMillis)
        context.getString(R.string.notif_scheduled_with_guard_body, baseUrl, formattedTime, guardTime)
      } else {
        context.getString(R.string.notif_scheduled_body, baseUrl, formattedTime)
      }

    val notification =
      NotificationCompat.Builder(context, CHANNEL_STATUS_ID)
        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
        .setContentTitle(context.getString(R.string.notif_scheduled_title))
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setContentIntent(createLaunchPendingIntent(context))
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .build()

    notifySafely(context, NOTIFICATION_ID_SCHEDULED, notification)
  }

  fun cancelScheduledNotification(context: Context) {
    runCatching {
      NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_SCHEDULED)
    }
  }

  fun showGuardActiveNotification(
    context: Context,
    baseUrl: String,
    guardUntilMillis: Long,
    enforcementCount: Int = 0,
  ) {
    ensureChannels(context)
    if (!canPostNotifications(context)) return

    val formattedEnd = TimerScheduleCalculator.formatWallClockWithDay(guardUntilMillis)
    val body =
      if (enforcementCount > 0) {
        context.getString(
          R.string.notif_guard_active_with_count_body,
          baseUrl,
          formattedEnd,
          enforcementCount,
        )
      } else {
        context.getString(R.string.notif_guard_active_body, baseUrl, formattedEnd)
      }

    val notification =
      NotificationCompat.Builder(context, CHANNEL_STATUS_ID)
        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
        .setContentTitle(context.getString(R.string.notif_guard_active_title))
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setContentIntent(createLaunchPendingIntent(context))
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .build()

    notifySafely(context, NOTIFICATION_ID_GUARD, notification)
  }

  fun cancelGuardActiveNotification(context: Context) {
    runCatching {
      NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_GUARD)
    }
  }

  fun buildForegroundExecutionNotification(
    context: Context,
    baseUrl: String,
    isGuardCheck: Boolean = false,
  ): Notification {
    ensureChannels(context)
    val title =
      if (isGuardCheck) {
        context.getString(R.string.notif_guard_checking_title)
      } else {
        context.getString(R.string.notif_executing_title)
      }
    val body =
      if (isGuardCheck) {
        context.getString(R.string.notif_guard_checking_body, baseUrl)
      } else {
        context.getString(R.string.notif_executing_body, baseUrl)
      }
    return NotificationCompat.Builder(context, CHANNEL_STATUS_ID)
      .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setContentTitle(title)
      .setContentText(body)
      .setContentIntent(createLaunchPendingIntent(context))
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setProgress(0, 0, true)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .build()
  }

  /**
   * Updates an already-running foreground service notification via [NotificationManagerCompat.notify]
   * without calling `startForeground()` a second time (which throws
   * `ForegroundServiceStartNotAllowedException` on Android 14+ when invoked from the background).
   */
  fun updateExecutingNotification(
    context: Context,
    baseUrl: String,
    isGuardCheck: Boolean = false,
  ) {
    val updated = buildForegroundExecutionNotification(context, baseUrl, isGuardCheck)
    notifySafely(context, NOTIFICATION_ID_EXECUTING, updated)
  }

  fun showExecutionResultNotification(
    context: Context,
    success: Boolean,
    message: String,
    customTitle: String? = null,
  ) {
    ensureChannels(context)
    if (!canPostNotifications(context)) return

    val title =
      customTitle
        ?: if (success) {
          context.getString(R.string.notif_result_success_title)
        } else {
          context.getString(R.string.notif_result_error_title)
        }

    val notification =
      NotificationCompat.Builder(context, CHANNEL_RESULT_ID)
        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
        .setContentTitle(title)
        .setContentText(message)
        .setStyle(NotificationCompat.BigTextStyle().bigText(message))
        .setContentIntent(createLaunchPendingIntent(context))
        .setAutoCancel(true)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .build()

    notifySafely(context, NOTIFICATION_ID_RESULT, notification)
  }

  fun showMissedTimerNotification(context: Context, scheduledTriggerMillis: Long) {
    ensureChannels(context)
    if (!canPostNotifications(context)) return

    val formattedTime = TimerScheduleCalculator.formatWallClockWithDay(scheduledTriggerMillis)
    val body = context.getString(R.string.notif_missed_body, formattedTime)

    val notification =
      NotificationCompat.Builder(context, CHANNEL_RESULT_ID)
        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
        .setContentTitle(context.getString(R.string.notif_missed_title))
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setContentIntent(createLaunchPendingIntent(context))
        .setAutoCancel(true)
        .build()

    notifySafely(context, NOTIFICATION_ID_RESULT, notification)
  }

  private fun createLaunchPendingIntent(context: Context): PendingIntent {
    val intent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    return PendingIntent.getActivity(
      context,
      0,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }
}
