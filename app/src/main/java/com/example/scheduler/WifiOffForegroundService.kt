package com.example.scheduler

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import com.example.R
import com.example.data.RouterPreferencesRepository
import com.example.network.AndroidWifiNetworkProvider
import com.example.network.RouterActionResult
import com.example.network.WifiGuardCheckResult
import com.example.network.ZteRouterClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Short-lived foreground service (`shortService`) invoked at alarm trigger time and during
 * post-expiry Keep-Off Guard checks.
 *
 * Acquires a bounded partial WakeLock so the device stays awake while performing fresh ZTE router
 * checks and Wi-Fi shutdown commands over the active Wi-Fi interface.
 */
class WifiOffForegroundService : Service() {

  private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
  private var executionJob: Job? = null
  private var wakeLock: PowerManager.WakeLock? = null

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val isGuardCheck = intent?.action == ACTION_GUARD_CHECK

    val notification =
      TimerNotificationHelper.buildForegroundExecutionNotification(
        context = this,
        baseUrl = ZteRouterClient.DEFAULT_BASE_URL,
        isGuardCheck = isGuardCheck,
      )

    val startedForeground = runCatching { startShortForeground(notification) }.isSuccess
    if (!startedForeground) {
      stopSelf(startId)
      return START_NOT_STICKY
    }

    if (executionJob?.isActive == true) {
      return START_NOT_STICKY
    }

    acquireWakeLock()

    executionJob =
      serviceScope.launch {
        try {
          if (isGuardCheck) {
            executeGuardCheck()
          } else {
            executeScheduledShutdown()
          }
        } catch (ce: CancellationException) {
          throw ce
        } catch (t: Throwable) {
          runCatching {
            val repo = RouterPreferencesRepository(applicationContext)
            val errMsg = t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
            repo.recordEvent(
              success = false,
              title = if (isGuardCheck) "Guard Check Error" else "Scheduled Shutdown Error",
              message = "Unexpected error: $errMsg",
            )
            TimerNotificationHelper.showExecutionResultNotification(
              context = applicationContext,
              success = false,
              message = "Unexpected error: $errMsg",
            )
          }
        } finally {
          releaseWakeLock()
          runCatching { ServiceCompat.stopForeground(this@WifiOffForegroundService, ServiceCompat.STOP_FOREGROUND_REMOVE) }
          stopSelf(startId)
        }
      }

