package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.scheduler.TimerNotificationHelper
import com.example.scheduler.WifiAlarmScheduler
import com.example.ui.RouterTimerViewModel
import com.example.ui.RouterWifiTimerScreen
import com.example.ui.theme.RouterWifiTimerTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    runCatching { TimerNotificationHelper.ensureChannels(applicationContext) }
    enableEdgeToEdge()

    setContent {
      RouterWifiTimerTheme {
        val viewModel: RouterTimerViewModel = viewModel()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current

        val notificationPermissionLauncher =
          rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.refreshEnvironmentState()
          }

        val localNetworkPermissionLauncher =
          rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.refreshEnvironmentState()
          }

        // Refresh Wi-Fi and permission state whenever the activity resumes (e.g., after exact alarm settings).
        DisposableEffect(lifecycleOwner) {
          val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
              viewModel.refreshEnvironmentState()
            }
          }
          lifecycleOwner.lifecycle.addObserver(observer)
          onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        // Navigate to system Exact Alarm settings when scheduling requires permission.
        LaunchedEffect(uiState.requestOpenExactAlarmSettings) {
          if (uiState.requestOpenExactAlarmSettings) {
            viewModel.consumeExactAlarmSettingsNavigation()
            runCatching {
              context.startActivity(WifiAlarmScheduler.createExactAlarmSettingsIntent(context))
            }
          }
        }

        RouterWifiTimerScreen(
          uiState = uiState,
          onBaseUrlChanged = viewModel::onBaseUrlChanged,
          onPasswordChanged = viewModel::onPasswordInputChanged,
          onSaveSettings = viewModel::saveRouterSettings,
          onClearPasswordHash = viewModel::clearSavedPasswordHash,
          onTestLogin = viewModel::testLogin,
          onRequestTurnOffNow = viewModel::requestTurnOffNowConfirmation,
          onDismissTurnOffConfirm = viewModel::dismissTurnOffNowConfirmation,
          onConfirmTurnOffNow = viewModel::confirmTurnOffWifiNow,
          onSelectTab = viewModel::onSelectTab,
          onDurationHoursChanged = viewModel::onDurationHoursChanged,
          onDurationMinutesChanged = viewModel::onDurationMinutesChanged,
          onQuickMinuteSelected = viewModel::onQuickMinuteChipSelected,
          onKeepOffEnabledChanged = viewModel::onKeepOffEnabledChanged,
          onKeepOffModeChanged = viewModel::onKeepOffModeChanged,
          onKeepOffHoursChanged = viewModel::onKeepOffHoursChanged,
          onKeepOffMinutesChanged = viewModel::onKeepOffMinutesChanged,
          onKeepOffQuickDurationSelected = viewModel::onKeepOffQuickDurationSelected,
          onKeepOffUntilTimeSelected = viewModel::onKeepOffUntilTimeSelected,
          onScheduleExactTime = viewModel::scheduleExactTime,
          onScheduleDuration = viewModel::scheduleDurationCountdown,
          onCancelTimer = viewModel::cancelScheduledTimer,
          onGuardCheckNow = { viewModel.runGuardCheckNow(isAutomatic = false) },
          onStopGuard = viewModel::stopActiveGuard,
          onSubmitPasswordForSchedule = viewModel::submitPasswordForPendingSchedule,
          onDismissPasswordSchedulePrompt = viewModel::dismissPasswordSchedulePrompt,
          onRequestExactAlarmPermission = {
            runCatching {
              context.startActivity(WifiAlarmScheduler.createExactAlarmSettingsIntent(context))
            }
          },
          onRequestLocalNetworkPermission = {
            if (Build.VERSION.SDK_INT >= 37) {
              runCatching {
                localNetworkPermissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
              }
            }
          },
          onRequestNotificationsPermission = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              runCatching {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
              }
            }
          },
          onSnackbarConsumed = viewModel::consumeSnackbar,
        )
      }
    }
  }
}
