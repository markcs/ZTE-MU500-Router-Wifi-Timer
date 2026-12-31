package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Edit
import com.example.ui.theme.AppIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.KeepOffMode
import com.example.scheduler.TimerScheduleCalculator
import com.example.ui.ScheduleTab
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

private val QUICK_MINUTE_PRESETS = listOf(15, 30, 45, 60)
private val KEEP_OFF_DURATION_PRESETS =
  listOf(
    30 to "30m",
    60 to "1h",
    120 to "2h",
    240 to "4h",
    480 to "8h",
  )
private val KEEP_OFF_UNTIL_PRESETS =
  listOf(
    (6 to 0) to "06:00",
    (7 to 0) to "07:00",
    (8 to 0) to "08:00",
  )

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleControlCard(
  selectedTab: ScheduleTab,
  durationHoursInput: String,
  durationMinutesInput: String,
  keepOffEnabled: Boolean,
  keepOffMode: KeepOffMode,
  keepOffHoursInput: String,
  keepOffMinutesInput: String,
  keepOffUntilHour: Int,
  keepOffUntilMinute: Int,
  nowMillis: Long,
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
  onScheduleExactTime: (hour24: Int, minute: Int) -> Unit,
  onScheduleDuration: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val timePickerState = rememberTimePickerState(initialHour = 23, initialMinute = 0, is24Hour = true)
  var useKeyboardTimeInput by remember { mutableStateOf(false) }
  var showGuardTimePickerDialog by remember { mutableStateOf(false) }

  // Determine the candidate expiry trigger time so the Keep-Off preview shows exact end wall-clock.
  val candidateExpiryMillis: Long? =
    when (selectedTab) {
      ScheduleTab.EXACT_TIME ->
        TimerScheduleCalculator.computeNextExactTime(
            hour24 = timePickerState.hour,
            minute = timePickerState.minute,
            nowMillis = nowMillis,
          )
          .triggerAtMillis
      ScheduleTab.IN_MINUTES ->
        TimerScheduleCalculator.computeDurationTriggerMillis(
          hours = durationHoursInput.toIntOrNull() ?: 0,
          minutes = durationMinutesInput.toIntOrNull() ?: 0,
          nowMillis = nowMillis,
        )
    }

  val keepOffHours = keepOffHoursInput.toIntOrNull() ?: 0
  val keepOffMinutes = keepOffMinutesInput.toIntOrNull() ?: 0
  val keepOffValid =
    !keepOffEnabled ||
      keepOffMode == KeepOffMode.UNTIL_TIME ||
      (keepOffHours * 60 + keepOffMinutes) > 0

  val previewGuardEndMillis: Long? =
    if (keepOffEnabled && candidateExpiryMillis != null) {
      when (keepOffMode) {
        KeepOffMode.DURATION ->
          TimerScheduleCalculator.computeGuardUntilDurationMillis(
            expiryMillis = candidateExpiryMillis,
            durationHours = keepOffHours,
            durationMinutes = keepOffMinutes,
          )
        KeepOffMode.UNTIL_TIME ->
          TimerScheduleCalculator.computeGuardUntilTimeMillis(
            expiryMillis = candidateExpiryMillis,
            hour24 = keepOffUntilHour,
            minute = keepOffUntilMinute,
          )
      }
    } else {
      null
    }

  Surface(
    modifier = modifier.fillMaxWidth().testTag("schedule_control_card"),
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    tonalElevation = 2.dp,
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.schedule_section_title),
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )

        if (selectedTab == ScheduleTab.EXACT_TIME) {
          IconButton(
            onClick = { useKeyboardTimeInput = !useKeyboardTimeInput },
            modifier = Modifier.testTag("toggle_time_input_mode_button"),
          ) {
            Icon(
              imageVector =
                if (useKeyboardTimeInput) AppIcons.Schedule else AppIcons.Keyboard,
              contentDescription = "Switch clock or keyboard time input",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
          selected = selectedTab == ScheduleTab.EXACT_TIME,
          onClick = { onSelectTab(ScheduleTab.EXACT_TIME) },
          shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
          icon = {
            Icon(
              imageVector = AppIcons.Schedule,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          },
          modifier = Modifier.testTag("tab_exact_time"),
        ) {
          Text(stringResource(R.string.tab_exact_time))
        }

        SegmentedButton(
          selected = selectedTab == ScheduleTab.IN_MINUTES,
          onClick = { onSelectTab(ScheduleTab.IN_MINUTES) },
          shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
          icon = {
            Icon(
              imageVector = AppIcons.HourglassTop,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          },
          modifier = Modifier.testTag("tab_in_minutes"),
        ) {
          Text(stringResource(R.string.tab_in_minutes))
        }
      }

      AnimatedContent(targetState = selectedTab, label = "scheduleModeContent") { tab ->
        when (tab) {
          ScheduleTab.EXACT_TIME -> {
            val calc =
              TimerScheduleCalculator.computeNextExactTime(
                hour24 = timePickerState.hour,
                minute = timePickerState.minute,
                nowMillis = nowMillis,
              )
            val chosenClock =
              String.format(Locale.US, "%02d:%02d", timePickerState.hour, timePickerState.minute)
            val shortWait = TimerScheduleCalculator.formatShortDuration(calc.remainingMillis)

            Column(
              modifier = Modifier.fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              if (useKeyboardTimeInput) {
                TimeInput(state = timePickerState)
              } else {
                TimePicker(state = timePickerState)
              }

              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color =
                  if (calc.isTomorrow) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                  } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                  },
              ) {
                Text(
                  text =
                    if (calc.isTomorrow) {
                      stringResource(R.string.preview_tomorrow, chosenClock, "in $shortWait")
                    } else {
                      stringResource(R.string.preview_today, chosenClock, "in $shortWait")
                    },
                  style = MaterialTheme.typography.bodyMedium,
                  color =
                    if (calc.isTomorrow) {
                      MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                      MaterialTheme.colorScheme.onPrimaryContainer
                    },
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
              }
            }
          }

          ScheduleTab.IN_MINUTES -> {
            val hours = durationHoursInput.toIntOrNull() ?: 0
            val minutes = durationMinutesInput.toIntOrNull() ?: 0
            val previewTrigger =
              TimerScheduleCalculator.computeDurationTriggerMillis(hours, minutes, nowMillis)

            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                QUICK_MINUTE_PRESETS.forEach { preset ->
                  val selected = hours == 0 && minutes == preset
                  FilterChip(
                    selected = selected,
                    onClick = { onQuickMinuteSelected(preset) },
                    label = {
                      Text(
                        text = "${preset}m",
                        style = MaterialTheme.typography.labelMedium,
                      )
                    },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                      ),
                    modifier = Modifier.testTag("chip_${preset}m"),
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                OutlinedTextField(
                  value = durationHoursInput,
                  onValueChange = onDurationHoursChanged,
                  label = { Text(stringResource(R.string.label_hours_optional)) },
                  placeholder = { Text("0") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  textStyle = MaterialTheme.typography.titleMedium,
                  modifier = Modifier.weight(1f).testTag("hours_input"),
                )

                OutlinedTextField(
                  value = durationMinutesInput,
                  onValueChange = onDurationMinutesChanged,
                  label = { Text(stringResource(R.string.label_minutes)) },
                  placeholder = { Text("19") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  textStyle = MaterialTheme.typography.titleMedium,
                  modifier = Modifier.weight(1f).testTag("minutes_input"),
                )
              }

              if (previewTrigger != null) {
                val targetLabel =
                  TimerScheduleCalculator.formatWallClockWithDay(previewTrigger, nowMillis)
                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = MaterialTheme.shapes.medium,
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                ) {
                  Text(
                    text = stringResource(R.string.preview_countdown_target, targetLabel),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                  )
                }
              } else {
                Text(
                  text = stringResource(R.string.error_invalid_duration),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }
      }

      // Post-expiry Keep Wi-Fi Off Guard configuration section
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Surface(
        modifier = Modifier.fillMaxWidth().testTag("keep_off_section"),
        shape = MaterialTheme.shapes.large,
        color =
          if (keepOffEnabled) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
          } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
          },
        border =
          BorderStroke(
            1.dp,
            if (keepOffEnabled) {
              MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
            } else {
              MaterialTheme.colorScheme.outlineVariant
            },
          ),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = AppIcons.Shield,
              contentDescription = null,
              tint =
                if (keepOffEnabled) {
                  MaterialTheme.colorScheme.tertiary
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
              modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = stringResource(R.string.keep_off_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.keep_off_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = keepOffEnabled,
              onCheckedChange = onKeepOffEnabledChanged,
              modifier = Modifier.testTag("keep_off_toggle_switch"),
            )
          }

          AnimatedVisibility(visible = keepOffEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                  selected = keepOffMode == KeepOffMode.DURATION,
                  onClick = { onKeepOffModeChanged(KeepOffMode.DURATION) },
                  shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                  modifier = Modifier.testTag("keep_off_mode_duration"),
                ) {
                  Text(stringResource(R.string.keep_off_mode_duration))
                }
                SegmentedButton(
                  selected = keepOffMode == KeepOffMode.UNTIL_TIME,
                  onClick = { onKeepOffModeChanged(KeepOffMode.UNTIL_TIME) },
                  shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                  modifier = Modifier.testTag("keep_off_mode_until_time"),
                ) {
                  Text(stringResource(R.string.keep_off_mode_until_time))
                }
              }

              when (keepOffMode) {
                KeepOffMode.DURATION -> {
                  val currentTotalMin = keepOffHours * 60 + keepOffMinutes
                  FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    KEEP_OFF_DURATION_PRESETS.forEach { (presetMin, label) ->
                      FilterChip(
                        selected = currentTotalMin == presetMin,
                        onClick = { onKeepOffQuickDurationSelected(presetMin) },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        colors =
                          FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                          ),
                        modifier = Modifier.testTag("keep_off_chip_$label"),
                      )
                    }
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    OutlinedTextField(
                      value = keepOffHoursInput,
                      onValueChange = onKeepOffHoursChanged,
                      label = { Text(stringResource(R.string.label_hours_optional)) },
                      placeholder = { Text("2") },
                      singleLine = true,
                      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                      textStyle = MaterialTheme.typography.titleSmall,
                      modifier = Modifier.weight(1f).testTag("keep_off_hours_input"),
                    )
                    OutlinedTextField(
                      value = keepOffMinutesInput,
                      onValueChange = onKeepOffMinutesChanged,
                      label = { Text(stringResource(R.string.label_minutes)) },
                      placeholder = { Text("0") },
                      singleLine = true,
                      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                      textStyle = MaterialTheme.typography.titleSmall,
                      modifier = Modifier.weight(1f).testTag("keep_off_minutes_input"),
                    )
                  }
                }

                KeepOffMode.UNTIL_TIME -> {
                  FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    KEEP_OFF_UNTIL_PRESETS.forEach { (hm, label) ->
                      val (h, m) = hm
                      FilterChip(
                        selected = keepOffUntilHour == h && keepOffUntilMinute == m,
                        onClick = { onKeepOffUntilTimeSelected(h, m) },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        colors =
                          FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                          ),
                        modifier = Modifier.testTag("keep_off_until_$label"),
                      )
                    }
                  }

                  val formattedUntil =
                    String.format(Locale.US, "%02d:%02d", keepOffUntilHour, keepOffUntilMinute)
                  Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Column {
                        Text(
                          text = stringResource(R.string.keep_off_until_label),
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                          text = formattedUntil,
                          style =
                            MaterialTheme.typography.headlineSmall.copy(
                              fontFamily = JetBrainsMonoFontFamily
                            ),
                          color = MaterialTheme.colorScheme.tertiary,
                          modifier = Modifier.testTag("keep_off_until_time_value"),
                        )
                      }
                      FilledTonalButton(
                        onClick = { showGuardTimePickerDialog = true },
                        modifier = Modifier.testTag("keep_off_pick_time_button"),
                      ) {
                        Icon(
                          imageVector = Icons.Outlined.Edit,
                          contentDescription = null,
                          modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.keep_off_pick_time))
                      }
                    }
                  }
                }
              }

              if (previewGuardEndMillis != null) {
                val guardEndStr =
                  TimerScheduleCalculator.formatWallClockWithDay(previewGuardEndMillis, nowMillis)
                Text(
                  text = stringResource(R.string.keep_off_preview_plan, guardEndStr),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
              } else if (!keepOffValid) {
                Text(
                  text = stringResource(R.string.error_invalid_duration),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }
      }

      // Primary schedule action button
      when (selectedTab) {
        ScheduleTab.EXACT_TIME -> {
          val chosenClock =
            String.format(Locale.US, "%02d:%02d", timePickerState.hour, timePickerState.minute)
          Button(
            onClick = { onScheduleExactTime(timePickerState.hour, timePickerState.minute) },
            enabled = keepOffValid,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("schedule_exact_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.action_schedule_exact, chosenClock),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }

        ScheduleTab.IN_MINUTES -> {
          val hours = durationHoursInput.toIntOrNull() ?: 0
          val minutes = durationMinutesInput.toIntOrNull() ?: 0
          val totalMinutes = hours * 60 + minutes
          val buttonLabel =
            if (totalMinutes > 0) {
              val shortDur = TimerScheduleCalculator.formatShortDuration(totalMinutes * 60_000L)
              stringResource(R.string.action_schedule_countdown, shortDur)
            } else {
              stringResource(R.string.action_schedule_countdown, "0m")
            }

          Button(
            onClick = onScheduleDuration,
            enabled = totalMinutes > 0 && keepOffValid,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("schedule_countdown_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = buttonLabel, style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }
  }

  if (showGuardTimePickerDialog) {
    val guardPickerState =
      rememberTimePickerState(
        initialHour = keepOffUntilHour,
        initialMinute = keepOffUntilMinute,
        is24Hour = true,
      )
    AlertDialog(
      onDismissRequest = { showGuardTimePickerDialog = false },
      modifier = Modifier.testTag("keep_off_time_picker_dialog"),
      title = {
        Text(
          text = stringResource(R.string.dialog_pick_guard_time_title),
          style = MaterialTheme.typography.titleLarge,
        )
      },
      text = {
        Box(
          modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
          contentAlignment = Alignment.Center,
        ) {
          TimePicker(state = guardPickerState)
        }
      },
      dismissButton = {
        TextButton(onClick = { showGuardTimePickerDialog = false }) {
          Text(stringResource(R.string.dialog_cancel))
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onKeepOffUntilTimeSelected(guardPickerState.hour, guardPickerState.minute)
            showGuardTimePickerDialog = false
          },
          modifier = Modifier.testTag("confirm_keep_off_time_button"),
        ) {
          Text(stringResource(R.string.dialog_confirm))
        }
      },
    )
  }
}