    return START_NOT_STICKY
  }

  private suspend fun executeScheduledShutdown() {
    val repo = RouterPreferencesRepository(applicationContext)
    val scheduler = WifiAlarmScheduler(applicationContext)
    val prefs = repo.getCurrentPrefs()
    val passwordHash = repo.readSavedPasswordHash()

    // Clear the initial countdown trigger while preserving any configured post-expiry guard window.
    repo.clearScheduledTimerOnly()
    TimerNotificationHelper.cancelScheduledNotification(applicationContext)

    updateForegroundNotification(prefs.baseUrl, isGuardCheck = false)

    if (passwordHash.isNullOrBlank()) {
      val msg = "No saved admin password hash found. Open the app and re-save your router password."
      repo.clearActiveGuard()
      scheduler.cancelGuardCheck()
      TimerNotificationHelper.cancelGuardActiveNotification(applicationContext)
      repo.recordEvent(success = false, title = "Scheduled Shutdown Failed", message = msg)
      TimerNotificationHelper.showExecutionResultNotification(
        context = applicationContext,
        success = false,
        message = msg,
      )
      return
    }

    val client = ZteRouterClient(wifiNetworkProvider = AndroidWifiNetworkProvider(applicationContext))
    val result = client.turnOffWifiWithPasswordHash(prefs.baseUrl, passwordHash)

    when (result) {
      is RouterActionResult.Success -> {
        val fullMsg =
          if (result.detail.isNullOrBlank()) result.message else "${result.message} ${result.detail}"
        repo.recordEvent(success = true, title = "Scheduled Wi-Fi Off Succeeded", message = fullMsg)
        TimerNotificationHelper.showExecutionResultNotification(
          context = applicationContext,
          success = true,
          message = fullMsg,
        )
      }
      is RouterActionResult.Error -> {
        repo.recordEvent(
          success = false,
          title = "Scheduled Shutdown Failed",
          message = result.message,
        )
        TimerNotificationHelper.showExecutionResultNotification(
          context = applicationContext,
          success = false,
          message = result.message,
        )
      }
    }

    // Activate post-expiry Keep-Off Guard if configured and still in the future.
    val guardUntil = prefs.guardUntilMillis
    val now = System.currentTimeMillis()
    if (guardUntil != null && guardUntil > now) {
      val nextCheck = minOf(now + WifiAlarmScheduler.GUARD_CHECK_INTERVAL_MS, guardUntil)
      scheduler.scheduleGuardCheck(nextCheck)
      TimerNotificationHelper.showGuardActiveNotification(
        context = applicationContext,
        baseUrl = prefs.baseUrl,
        guardUntilMillis = guardUntil,
        enforcementCount = 0,
      )
    } else if (guardUntil != null) {
      repo.clearActiveGuard()
      TimerNotificationHelper.cancelGuardActiveNotification(applicationContext)
    }
  }

  private suspend fun executeGuardCheck() {
    val repo = RouterPreferencesRepository(applicationContext)
    val scheduler = WifiAlarmScheduler(applicationContext)
    val prefs = repo.getCurrentPrefs()
    val guardUntil = prefs.guardUntilMillis
    val now = System.currentTimeMillis()

    if (guardUntil == null) {
      scheduler.cancelGuardCheck()
      TimerNotificationHelper.cancelGuardActiveNotification(applicationContext)
      return
    }

    if (now >= guardUntil) {
      finishGuardWindow(repo, scheduler, prefs.guardEnforcementCount, guardUntil)
      return
    }

    updateForegroundNotification(prefs.baseUrl, isGuardCheck = true)

    val wifiProvider = AndroidWifiNetworkProvider(applicationContext)
    if (!wifiProvider.isWifiConnected()) {
      // Fast path: phone is not connected to Wi-Fi, so router Wi-Fi is still off (or out of range).
      repo.recordGuardCheck(checkedAtMillis = now, reDisabledWifi = false)
      scheduleNextGuardStep(scheduler, now, guardUntil)
      return
    }

    val passwordHash = repo.readSavedPasswordHash()
    if (passwordHash.isNullOrBlank()) {
      repo.recordGuardCheck(checkedAtMillis = now, reDisabledWifi = false)
      repo.recordEvent(
        success = false,
        title = "Keep-Off Guard Missing Password",
        message = "Saved password hash was cleared; unable to enforce Wi-Fi off.",
      )
      scheduleNextGuardStep(scheduler, now, guardUntil)
      return
    }

    val client = ZteRouterClient(wifiNetworkProvider = wifiProvider)
    when (val checkResult = client.enforceWifiOffIfEnabled(prefs.baseUrl, passwordHash)) {
      is WifiGuardCheckResult.StillOff -> {
        repo.recordGuardCheck(checkedAtMillis = now, reDisabledWifi = false)
      }
      is WifiGuardCheckResult.DetectedOnAndDisabled -> {
        val newCount = prefs.guardEnforcementCount + 1
        repo.recordGuardCheck(checkedAtMillis = now, reDisabledWifi = true)
        val msg =
          listOfNotNull(
            "Detected Wi-Fi re-enabled on ${prefs.baseUrl} and turned it off immediately.",
            checkResult.detail,
          ).joinToString(" ")
        repo.recordEvent(
          success = true,
          title = "Guard Re-Disabled Wi-Fi (#$newCount)",
          message = msg,
        )
        TimerNotificationHelper.showExecutionResultNotification(
          context = applicationContext,
          success = true,
          message = msg,
          customTitle = getString(R.string.notif_guard_enforced_title),
        )
        TimerNotificationHelper.showGuardActiveNotification(
          context = applicationContext,
          baseUrl = prefs.baseUrl,
          guardUntilMillis = guardUntil,
          enforcementCount = newCount,
        )
      }
      is WifiGuardCheckResult.DetectedOnButFailedToDisable -> {
        repo.recordGuardCheck(checkedAtMillis = now, reDisabledWifi = false)
        val msg = "Detected Wi-Fi enabled on ${prefs.baseUrl}, but shutdown failed: ${checkResult.message}"
        repo.recordEvent(
          success = false,
          title = "Guard Enforcement Failed",
          message = msg,
        )
        TimerNotificationHelper.showExecutionResultNotification(
          context = applicationContext,
          success = false,
          message = msg,
          customTitle = getString(R.string.notif_guard_failed_title),
        )
      }
    }

    scheduleNextGuardStep(scheduler, System.currentTimeMillis(), guardUntil)
  }

  private suspend fun finishGuardWindow(
    repo: RouterPreferencesRepository,
    scheduler: WifiAlarmScheduler,
    enforcementCount: Int,
    guardUntil: Long,
  ) {
    scheduler.cancelGuardCheck()
    repo.clearActiveGuard()
    TimerNotificationHelper.cancelGuardActiveNotification(applicationContext)

    val endedAt = TimerScheduleCalculator.formatWallClockWithDay(guardUntil)
    val summary =
      if (enforcementCount > 0) {
        "Keep-Off window ended at $endedAt. Re-disabled Wi-Fi $enforcementCount time(s)."
      } else {
        "Keep-Off window ended at $endedAt. Router Wi-Fi remained off."
      }
    repo.recordEvent(
      success = true,
      title = "Keep-Off Window Completed",
      message = summary,
    )
    TimerNotificationHelper.showExecutionResultNotification(
      context = applicationContext,
      success = true,
      message = summary,
      customTitle = getString(R.string.notif_guard_completed_title),
    )
  }

  private fun scheduleNextGuardStep(
    scheduler: WifiAlarmScheduler,
    nowMillis: Long,
    guardUntilMillis: Long,
  ) {
    val nextCheck = minOf(nowMillis + WifiAlarmScheduler.GUARD_CHECK_INTERVAL_MS, guardUntilMillis)
    if (nextCheck > nowMillis) {
      scheduler.scheduleGuardCheck(nextCheck)
    }
  }

  private fun updateForegroundNotification(baseUrl: String, isGuardCheck: Boolean) {
    TimerNotificationHelper.updateExecutingNotification(
      context = applicationContext,
      baseUrl = baseUrl,
      isGuardCheck = isGuardCheck,
    )
  }

  private fun startShortForeground(notification: android.app.Notification) {
    val fgsType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE
      } else {
        0
      }
    ServiceCompat.startForeground(
      this,
      TimerNotificationHelper.NOTIFICATION_ID_EXECUTING,
      notification,
      fgsType,
    )
  }

  override fun onTimeout(startId: Int, fgsType: Int) {
    executionJob?.cancel()
    releaseWakeLock()
    runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
    stopSelf(startId)
  }

  override fun onDestroy() {
    executionJob?.cancel()
    serviceScope.cancel()
    releaseWakeLock()
    super.onDestroy()
  }

  private fun acquireWakeLock() {
    runCatching {
      val pm = getSystemService(PowerManager::class.java) ?: return
      val lock =
        pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RouterWifiTimer:ShutdownWakeLock").apply {
          setReferenceCounted(false)
          acquire(WAKE_LOCK_TIMEOUT_MS)
        }
      wakeLock = lock
    }
  }

  private fun releaseWakeLock() {
    wakeLock?.let { lock ->
      if (lock.isHeld) {
        runCatching { lock.release() }
      }
    }
    wakeLock = null
  }

  companion object {
    const val ACTION_EXECUTE_WIFI_OFF = "com.markcs.zterouterwifitimer.action.EXECUTE_WIFI_OFF"
    const val ACTION_GUARD_CHECK = "com.markcs.zterouterwifitimer.action.GUARD_CHECK"
    private const val WAKE_LOCK_TIMEOUT_MS = 60_000L
  }
}
