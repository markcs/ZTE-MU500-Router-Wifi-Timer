package com.example.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/**
 * Triggered by [android.app.AlarmManager.setExactAndAllowWhileIdle] even during Doze mode for
 * both the primary Wi-Fi shutdown timer and periodic post-expiry Keep-Off Guard checks.
 */
class WifiOffAlarmReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    val serviceAction =
      when (intent.action) {
        WifiAlarmScheduler.ACTION_GUARD_CHECK_WIFI -> WifiOffForegroundService.ACTION_GUARD_CHECK
        WifiAlarmScheduler.ACTION_TRIGGER_WIFI_OFF, null ->
          WifiOffForegroundService.ACTION_EXECUTE_WIFI_OFF
        else -> return
      }

    val serviceIntent =
      Intent(context, WifiOffForegroundService::class.java).apply {
        action = serviceAction
        putExtra(
          WifiAlarmScheduler.EXTRA_TRIGGER_AT_MILLIS,
          intent.getLongExtra(WifiAlarmScheduler.EXTRA_TRIGGER_AT_MILLIS, System.currentTimeMillis()),
        )
      }

    try {
      ContextCompat.startForegroundService(context, serviceIntent)
    } catch (e: Exception) {
      TimerNotificationHelper.showExecutionResultNotification(
        context = context,
        success = false,
        message = "Could not start Wi-Fi timer service: ${e.message ?: "system restriction"}.",
      )
    }
  }
}
