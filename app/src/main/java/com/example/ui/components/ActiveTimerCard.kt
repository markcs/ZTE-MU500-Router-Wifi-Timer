package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.theme.AppIcons
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.scheduler.TimerScheduleCalculator

@Composable
fun ActiveTimerCard(
  scheduledTriggerAtMillis: Long?,
  guardUntilMillis: Long?,
  guardCheckCount: Int,
  guardEnforcementCount: Int,
  guardLastCheckedMillis: Long?,
  isRunningGuardCheck: Boolean,
  nowMillis: Long,
  baseUrl: String,
  onCancelTimer: () -> Unit,
  onGuardCheckNow: () -> Unit,
  onStopGuard: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isTimerArmed = scheduledTriggerAtMillis != null && scheduledTriggerAtMillis > nowMillis
  val isGuardActive = !isTimerArmed && guardUntilMillis != null && guardUntilMillis > nowMillis
  val amber = MaterialTheme.colorScheme.secondary
  val cyan = MaterialTheme.colorScheme.primary
  val emerald = MaterialTheme.colorScheme.tertiary
  val surfaceColor = MaterialTheme.colorScheme.surface

  when {
    isTimerArmed && scheduledTriggerAtMillis != null -> {
      val remaining = (scheduledTriggerAtMillis - nowMillis).coerceAtLeast(0L)
      val countdownText = TimerScheduleCalculator.formatCountdown(remaining)
      val wallClockText =
        TimerScheduleCalculator.formatWallClockWithDay(scheduledTriggerAtMillis, nowMillis)

      val pulseTransition = rememberInfiniteTransition(label = "armedPulse")
      val pulseAlpha by
        pulseTransition.animateFloat(
          initialValue = 0.35f,
          targetValue = 1.0f,
          animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
          label = "pulseAlpha",
        )

      Surface(
        modifier = modifier.fillMaxWidth().testTag("active_timer_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = surfaceColor,
        border = BorderStroke(1.25.dp, amber.copy(alpha = 0.65f)),
        tonalElevation = 4.dp,
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .drawBehind {
                drawRect(
                  brush =
                    Brush.radialGradient(
                      colors = listOf(amber.copy(alpha = 0.16f), surfaceColor.copy(alpha = 0f)),
                      center = Offset(size.width * 0.85f, size.height * 0.15f),
                      radius = size.width * 0.9f,
                    )
                )
              }
              .padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = AppIcons.AlarmOn,
                contentDescription = null,
                tint = amber,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = stringResource(R.string.active_timer_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }

            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(8.dp)
                      .clip(CircleShape)
                      .background(amber.copy(alpha = pulseAlpha))
                )
                Text(
                  text = stringResource(R.string.active_timer_armed),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
            }
          }

          Text(
            text = countdownText,
            style = MaterialTheme.typography.displayMedium,
            color = amber,
            modifier = Modifier.testTag("active_timer_countdown"),
          )

          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = stringResource(R.string.active_timer_trigger_at, wallClockText),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.testTag("active_timer_wall_clock"),
            )
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = AppIcons.Bedtime,
                contentDescription = null,
                tint = cyan,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = "${stringResource(R.string.active_timer_doze_badge)} • $baseUrl",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          if (guardUntilMillis != null && guardUntilMillis > scheduledTriggerAtMillis) {
            val guardEndText =
              TimerScheduleCalculator.formatWallClockWithDay(guardUntilMillis, nowMillis)
            Surface(
              modifier = Modifier.fillMaxWidth().testTag("queued_guard_badge"),
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = AppIcons.VerifiedUser,
                  contentDescription = null,
                  tint = emerald,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = stringResource(R.string.keep_off_armed_badge, guardEndText),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(2.dp))

          OutlinedButton(
            onClick = onCancelTimer,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cancel_timer_button"),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
            colors =
              ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error,
              ),
          ) {
            Icon(
              imageVector = AppIcons.Cancel,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.active_timer_cancel))
          }
        }
      }
    }

    isGuardActive && guardUntilMillis != null -> {
      val guardRemaining = (guardUntilMillis - nowMillis).coerceAtLeast(0L)
      val countdownText = TimerScheduleCalculator.formatCountdown(guardRemaining)
      val guardEndText = TimerScheduleCalculator.formatWallClockWithDay(guardUntilMillis, nowMillis)

      val pulseTransition = rememberInfiniteTransition(label = "guardPulse")
      val pulseAlpha by
        pulseTransition.animateFloat(
          initialValue = 0.35f,
          targetValue = 1.0f,
          animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
          label = "guardPulseAlpha",
        )

      Surface(
        modifier = modifier.fillMaxWidth().testTag("active_guard_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = surfaceColor,
        border = BorderStroke(1.25.dp, emerald.copy(alpha = 0.7f)),
        tonalElevation = 4.dp,
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .drawBehind {
                drawRect(
                  brush =
                    Brush.radialGradient(
                      colors = listOf(emerald.copy(alpha = 0.16f), surfaceColor.copy(alpha = 0f)),
                      center = Offset(size.width * 0.85f, size.height * 0.15f),
                      radius = size.width * 0.9f,
                    )
                )
              }
              .padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = AppIcons.Shield,
                contentDescription = null,
                tint = emerald,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = stringResource(R.string.active_guard_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }

            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.tertiaryContainer,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(8.dp)
                      .clip(CircleShape)
                      .background(emerald.copy(alpha = pulseAlpha))
                )
                Text(
                  text = stringResource(R.string.active_guard_badge),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
              }
            }
          }

          Text(
            text = countdownText,
            style = MaterialTheme.typography.displayMedium,
            color = emerald,
            modifier = Modifier.testTag("active_guard_countdown"),
          )

          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = stringResource(R.string.active_guard_monitoring_until, guardEndText),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.testTag("active_guard_end_time"),
            )
            val lastCheckedLabel =
              guardLastCheckedMillis?.let {
                "Last check ${TimerScheduleCalculator.formatTimestamp(it)}"
              } ?: "Checks every 2 min"
            Text(
              text = "Checks: $guardCheckCount • Re-disabled: $guardEnforcementCount • $lastCheckedLabel",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            OutlinedButton(
              onClick = onGuardCheckNow,
              enabled = !isRunningGuardCheck,
              modifier = Modifier.weight(1f).height(48.dp).testTag("guard_check_now_button"),
            ) {
              if (isRunningGuardCheck) {
                CircularProgressIndicator(
                  modifier = Modifier.size(16.dp),
                  strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.active_guard_checking))
              } else {
                Icon(
                  imageVector = Icons.Filled.Refresh,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.active_guard_check_now))
              }
            }

            OutlinedButton(
              onClick = onStopGuard,
              modifier = Modifier.weight(1f).height(48.dp).testTag("stop_guard_button"),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
              colors =
                ButtonDefaults.outlinedButtonColors(
                  contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
              Icon(
                imageVector = AppIcons.Cancel,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.active_guard_stop))
            }
          }
        }
      }
    }

    else -> {
      Surface(
        modifier = modifier.fillMaxWidth().testTag("standby_timer_card"),
        shape = MaterialTheme.shapes.large,
        color = surfaceColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .drawBehind {
                drawRect(
                  brush =
                    Brush.linearGradient(
                      colors = listOf(cyan.copy(alpha = 0.08f), surfaceColor.copy(alpha = 0f)),
                      start = Offset.Zero,
                      end = Offset(size.width, size.height),
                    )
                )
              }
              .padding(horizontal = 18.dp, vertical = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
            modifier = Modifier.size(44.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = AppIcons.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp),
              )
            }
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.active_timer_no_schedule),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = baseUrl,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
          ) {
            Text(
              text = stringResource(R.string.active_timer_standby),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }
      }
    }
  }
}
