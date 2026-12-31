package com.example.scheduler

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.RouterPreferencesRepository
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restores any pending scheduled Wi-Fi shutdown alarm and/or active post-expiry Keep-Off Guard
 * monitoring after device reboot, app update, or exact-alarm permission grant.
 */
class BootCompletedReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    if (
      action != Intent.ACTION_BOOT_COMPLETED &&
        action != Intent.ACTION_MY_PACKAGE_REPLACED &&
        action != AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
    ) {
      return
    }

    val pendingResult = goAsync()
    val handler = CoroutineExceptionHandler { _, _ -> }
    CoroutineScope(Dispatchers.IO + handler).launch {
      try {
        val appCtx = context.applicationContext
        val repo = RouterPreferencesRepository(appCtx)
        val scheduler = WifiAlarmScheduler(appCtx)
        val prefs = repo.getCurrentPrefs()
        val now = System.currentTimeMillis()

        val triggerAt = prefs.scheduledTriggerAtMillis
        val guardUntil = prefs.guardUntilMillis

        if (triggerAt != null) {
          if (triggerAt > now) {
            val scheduled = scheduler.scheduleExact(triggerAt)
            if (scheduled) {
              TimerNotificationHelper.showScheduledNotification(
                context = appCtx,
                baseUrl = prefs.baseUrl,
                triggerAtMillis = triggerAt,
                guardUntilMillis = guardUntil,
              )
            } else {
              repo.recordEvent(
                success = false,
                title = "Alarm Restore Needs Permission",
                message = "Exact alarm permission is disabled. Open the app to re-enable scheduling.",
              )
            }
          } else {
            // Initial trigger passed while device was off.
            repo.clearScheduledTimerOnly()
            TimerNotificationHelper.cancelScheduledNotification(appCtx)
            val formatted = TimerScheduleCalculator.formatWallClockWithDay(triggerAt)
            repo.recordEvent(
              success = false,
              title = "Missed Scheduled Timer",
              message = "Scheduled shutdown for $formatted passed while the device was off.",
            )
            TimerNotificationHelper.showMissedTimerNotification(appCtx, triggerAt)

            // If a Keep-Off Guard window is still active right now, start monitoring immediately!
            if (guardUntil != null && guardUntil > now) {
              val nextCheck = minOf(now + 15_000L, guardUntil)
              if (scheduler.scheduleGuardCheck(nextCheck)) {
                TimerNotificationHelper.showGuardActiveNotification(
                  context = appCtx,
                  baseUrl = prefs.baseUrl,
                  guardUntilMillis = guardUntil,
                  enforcementCount = prefs.guardEnforcementCount,
                )
              }
            } else if (guardUntil != null) {
              repo.clearActiveGuard()
            }
          }
        } else if (guardUntil != null) {
          if (guardUntil > now) {
            val nextCheck = minOf(now + 15_000L, guardUntil)
            if (scheduler.scheduleGuardCheck(nextCheck)) {
              TimerNotificationHelper.showGuardActiveNotification(
                context = appCtx,
                baseUrl = prefs.baseUrl,
                guardUntilMillis = guardUntil,
                enforcementCount = prefs.guardEnforcementCount,
              )
            }
          } else {
            repo.clearActiveGuard()
            TimerNotificationHelper.cancelGuardActiveNotification(appCtx)
          }
        }
      } catch (_: Throwable) {
        // Avoid crashing background receiver on boot or app upgrade.
      } finally {
        runCatching { pendingResult.finish() }
      }
    }
  }
}
