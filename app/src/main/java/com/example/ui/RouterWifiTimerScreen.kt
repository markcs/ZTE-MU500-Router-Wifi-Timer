package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import com.example.ui.theme.AppIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.KeepOffMode
import com.example.scheduler.TimerScheduleCalculator
import com.example.ui.components.ActiveTimerCard
import com.example.ui.components.PermissionReadinessCard
import com.example.ui.components.RouterSettingsCard
import com.example.ui.components.ScheduleControlCard

@Composable
fun RouterWifiTimerScreen(
  uiState: RouterTimerUiState,
  onBaseUrlChanged: (String) -> Unit,
  onPasswordChanged: (String) -> Unit,
  onSaveSettings: () -> Unit,
  onClearPasswordHash: () -> Unit,
  onTestLogin: () -> Unit,
  onRequestTurnOffNow: () -> Unit,
  onDismissTurnOffConfirm: () -> Unit,
  onConfirmTurnOffNow: () -> Unit,
  onSelectTab: (ScheduleTab) -> Unit,
  onDurationHoursChanged: (String) -> Unit,
  onDurationMinutesChanged: (String) -> Unit,
  onQuickMinuteSelected: (Int) -> Unit,
  onKeepOffEnabledChanged: (Boolean) -> Unit,
  onKeepOffModeChanged: (KeepOffMode) -> Unit,
  onKeepOffHoursChanged: (String) -> Unit,
  onKeepOffMinutesChanged: (String) -> Unit,
  onKeepOffQuickDurationSelected: (Int) -> Unit,
  onKeepOffUntilTimeSelected: (Int, Int) -> Unit,
  onScheduleExactTime: (Int, Int) -> Unit,
  onScheduleDuration: () -> Unit,
  onCancelTimer: () -> Unit,
  onGuardCheckNow: () -> Unit,
  onStopGuard: () -> Unit,
  onSubmitPasswordForSchedule: (String) -> Unit,
  onDismissPasswordSchedulePrompt: () -> Unit,
  onRequestExactAlarmPermission: () -> Unit,
  onRequestLocalNetworkPermission: () -> Unit,
  onRequestNotificationsPermission: () -> Unit,
  onSnackbarConsumed: () -> Unit,
) {
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(uiState.snackbarMessage) {
    val msg = uiState.snackbarMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    onSnackbarConsumed()
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.navigationBarsPadding(),
      )
    },
  ) { innerPadding ->
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      val isWideLayout = maxWidth >= 820.dp
      val scrollState = rememberScrollState()

      Column(
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        val contentMaxWidth = if (isWideLayout) 1120.dp else 600.dp

        Column(
          modifier = Modifier.fillMaxWidth().widthIn(max = contentMaxWidth),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          HeaderBar(isWifiConnected = uiState.isWifiConnected)

          PermissionReadinessCard(
            permissions = uiState.permissions,
            onRequestExactAlarm = onRequestExactAlarmPermission,
            onRequestLocalNetwork = onRequestLocalNetworkPermission,
            onRequestNotifications = onRequestNotificationsPermission,
          )

          if (isWideLayout) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(16.dp),
              verticalAlignment = Alignment.Top,
            ) {
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp),
              ) {
                ActiveTimerCard(
                  scheduledTriggerAtMillis = uiState.scheduledTriggerAtMillis,
                  guardUntilMillis = uiState.guardUntilMillis,
                  guardCheckCount = uiState.guardCheckCount,
                  guardEnforcementCount = uiState.guardEnforcementCount,
                  guardLastCheckedMillis = uiState.guardLastCheckedMillis,
                  isRunningGuardCheck = uiState.isRunningGuardCheck,
                  nowMillis = uiState.nowMillis,
                  baseUrl = uiState.baseUrlInput,
                  onCancelTimer = onCancelTimer,
                  onGuardCheckNow = onGuardCheckNow,
                  onStopGuard = onStopGuard,
                )

                ScheduleControlCard(
                  selectedTab = uiState.selectedTab,
                  durationHoursInput = uiState.durationHoursInput,
                  durationMinutesInput = uiState.durationMinutesInput,
                  keepOffEnabled = uiState.keepOffEnabled,
                  keepOffMode = uiState.keepOffMode,
                  keepOffHoursInput = uiState.keepOffHoursInput,
                  keepOffMinutesInput = uiState.keepOffMinutesInput,
                  keepOffUntilHour = uiState.keepOffUntilHour,
                  keepOffUntilMinute = uiState.keepOffUntilMinute,
                  nowMillis = uiState.nowMillis,
                  onSelectTab = onSelectTab,
                  onDurationHoursChanged = onDurationHoursChanged,
                  onDurationMinutesChanged = onDurationMinutesChanged,
                  onQuickMinuteSelected = onQuickMinuteSelected,
                  onKeepOffEnabledChanged = onKeepOffEnabledChanged,
                  onKeepOffModeChanged = onKeepOffModeChanged,
                  onKeepOffHoursChanged = onKeepOffHoursChanged,
                  onKeepOffMinutesChanged = onKeepOffMinutesChanged,
                  onKeepOffQuickDurationSelected = onKeepOffQuickDurationSelected,
                  onKeepOffUntilTimeSelected = onKeepOffUntilTimeSelected,
                  onScheduleExactTime = onScheduleExactTime,
                  onScheduleDuration = onScheduleDuration,
                )
              }

              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp),
              ) {
                RouterSettingsCard(
                  baseUrlInput = uiState.baseUrlInput,
                  passwordInput = uiState.passwordInput,
                  hasSavedPasswordHash = uiState.hasSavedPasswordHash,
                  isTestingLogin = uiState.isTestingLogin,
                  isTurningOffNow = uiState.isTurningOffNow,
                  statusBanner = uiState.loginStatusBanner,
                  onBaseUrlChanged = onBaseUrlChanged,
                  onPasswordChanged = onPasswordChanged,
                  onSaveSettings = onSaveSettings,
                  onClearPasswordHash = onClearPasswordHash,
                  onTestLogin = onTestLogin,
                  onRequestTurnOffNow = onRequestTurnOffNow,
                )

                LastActivityCard(uiState = uiState)
              }
            }
          } else {
            ActiveTimerCard(
              scheduledTriggerAtMillis = uiState.scheduledTriggerAtMillis,
              guardUntilMillis = uiState.guardUntilMillis,
              guardCheckCount = uiState.guardCheckCount,
              guardEnforcementCount = uiState.guardEnforcementCount,
              guardLastCheckedMillis = uiState.guardLastCheckedMillis,
              isRunningGuardCheck = uiState.isRunningGuardCheck,
              nowMillis = uiState.nowMillis,
              baseUrl = uiState.baseUrlInput,
              onCancelTimer = onCancelTimer,
              onGuardCheckNow = onGuardCheckNow,
              onStopGuard = onStopGuard,
            )

            ScheduleControlCard(
              selectedTab = uiState.selectedTab,
              durationHoursInput = uiState.durationHoursInput,
              durationMinutesInput = uiState.durationMinutesInput,
              keepOffEnabled = uiState.keepOffEnabled,
              keepOffMode = uiState.keepOffMode,
              keepOffHoursInput = uiState.keepOffHoursInput,
              keepOffMinutesInput = uiState.keepOffMinutesInput,
              keepOffUntilHour = uiState.keepOffUntilHour,
              keepOffUntilMinute = uiState.keepOffUntilMinute,
              nowMillis = uiState.nowMillis,
              onSelectTab = onSelectTab,
              onDurationHoursChanged = onDurationHoursChanged,
              onDurationMinutesChanged = onDurationMinutesChanged,
              onQuickMinuteSelected = onQuickMinuteSelected,
              onKeepOffEnabledChanged = onKeepOffEnabledChanged,
              onKeepOffModeChanged = onKeepOffModeChanged,
              onKeepOffHoursChanged = onKeepOffHoursChanged,
              onKeepOffMinutesChanged = onKeepOffMinutesChanged,
              onKeepOffQuickDurationSelected = onKeepOffQuickDurationSelected,
              onKeepOffUntilTimeSelected = onKeepOffUntilTimeSelected,
              onScheduleExactTime = onScheduleExactTime,
              onScheduleDuration = onScheduleDuration,
            )

            RouterSettingsCard(
              baseUrlInput = uiState.baseUrlInput,
              passwordInput = uiState.passwordInput,
              hasSavedPasswordHash = uiState.hasSavedPasswordHash,
              isTestingLogin = uiState.isTestingLogin,
              isTurningOffNow = uiState.isTurningOffNow,
              statusBanner = uiState.loginStatusBanner,
              onBaseUrlChanged = onBaseUrlChanged,
              onPasswordChanged = onPasswordChanged,
              onSaveSettings = onSaveSettings,
              onClearPasswordHash = onClearPasswordHash,
              onTestLogin = onTestLogin,
              onRequestTurnOffNow = onRequestTurnOffNow,
            )

            LastActivityCard(uiState = uiState)
          }

          Spacer(modifier = Modifier.height(64.dp))
        }
      }
    }
  }

  if (uiState.showTurnOffConfirmDialog) {
    AlertDialog(
      onDismissRequest = onDismissTurnOffConfirm,
      modifier = Modifier.testTag("confirm_turn_off_dialog"),
      icon = {
        Icon(
          imageVector = AppIcons.PowerSettingsNew,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
        )
      },
      title = {
        Text(
          text = stringResource(R.string.dialog_turn_off_title),
          style = MaterialTheme.typography.titleLarge,
        )
      },
      text = {
        Text(
          text = stringResource(R.string.dialog_turn_off_body, uiState.baseUrlInput),
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      dismissButton = {
        TextButton(
          onClick = onDismissTurnOffConfirm,
          modifier = Modifier.testTag("cancel_turn_off_button"),
        ) {
          Text(stringResource(R.string.dialog_cancel))
        }
      },
      confirmButton = {
        Button(
          onClick = onConfirmTurnOffNow,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.testTag("confirm_turn_off_button"),
        ) {
          Text(stringResource(R.string.dialog_confirm_turn_off))
        }
      },
    )
  }

  uiState.pendingScheduleNeedingPassword?.let { pending ->
    var dialogPassword by remember(pending) { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = onDismissPasswordSchedulePrompt,
      modifier = Modifier.testTag("schedule_password_prompt_dialog"),
      icon = {
        Icon(
          imageVector = Icons.Outlined.Lock,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = {
        Text(
          text = "Router Admin Password",
          style = MaterialTheme.typography.titleLarge,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          val guardNote =
            pending.guardSummary?.let { " with Keep-Off Guard ($it)" }.orEmpty()
          Text(
            text =
              "Enter the admin password to arm ${pending.summary}$guardNote. Only its SHA-256 hash is stored locally inside Android Keystore-encrypted preferences.",
            style = MaterialTheme.typography.bodyMedium,
          )
          OutlinedTextField(
            value = dialogPassword,
            onValueChange = { dialogPassword = it },
            label = { Text(stringResource(R.string.label_admin_password)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth().testTag("prompt_password_input"),
          )
        }
      },
      dismissButton = {
        TextButton(
          onClick = onDismissPasswordSchedulePrompt,
          modifier = Modifier.testTag("cancel_password_prompt_button"),
        ) {
          Text(stringResource(R.string.dialog_cancel))
        }
      },
      confirmButton = {
        Button(
          onClick = { onSubmitPasswordForSchedule(dialogPassword) },
          enabled = dialogPassword.isNotBlank(),
          modifier = Modifier.testTag("confirm_password_prompt_button"),
        ) {
          Text("Save Hash & Schedule")
        }
      },
    )
  }
}

@Composable
private fun HeaderBar(isWifiConnected: Boolean) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = "${stringResource(R.string.app_subtitle)} • v${BuildConfig.VERSION_NAME}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    val badgeContainer =
      if (isWifiConnected) {
        MaterialTheme.colorScheme.tertiaryContainer
      } else {
        MaterialTheme.colorScheme.surfaceVariant
      }
    val badgeContent =
      if (isWifiConnected) {
        MaterialTheme.colorScheme.onTertiaryContainer
      } else {
        MaterialTheme.colorScheme.onSurfaceVariant
      }

    Surface(
      shape = CircleShape,
      color = badgeContainer,
      modifier = Modifier.testTag("wifi_status_badge"),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = if (isWifiConnected) AppIcons.Wifi else AppIcons.WifiOff,
          contentDescription = stringResource(R.string.cd_wifi_status),
          tint = badgeContent,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text =
            if (isWifiConnected) {
              stringResource(R.string.wifi_connected_badge)
            } else {
              stringResource(R.string.wifi_disconnected_badge)
            },
          style = MaterialTheme.typography.labelSmall,
          color = badgeContent,
        )
      }
    }
  }
}

@Composable
private fun LastActivityCard(uiState: RouterTimerUiState) {
  val title = uiState.lastEventTitle ?: return
  val message = uiState.lastEventMessage ?: return
  val success = uiState.lastEventSuccess ?: true
  val timestamp = uiState.lastEventTimestampMillis

  Surface(
    modifier = Modifier.fillMaxWidth().testTag("last_activity_card"),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = AppIcons.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = stringResource(R.string.last_event_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        if (timestamp != null) {
          Text(
            text = TimerScheduleCalculator.formatTimestamp(timestamp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
      ) {
        Icon(
          imageVector = if (success) Icons.Filled.CheckCircle else AppIcons.ErrorOutline,
          contentDescription = null,
          tint =
            if (success) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
          modifier = Modifier.size(20.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}
