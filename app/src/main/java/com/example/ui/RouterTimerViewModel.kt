package com.example.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.KeepOffMode
import com.example.data.RouterPreferencesRepository
import com.example.data.RouterTimerPrefs
import com.example.network.AndroidWifiNetworkProvider
import com.example.network.RouterActionResult
import com.example.network.WifiGuardCheckResult
import com.example.network.ZteRouterClient
import com.example.scheduler.TimerNotificationHelper
import com.example.scheduler.TimerScheduleCalculator
import com.example.scheduler.WifiAlarmScheduler
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class ScheduleTab {
  EXACT_TIME,
  IN_MINUTES,
}

data class AppPermissionState(
  val canScheduleExactAlarms: Boolean = true,
  val needsLocalNetworkPermission: Boolean = false,
  val hasLocalNetworkPermission: Boolean = true,
  val needsNotificationPermission: Boolean = false,
  val hasNotificationPermission: Boolean = true,
) {
  val hasAnyMissing: Boolean
    get() =
      !canScheduleExactAlarms ||
        (needsLocalNetworkPermission && !hasLocalNetworkPermission) ||
        (needsNotificationPermission && !hasNotificationPermission)
}

data class InlineStatusBanner(
  val isSuccess: Boolean,
  val title: String,
  val detail: String? = null,
)

data class PendingScheduleRequest(
  val triggerAtMillis: Long,
  val summary: String,
  val guardUntilMillis: Long? = null,
  val guardSummary: String? = null,
)

data class RouterTimerUiState(
  val baseUrlInput: String = ZteRouterClient.DEFAULT_BASE_URL,
  val passwordInput: String = "",
  val hasSavedPasswordHash: Boolean = false,
  val selectedTab: ScheduleTab = ScheduleTab.EXACT_TIME,
  val durationHoursInput: String = "",
  val durationMinutesInput: String = "30",
  // Keep Wi-Fi Off After Expiry configuration
  val keepOffEnabled: Boolean = false,
  val keepOffMode: KeepOffMode = KeepOffMode.DURATION,
  val keepOffHoursInput: String = "2",
  val keepOffMinutesInput: String = "0",
  val keepOffUntilHour: Int = 7,
  val keepOffUntilMinute: Int = 0,
  // Active schedule / guard state
  val scheduledTriggerAtMillis: Long? = null,
  val scheduledSummary: String? = null,
  val guardUntilMillis: Long? = null,
  val guardSummary: String? = null,
  val guardCheckCount: Int = 0,
  val guardEnforcementCount: Int = 0,
  val guardLastCheckedMillis: Long? = null,
  val isRunningGuardCheck: Boolean = false,
  val nowMillis: Long = System.currentTimeMillis(),
  val isTestingLogin: Boolean = false,
  val isTurningOffNow: Boolean = false,
  val loginStatusBanner: InlineStatusBanner? = null,
  val isWifiConnected: Boolean = false,
  val permissions: AppPermissionState = AppPermissionState(),
  val lastEventSuccess: Boolean? = null,
  val lastEventTitle: String? = null,
  val lastEventMessage: String? = null,
  val lastEventTimestampMillis: Long? = null,
  val showTurnOffConfirmDialog: Boolean = false,
  val pendingScheduleNeedingPassword: PendingScheduleRequest? = null,
  val requestOpenExactAlarmSettings: Boolean = false,
  val snackbarMessage: String? = null,
) {
  val hasActiveTimer: Boolean
    get() = scheduledTriggerAtMillis != null && scheduledTriggerAtMillis > nowMillis

  val hasActiveGuard: Boolean
    get() = !hasActiveTimer && guardUntilMillis != null && guardUntilMillis > nowMillis

  val hasQueuedGuardForTimer: Boolean
    get() =
      hasActiveTimer &&
        guardUntilMillis != null &&
        scheduledTriggerAtMillis != null &&
        guardUntilMillis > scheduledTriggerAtMillis

  val remainingMillis: Long
    get() = ((scheduledTriggerAtMillis ?: 0L) - nowMillis).coerceAtLeast(0L)

  val guardRemainingMillis: Long
    get() = ((guardUntilMillis ?: 0L) - nowMillis).coerceAtLeast(0L)
}

