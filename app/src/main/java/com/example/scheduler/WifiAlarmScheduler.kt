package com.example.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri

/**
 * Schedules and cancels Doze-safe exact alarms via [AlarmManager.setExactAndAllowWhileIdle] for
 * both the primary scheduled Wi-Fi shutdown and periodic post-expiry Keep-Off Guard checks.
 */
class WifiAlarmScheduler(private val context: Context) {

  private val alarmManager: AlarmManager?
    get() = runCatching { context.getSystemService(AlarmManager::class.java) }.getOrNull()

  fun canScheduleExactAlarms(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      runCatching { alarmManager?.canScheduleExactAlarms() ?: false }.getOrDefault(false)
    } else {
      true
    }
  }

  /**
   * Schedules an exact RTC_WAKEUP alarm for the initial Wi-Fi shutdown.
   * Returns `true` if scheduled, or `false` if exact alarm permission is missing.
   */
  fun scheduleExact(triggerAtMillis: Long): Boolean {
    if (!canScheduleExactAlarms()) return false
    val manager = alarmManager ?: return false
    val pendingIntent = buildPrimaryAlarmPendingIntent(triggerAtMillis)
    return runCatching {
        manager.setExactAndAllowWhileIdle(
          AlarmManager.RTC_WAKEUP,
          triggerAtMillis,
          pendingIntent,
        )
        true
      }
      .getOrDefault(false)
  }

  /**
   * Schedules the next Doze-safe Keep-Off Guard verification alarm.
   */
  fun scheduleGuardCheck(triggerAtMillis: Long): Boolean {
    if (!canScheduleExactAlarms()) return false
    val manager = alarmManager ?: return false
    val pendingIntent = buildGuardCheckPendingIntent(triggerAtMillis)
    return runCatching {
        manager.setExactAndAllowWhileIdle(
          AlarmManager.RTC_WAKEUP,
          triggerAtMillis,
          pendingIntent,
        )
        true
      }
      .getOrDefault(false)
  }

  fun cancelAlarm() {
    runCatching {
      val pendingIntent = buildPrimaryAlarmPendingIntent(triggerAtMillis = 0L)
      alarmManager?.cancel(pendingIntent)
      pendingIntent.cancel()
    }
  }

  fun cancelGuardCheck() {
    runCatching {
      val pendingIntent = buildGuardCheckPendingIntent(triggerAtMillis = 0L)
      alarmManager?.cancel(pendingIntent)
      pendingIntent.cancel()
    }
  }

  fun cancelAll() {
    cancelAlarm()
    cancelGuardCheck()
  }

  private fun buildPrimaryAlarmPendingIntent(triggerAtMillis: Long): PendingIntent {
    val intent =
      Intent(context, WifiOffAlarmReceiver::class.java).apply {
        action = ACTION_TRIGGER_WIFI_OFF
        putExtra(EXTRA_TRIGGER_AT_MILLIS, triggerAtMillis)
      }
    return PendingIntent.getBroadcast(
      context,
      ALARM_REQUEST_CODE,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun buildGuardCheckPendingIntent(triggerAtMillis: Long): PendingIntent {
    val intent =
      Intent(context, WifiOffAlarmReceiver::class.java).apply {
        action = ACTION_GUARD_CHECK_WIFI
        putExtra(EXTRA_TRIGGER_AT_MILLIS, triggerAtMillis)
      }
    return PendingIntent.getBroadcast(
      context,
      GUARD_ALARM_REQUEST_CODE,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  companion object {
    const val ACTION_TRIGGER_WIFI_OFF = "com.markcs.zterouterwifitimer.action.TRIGGER_WIFI_OFF"
    const val ACTION_GUARD_CHECK_WIFI = "com.markcs.zterouterwifitimer.action.GUARD_CHECK_WIFI"
    const val EXTRA_TRIGGER_AT_MILLIS = "extra_trigger_at_millis"
    const val GUARD_CHECK_INTERVAL_MS = 2 * 60_000L

    private const val ALARM_REQUEST_CODE = 5001
    private const val GUARD_ALARM_REQUEST_CODE = 5002

    fun createExactAlarmSettingsIntent(context: Context): Intent {
      return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
          data = "package:${context.packageName}".toUri()
        }
      } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
          data = "package:${context.packageName}".toUri()
        }
      }
    }
  }
}