private data class LocalUiOverrides(
  val baseUrlDraft: String? = null,
  val passwordInput: String = "",
  val selectedTab: ScheduleTab = ScheduleTab.EXACT_TIME,
  val durationHoursInput: String = "",
  val durationMinutesInput: String = "30",
  val keepOffEnabledDraft: Boolean? = null,
  val keepOffModeDraft: KeepOffMode? = null,
  val keepOffHoursDraft: String? = null,
  val keepOffMinutesDraft: String? = null,
  val keepOffUntilHourDraft: Int? = null,
  val keepOffUntilMinuteDraft: Int? = null,
  val isTestingLogin: Boolean = false,
  val isTurningOffNow: Boolean = false,
  val isRunningGuardCheck: Boolean = false,
  val loginStatusBanner: InlineStatusBanner? = null,
  val isWifiConnected: Boolean = false,
  val permissions: AppPermissionState = AppPermissionState(),
  val showTurnOffConfirmDialog: Boolean = false,
  val pendingScheduleNeedingPassword: PendingScheduleRequest? = null,
  val requestOpenExactAlarmSettings: Boolean = false,
  val snackbarMessage: String? = null,
)

class RouterTimerViewModel internal constructor(
  application: Application,
  private val repository: RouterPreferencesRepository,
  private val wifiNetworkProvider: AndroidWifiNetworkProvider = AndroidWifiNetworkProvider(application),
  private val routerClient: ZteRouterClient = ZteRouterClient(wifiNetworkProvider = wifiNetworkProvider),
  private val alarmScheduler: WifiAlarmScheduler = WifiAlarmScheduler(application),
) : AndroidViewModel(application) {

  constructor(application: Application) : this(
    application = application,
    repository = RouterPreferencesRepository(application),
  )

  private val localState = MutableStateFlow(LocalUiOverrides())
  private val clockFlow = MutableStateFlow(System.currentTimeMillis())

  private val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
    android.util.Log.e("RouterTimerVM", "Action failed", throwable)
    val detail =
      throwable.message?.takeIf { msg -> msg.isNotBlank() } ?: throwable.javaClass.simpleName
    val originFrame =
      throwable.stackTrace.firstOrNull { it.className.startsWith("com.example.") }
        ?.let { " (${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber})" }
        .orEmpty()
    localState.update {
      it.copy(
        isTestingLogin = false,
        isTurningOffNow = false,
        isRunningGuardCheck = false,
        snackbarMessage = "Action failed: $detail$originFrame",
      )
    }
  }

  private fun launchSafely(block: suspend CoroutineScope.() -> Unit) {
    viewModelScope.launch(coroutineExceptionHandler, block = block)
  }

  private var wifiNetworkCallback: ConnectivityManager.NetworkCallback? = null
  private var lastAutoGuardCheckAtMillis: Long = 0L

  val uiState: StateFlow<RouterTimerUiState> =
    combine(repository.prefsFlow, localState, clockFlow) { prefs: RouterTimerPrefs, local, now ->
        val defaultKeepOffHours = (prefs.keepOffDurationMinutes / 60).toString()
        val defaultKeepOffMinutes = (prefs.keepOffDurationMinutes % 60).toString()

        RouterTimerUiState(
          baseUrlInput = local.baseUrlDraft ?: prefs.baseUrl,
          passwordInput = local.passwordInput,
          hasSavedPasswordHash = prefs.hasSavedPasswordHash,
          selectedTab = local.selectedTab,
          durationHoursInput = local.durationHoursInput,
          durationMinutesInput = local.durationMinutesInput,
          keepOffEnabled = local.keepOffEnabledDraft ?: prefs.keepOffEnabled,
          keepOffMode = local.keepOffModeDraft ?: prefs.keepOffMode,
          keepOffHoursInput = local.keepOffHoursDraft ?: defaultKeepOffHours,
          keepOffMinutesInput = local.keepOffMinutesDraft ?: defaultKeepOffMinutes,
          keepOffUntilHour = local.keepOffUntilHourDraft ?: prefs.keepOffUntilHour,
          keepOffUntilMinute = local.keepOffUntilMinuteDraft ?: prefs.keepOffUntilMinute,
          scheduledTriggerAtMillis = prefs.scheduledTriggerAtMillis,
          scheduledSummary = prefs.scheduledSummary,
          guardUntilMillis = prefs.guardUntilMillis,
          guardSummary = prefs.guardSummary,
          guardCheckCount = prefs.guardCheckCount,
          guardEnforcementCount = prefs.guardEnforcementCount,
          guardLastCheckedMillis = prefs.guardLastCheckedMillis,
          isRunningGuardCheck = local.isRunningGuardCheck,
          nowMillis = now,
          isTestingLogin = local.isTestingLogin,
          isTurningOffNow = local.isTurningOffNow,
          loginStatusBanner = local.loginStatusBanner,
          isWifiConnected = local.isWifiConnected,
          permissions = local.permissions,
          lastEventSuccess = prefs.lastEventSuccess,
          lastEventTitle = prefs.lastEventTitle,
          lastEventMessage = prefs.lastEventMessage,
          lastEventTimestampMillis = prefs.lastEventTimestampMillis,
          showTurnOffConfirmDialog = local.showTurnOffConfirmDialog,
          pendingScheduleNeedingPassword = local.pendingScheduleNeedingPassword,
          requestOpenExactAlarmSettings = local.requestOpenExactAlarmSettings,
          snackbarMessage = local.snackbarMessage,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = RouterTimerUiState(),
      )

  init {
    refreshEnvironmentState()
    registerWifiReconnectWatcher()

    // Display-only 1-second clock tick for the live countdown readout while UI is visible.
    // Actual timer and guard execution is driven by AlarmManager.setExactAndAllowWhileIdle.
    viewModelScope.launch {
      while (isActive) {
        clockFlow.value = System.currentTimeMillis()
        delay(1_000L)
      }
    }
  }

  private fun registerWifiReconnectWatcher() {
    runCatching {
      val cm = getApplication<Application>().getSystemService(ConnectivityManager::class.java) ?: return
      val request =
        NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
      val callback =
        object : ConnectivityManager.NetworkCallback() {
          override fun onAvailable(network: Network) {
            runCatching {
              localState.update { it.copy(isWifiConnected = true) }
              val now = System.currentTimeMillis()
              if (
                uiState.value.hasActiveGuard &&
                  !localState.value.isRunningGuardCheck &&
                  now - lastAutoGuardCheckAtMillis >= AUTO_WIFI_CHECK_DEBOUNCE_MS
              ) {
                lastAutoGuardCheckAtMillis = now
                runGuardCheckNow(isAutomatic = true)
              }
            }
          }

          override fun onLost(network: Network) {
            runCatching {
              localState.update { it.copy(isWifiConnected = wifiNetworkProvider.isWifiConnected()) }
            }
          }
        }
      cm.registerNetworkCallback(request, callback)
      wifiNetworkCallback = callback
    }
  }

  override fun onCleared() {
    runCatching {
      val cm = getApplication<Application>().getSystemService(ConnectivityManager::class.java)
      wifiNetworkCallback?.let { cb -> cm?.unregisterNetworkCallback(cb) }
    }
    wifiNetworkCallback = null
    super.onCleared()
  }

  fun refreshEnvironmentState() {
    runCatching {
      val ctx = getApplication<Application>()
      val needsLocalNet = Build.VERSION.SDK_INT >= 37
      val hasLocalNet =
        if (needsLocalNet) {
          runCatching {
              ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_LOCAL_NETWORK) ==
                PackageManager.PERMISSION_GRANTED
            }
            .getOrDefault(true)
        } else {
          true
        }

      val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
      val hasNotif = TimerNotificationHelper.canPostNotifications(ctx)

      val permissions =
        AppPermissionState(
          canScheduleExactAlarms = alarmScheduler.canScheduleExactAlarms(),
          needsLocalNetworkPermission = needsLocalNet,
          hasLocalNetworkPermission = hasLocalNet,
          needsNotificationPermission = needsNotif,
          hasNotificationPermission = hasNotif,
        )

      localState.update {
        it.copy(
          permissions = permissions,
          isWifiConnected = wifiNetworkProvider.isWifiConnected(),
        )
      }
    }
  }

  fun onBaseUrlChanged(value: String) {
    localState.update { it.copy(baseUrlDraft = value) }
  }

  fun onPasswordInputChanged(value: String) {
    localState.update { it.copy(passwordInput = value) }
  }

  fun onSelectTab(tab: ScheduleTab) {
    localState.update { it.copy(selectedTab = tab) }
  }

  fun onDurationHoursChanged(value: String) {
    val digits = value.filter { it.isDigit() }.take(2)
    localState.update { it.copy(durationHoursInput = digits) }
  }

  fun onDurationMinutesChanged(value: String) {
    val digits = value.filter { it.isDigit() }.take(4)
    localState.update { it.copy(durationMinutesInput = digits) }
  }

  fun onQuickMinuteChipSelected(minutes: Int) {
    localState.update {
      it.copy(
        durationHoursInput = "",
        durationMinutesInput = minutes.toString(),
      )
    }
  }

  fun onKeepOffEnabledChanged(enabled: Boolean) {
    localState.update { it.copy(keepOffEnabledDraft = enabled) }
    val current = uiState.value
    launchSafely {
      repository.saveKeepOffConfig(
        enabled = enabled,
        mode = current.keepOffMode,
        durationMinutes = currentKeepOffDurationTotalMinutes(current),
        untilHour = current.keepOffUntilHour,
        untilMinute = current.keepOffUntilMinute,
      )
    }
  }

  fun onKeepOffModeChanged(mode: KeepOffMode) {
    localState.update { it.copy(keepOffModeDraft = mode) }
    val current = uiState.value
    launchSafely {
      repository.saveKeepOffConfig(
        enabled = current.keepOffEnabled,
        mode = mode,
        durationMinutes = currentKeepOffDurationTotalMinutes(current),
        untilHour = current.keepOffUntilHour,
        untilMinute = current.keepOffUntilMinute,
      )
    }
  }

  fun onKeepOffHoursChanged(value: String) {
    val digits = value.filter { it.isDigit() }.take(2)
    localState.update { it.copy(keepOffHoursDraft = digits) }
    val hours = digits.toIntOrNull() ?: 0
    val minutes = uiState.value.keepOffMinutesInput.toIntOrNull() ?: 0
    val total = hours * 60 + minutes
    if (total > 0) {
      persistKeepOffDuration(total)
    }
  }

  fun onKeepOffMinutesChanged(value: String) {
    val digits = value.filter { it.isDigit() }.take(3)
    localState.update { it.copy(keepOffMinutesDraft = digits) }
    val hours = uiState.value.keepOffHoursInput.toIntOrNull() ?: 0
    val minutes = digits.toIntOrNull() ?: 0
    val total = hours * 60 + minutes
    if (total > 0) {
      persistKeepOffDuration(total)
    }
  }

  fun onKeepOffQuickDurationSelected(totalMinutes: Int) {
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    localState.update {
      it.copy(
        keepOffHoursDraft = hours.toString(),
        keepOffMinutesDraft = minutes.toString(),
      )
    }
    persistKeepOffDuration(totalMinutes)
  }

  fun onKeepOffUntilTimeSelected(hour24: Int, minute: Int) {
    val safeHour = hour24.coerceIn(0, 23)
    val safeMinute = minute.coerceIn(0, 59)
    localState.update {
      it.copy(
        keepOffModeDraft = KeepOffMode.UNTIL_TIME,
        keepOffUntilHourDraft = safeHour,
        keepOffUntilMinuteDraft = safeMinute,
      )
    }
    val current = uiState.value
    launchSafely {
      repository.saveKeepOffConfig(
        enabled = current.keepOffEnabled,
        mode = KeepOffMode.UNTIL_TIME,
        durationMinutes = currentKeepOffDurationTotalMinutes(current),
        untilHour = safeHour,
        untilMinute = safeMinute,
      )
    }
  }

  private fun persistKeepOffDuration(totalMinutes: Int) {
    val current = uiState.value
    launchSafely {
      repository.saveKeepOffConfig(
        enabled = current.keepOffEnabled,
        mode = current.keepOffMode,
        durationMinutes = totalMinutes.coerceAtLeast(1),
        untilHour = current.keepOffUntilHour,
        untilMinute = current.keepOffUntilMinute,
      )
    }
  }

  private fun currentKeepOffDurationTotalMinutes(state: RouterTimerUiState): Int {
    val h = state.keepOffHoursInput.toIntOrNull() ?: 0
    val m = state.keepOffMinutesInput.toIntOrNull() ?: 0
    return (h * 60 + m).coerceAtLeast(1)
  }

  fun saveRouterSettings() {
    launchSafely {
      val current = uiState.value
      val normalized = ZteRouterClient.normalizeBaseUrl(current.baseUrlInput)
      if (normalized == null) {
        emitSnackbar("Enter a valid router URL (e.g. http://192.168.0.1).")
        return@launchSafely
      }
      repository.saveBaseUrl(normalized)
      val pwd = current.passwordInput
      if (pwd.isNotEmpty()) {
        val savedHash = repository.savePasswordAsEncryptedHash(pwd)
        if (savedHash != null) {
          localState.update {
            it.copy(
              baseUrlDraft = normalized,
              passwordInput = "",
              snackbarMessage = "Router URL & Keystore-encrypted password hash saved.",
            )
          }
        } else {
          localState.update {
            it.copy(
              baseUrlDraft = normalized,
              snackbarMessage = "Router URL saved, but Android Keystore could not encrypt the password hash on this device.",
            )
          }
        }
      } else {
        localState.update {
          it.copy(
            baseUrlDraft = normalized,
            snackbarMessage = "Router URL saved.",
          )
        }
      }
    }
  }

  fun clearSavedPasswordHash() {
    launchSafely {
      repository.clearSavedPasswordHash()
      localState.update {
        it.copy(
          passwordInput = "",
          loginStatusBanner = null,
          snackbarMessage = "Saved password hash cleared.",
        )
      }
    }
  }

  fun testLogin() {
    launchSafely {
      val current = uiState.value
      val normalizedUrl = ZteRouterClient.normalizeBaseUrl(current.baseUrlInput)
      if (normalizedUrl == null) {
        localState.update {
          it.copy(
            loginStatusBanner =
              InlineStatusBanner(
                isSuccess = false,
                title = "Invalid router URL",
                detail = "Use format http://192.168.0.1",
              )
          )
        }
        return@launchSafely
      }

      repository.saveBaseUrl(normalizedUrl)
      val passwordHash =
        resolveAndPersistPasswordHash(current.passwordInput)
          ?: current.passwordInput.takeIf { it.isNotEmpty() }?.let { ZteRouterClient.sha256Upper(it) }
      if (passwordHash.isNullOrBlank()) {
        localState.update {
          it.copy(
            loginStatusBanner =
              InlineStatusBanner(
                isSuccess = false,
                title = "Password required",
                detail = "Enter the router admin password to test login.",
              )
          )
        }
        return@launchSafely
      }

      localState.update {
        it.copy(
          baseUrlDraft = normalizedUrl,
          passwordInput = "",
          isTestingLogin = true,
          loginStatusBanner = null,
        )
      }
      refreshEnvironmentState()

      val result = routerClient.testLoginWithPasswordHash(normalizedUrl, passwordHash)
      when (result) {
        is RouterActionResult.Success -> {
          localState.update {
            it.copy(
              isTestingLogin = false,
              loginStatusBanner =
                InlineStatusBanner(
                  isSuccess = true,
                  title = result.message,
                  detail = result.detail,
                ),
            )
          }
          repository.recordEvent(
            success = true,
            title = "Login Test Passed",
            message = listOfNotNull(result.message, result.detail).joinToString(" • "),
          )
        }
        is RouterActionResult.Error -> {
          localState.update {
            it.copy(
              isTestingLogin = false,
              loginStatusBanner =
                InlineStatusBanner(
                  isSuccess = false,
                  title = result.message,
                  detail = result.errorCode?.let { code -> "Router code: $code" },
                ),
            )
          }
          repository.recordEvent(
            success = false,
            title = "Login Test Failed",
            message = result.message,
          )
        }
      }
    }
  }

  fun requestTurnOffNowConfirmation() {
    localState.update { it.copy(showTurnOffConfirmDialog = true) }
  }

  fun dismissTurnOffNowConfirmation() {
    localState.update { it.copy(showTurnOffConfirmDialog = false) }
  }

  fun confirmTurnOffWifiNow() {
    localState.update { it.copy(showTurnOffConfirmDialog = false) }
    launchSafely {
      val current = uiState.value
      val normalizedUrl = ZteRouterClient.normalizeBaseUrl(current.baseUrlInput)
      if (normalizedUrl == null) {
        emitSnackbar("Invalid router URL. Example: http://192.168.0.1")
        return@launchSafely
      }

      repository.saveBaseUrl(normalizedUrl)
      val passwordHash =
        resolveAndPersistPasswordHash(current.passwordInput)
          ?: current.passwordInput.takeIf { it.isNotEmpty() }?.let { ZteRouterClient.sha256Upper(it) }
      if (passwordHash.isNullOrBlank()) {
        emitSnackbar("Enter your router admin password first.")
        return@launchSafely
      }

      localState.update {
        it.copy(
          baseUrlDraft = normalizedUrl,
          passwordInput = "",
          isTurningOffNow = true,
        )
      }

      val result = routerClient.turnOffWifiWithPasswordHash(normalizedUrl, passwordHash)
      when (result) {
        is RouterActionResult.Success -> {
          val summary = listOfNotNull(result.message, result.detail).joinToString(" ")
          repository.recordEvent(
            success = true,
            title = "Manual Wi-Fi Off Sent",
            message = summary,
          )
          TimerNotificationHelper.showExecutionResultNotification(
            context = getApplication(),
            success = true,
            message = summary,
          )
          localState.update {
            it.copy(
              isTurningOffNow = false,
              loginStatusBanner =
                InlineStatusBanner(
                  isSuccess = true,
                  title = result.message,
                  detail = result.detail,
                ),
              snackbarMessage = result.message,
            )
          }
        }
        is RouterActionResult.Error -> {
          repository.recordEvent(
            success = false,
            title = "Manual Wi-Fi Off Failed",
            message = result.message,
          )
          TimerNotificationHelper.showExecutionResultNotification(
            context = getApplication(),
            success = false,
            message = result.message,
          )
          localState.update {
            it.copy(
              isTurningOffNow = false,
              loginStatusBanner =
                InlineStatusBanner(
                  isSuccess = false,
                  title = result.message,
                  detail = result.errorCode?.let { code -> "Router code: $code" },
                ),
              snackbarMessage = result.message,
            )
          }
        }
      }
      refreshEnvironmentState()
    }
  }

  fun scheduleExactTime(hour24: Int, minute: Int) {
    val calc = TimerScheduleCalculator.computeNextExactTime(hour24, minute)
    val label = "Exact time (${TimerScheduleCalculator.formatWallClockWithDay(calc.triggerAtMillis)})"
    initiateSchedule(calc.triggerAtMillis, label)
  }

  fun scheduleDurationCountdown() {
    val current = uiState.value
    val hours = current.durationHoursInput.toIntOrNull() ?: 0
    val minutes = current.durationMinutesInput.toIntOrNull() ?: 0
    val triggerAt = TimerScheduleCalculator.computeDurationTriggerMillis(hours, minutes)
    if (triggerAt == null) {
      emitSnackbar("Enter at least 1 minute to schedule a timer.")
      return
    }
    val shortDuration =
      TimerScheduleCalculator.formatShortDuration(triggerAt - System.currentTimeMillis())
    initiateSchedule(triggerAt, "Countdown ($shortDuration)")
  }

  fun submitPasswordForPendingSchedule(plaintextPassword: String) {
    val pending = localState.value.pendingScheduleNeedingPassword ?: return
    if (plaintextPassword.isBlank()) {
      emitSnackbar("Admin password cannot be empty.")
      return
    }
    localState.update { it.copy(pendingScheduleNeedingPassword = null) }
    launchSafely {
      val savedHash = repository.savePasswordAsEncryptedHash(plaintextPassword)
      if (savedHash == null) {
        emitSnackbar("Android Keystore encryption failed on this device; could not arm scheduled timer.")
        return@launchSafely
      }
      finalizeSchedule(
        triggerAtMillis = pending.triggerAtMillis,
        summary = pending.summary,
        guardUntilMillis = pending.guardUntilMillis,
        guardSummary = pending.guardSummary,
      )
    }
  }

  fun dismissPasswordSchedulePrompt() {
    localState.update { it.copy(pendingScheduleNeedingPassword = null) }
  }

  private fun computeGuardWindowForTrigger(
    state: RouterTimerUiState,
    triggerAtMillis: Long,
  ): Pair<Long?, String?> {
    if (!state.keepOffEnabled) return null to null

    return when (state.keepOffMode) {
      KeepOffMode.DURATION -> {
        val hours = state.keepOffHoursInput.toIntOrNull() ?: 0
        val minutes = state.keepOffMinutesInput.toIntOrNull() ?: 0
        val guardEnd =
          TimerScheduleCalculator.computeGuardUntilDurationMillis(
            expiryMillis = triggerAtMillis,
            durationHours = hours,
            durationMinutes = minutes,
          )
        if (guardEnd == null) {
          null to null
        } else {
          val durStr = TimerScheduleCalculator.formatShortDuration(guardEnd - triggerAtMillis)
          guardEnd to "For $durStr after expiry"
        }
      }
      KeepOffMode.UNTIL_TIME -> {
        val guardEnd =
          TimerScheduleCalculator.computeGuardUntilTimeMillis(
            expiryMillis = triggerAtMillis,
            hour24 = state.keepOffUntilHour,
            minute = state.keepOffUntilMinute,
          )
        val endLabel = TimerScheduleCalculator.formatWallClockWithDay(guardEnd)
        guardEnd to "Until $endLabel"
      }
    }
  }

  private fun initiateSchedule(triggerAtMillis: Long, summary: String) {
    launchSafely {
      val current = uiState.value
      val normalizedUrl = ZteRouterClient.normalizeBaseUrl(current.baseUrlInput)
      if (normalizedUrl == null) {
        emitSnackbar("Enter a valid router URL before scheduling.")
        return@launchSafely
      }
      repository.saveBaseUrl(normalizedUrl)
      localState.update { it.copy(baseUrlDraft = normalizedUrl) }

      if (current.keepOffEnabled && current.keepOffMode == KeepOffMode.DURATION) {
        val keepOffHours = current.keepOffHoursInput.toIntOrNull() ?: 0
        val keepOffMinutes = current.keepOffMinutesInput.toIntOrNull() ?: 0
        if (keepOffHours * 60 + keepOffMinutes <= 0) {
          emitSnackbar("Enter a Keep-Off duration of at least 1 minute.")
          return@launchSafely
        }
      }

      if (!alarmScheduler.canScheduleExactAlarms()) {
        localState.update {
          it.copy(
            requestOpenExactAlarmSettings = true,
            snackbarMessage = "Grant Exact Alarm permission to schedule Doze-safe Wi-Fi shutdown.",
          )
        }
        return@launchSafely
      }

      val (guardUntilMillis, guardSummary) = computeGuardWindowForTrigger(current, triggerAtMillis)

      val passwordHash = resolveAndPersistPasswordHash(current.passwordInput)
      if (passwordHash.isNullOrBlank()) {
        if (current.passwordInput.isNotEmpty()) {
          emitSnackbar("Android Keystore encryption failed on this device; could not save password hash.")
          return@launchSafely
        }
        localState.update {
          it.copy(
            pendingScheduleNeedingPassword =
              PendingScheduleRequest(
                triggerAtMillis = triggerAtMillis,
                summary = summary,
                guardUntilMillis = guardUntilMillis,
                guardSummary = guardSummary,
              )
          )
        }
        return@launchSafely
      }

      localState.update { it.copy(passwordInput = "") }
      finalizeSchedule(triggerAtMillis, summary, guardUntilMillis, guardSummary)
    }
  }

  private suspend fun finalizeSchedule(
    triggerAtMillis: Long,
    summary: String,
    guardUntilMillis: Long?,
    guardSummary: String?,
  ) {
    val prefs = repository.getCurrentPrefs()
    alarmScheduler.cancelGuardCheck()
    TimerNotificationHelper.cancelGuardActiveNotification(getApplication())

    val scheduled = alarmScheduler.scheduleExact(triggerAtMillis)
    if (!scheduled) {
      localState.update {
        it.copy(
          requestOpenExactAlarmSettings = true,
          snackbarMessage = "Exact alarm permission is required by Android to schedule this timer.",
        )
      }
      return
    }

    try {
      repository.saveScheduledTimer(
        triggerAtMillis = triggerAtMillis,
        summary = summary,
        guardUntilMillis = guardUntilMillis,
        guardSummary = guardSummary,
      )
    } catch (t: Throwable) {
      alarmScheduler.cancelAlarm()
      throw t
    }

    val wallClock = TimerScheduleCalculator.formatWallClockWithDay(triggerAtMillis)
    val eventMsg =
      if (guardUntilMillis != null) {
        val guardEnd = TimerScheduleCalculator.formatWallClockWithDay(guardUntilMillis)
        "Wi-Fi on ${prefs.baseUrl} set to turn off at $wallClock and remain guarded off until $guardEnd."
      } else {
        "Wi-Fi on ${prefs.baseUrl} set to turn off at $wallClock."
      }

    repository.recordEvent(
      success = true,
      title = "Timer Scheduled",
      message = eventMsg,
    )
    TimerNotificationHelper.showScheduledNotification(
      context = getApplication(),
      baseUrl = prefs.baseUrl,
      triggerAtMillis = triggerAtMillis,
      guardUntilMillis = guardUntilMillis,
    )
    clockFlow.value = System.currentTimeMillis()
    emitSnackbar(
      if (guardUntilMillis != null) {
        "Scheduled off at $wallClock • Guard until ${TimerScheduleCalculator.formatWallClockWithDay(guardUntilMillis)}."
      } else {
        "Wi-Fi shutdown scheduled for $wallClock."
      }
    )
  }

  fun cancelScheduledTimer() {
    launchSafely {
      alarmScheduler.cancelAll()
      repository.clearScheduledTimerAndGuard()
      TimerNotificationHelper.cancelScheduledNotification(getApplication())
      TimerNotificationHelper.cancelGuardActiveNotification(getApplication())
      repository.recordEvent(
        success = true,
        title = "Timer Cancelled",
        message = "Scheduled router Wi-Fi shutdown was cancelled.",
      )
      emitSnackbar("Scheduled Wi-Fi timer cancelled.")
    }
  }

  fun stopActiveGuard() {
    launchSafely {
      alarmScheduler.cancelGuardCheck()
      repository.clearActiveGuard()
      TimerNotificationHelper.cancelGuardActiveNotification(getApplication())
      repository.recordEvent(
        success = true,
        title = "Keep-Off Guard Stopped",
        message = "Stopped monitoring router Wi-Fi.",
      )
      emitSnackbar("Keep-Off Guard stopped.")
    }
  }

  fun runGuardCheckNow(isAutomatic: Boolean = false) {
    if (localState.value.isRunningGuardCheck) return
    launchSafely {
      val prefs = repository.getCurrentPrefs()
      val guardUntil = prefs.guardUntilMillis
      val now = System.currentTimeMillis()
      if (guardUntil == null || now >= guardUntil) {
        alarmScheduler.cancelGuardCheck()
        repository.clearActiveGuard()
        TimerNotificationHelper.cancelGuardActiveNotification(getApplication())
        return@launchSafely
      }

      val passwordHash = repository.readSavedPasswordHash()
      if (passwordHash.isNullOrBlank()) {
        if (!isAutomatic) emitSnackbar("No saved password hash available for guard check.")
        return@launchSafely
      }

      localState.update { it.copy(isRunningGuardCheck = true) }
      try {
        val result = routerClient.enforceWifiOffIfEnabled(prefs.baseUrl, passwordHash)
        when (result) {
          is WifiGuardCheckResult.StillOff -> {
            repository.recordGuardCheck(checkedAtMillis = System.currentTimeMillis(), reDisabledWifi = false)
            if (!isAutomatic) {
              emitSnackbar("Confirmed: ${result.reason}")
            }
          }
          is WifiGuardCheckResult.DetectedOnAndDisabled -> {
            val newCount = prefs.guardEnforcementCount + 1
            repository.recordGuardCheck(checkedAtMillis = System.currentTimeMillis(), reDisabledWifi = true)
            val msg =
              listOfNotNull(
                "Detected Wi-Fi enabled on ${prefs.baseUrl} and turned it off immediately.",
                result.detail,
              ).joinToString(" ")
            repository.recordEvent(
              success = true,
              title = "Guard Re-Disabled Wi-Fi (#$newCount)",
              message = msg,
            )
            TimerNotificationHelper.showExecutionResultNotification(
              context = getApplication(),
              success = true,
              message = msg,
              customTitle = "Router Wi-Fi Re-Disabled",
            )
            TimerNotificationHelper.showGuardActiveNotification(
              context = getApplication(),
              baseUrl = prefs.baseUrl,
              guardUntilMillis = guardUntil,
              enforcementCount = newCount,
            )
            emitSnackbar("Wi-Fi was detected ON and turned off immediately.")
          }
          is WifiGuardCheckResult.DetectedOnButFailedToDisable -> {
            repository.recordGuardCheck(checkedAtMillis = System.currentTimeMillis(), reDisabledWifi = false)
            repository.recordEvent(
              success = false,
              title = "Guard Enforcement Failed",
              message = result.message,
            )
            emitSnackbar("Wi-Fi detected ON, but shutdown failed: ${result.message}")
          }
        }
      } finally {
        localState.update { it.copy(isRunningGuardCheck = false) }
        refreshEnvironmentState()
      }
    }
  }

  fun consumeExactAlarmSettingsNavigation() {
    localState.update { it.copy(requestOpenExactAlarmSettings = false) }
  }

  fun consumeSnackbar() {
    localState.update { it.copy(snackbarMessage = null) }
  }

  private suspend fun resolveAndPersistPasswordHash(inMemoryPlaintext: String): String? {
    if (inMemoryPlaintext.isNotEmpty()) {
      return repository.savePasswordAsEncryptedHash(inMemoryPlaintext)
    }
    return repository.readSavedPasswordHash()
  }

  private fun emitSnackbar(message: String) {
    localState.update { it.copy(snackbarMessage = message) }
  }

  companion object {
    private const val AUTO_WIFI_CHECK_DEBOUNCE_MS = 10_000L
  }
}
