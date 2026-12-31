package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.example.ui.theme.AppIcons
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.AppPermissionState

@Composable
fun PermissionReadinessCard(
  permissions: AppPermissionState,
  onRequestExactAlarm: () -> Unit,
  onRequestLocalNetwork: () -> Unit,
  onRequestNotifications: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!permissions.hasAnyMissing) return

  Surface(
    modifier = modifier.fillMaxWidth().testTag("permission_readiness_card"),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = AppIcons.Shield,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = stringResource(R.string.perm_section_title),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }

      val items = buildList {
        if (!permissions.canScheduleExactAlarms) {
          add(
            PermissionActionItem(
              icon = AppIcons.Alarm,
              title = stringResource(R.string.perm_exact_alarm_title),
              description = stringResource(R.string.perm_exact_alarm_desc),
              actionLabel = stringResource(R.string.perm_exact_alarm_action),
              testTag = "grant_exact_alarm_button",
              onClick = onRequestExactAlarm,
            )
          )
        }
        if (permissions.needsLocalNetworkPermission && !permissions.hasLocalNetworkPermission) {
          add(
            PermissionActionItem(
              icon = AppIcons.Router,
              title = stringResource(R.string.perm_local_network_title),
              description = stringResource(R.string.perm_local_network_desc),
              actionLabel = stringResource(R.string.perm_local_network_action),
              testTag = "grant_local_network_button",
              onClick = onRequestLocalNetwork,
            )
          )
        }
        if (permissions.needsNotificationPermission && !permissions.hasNotificationPermission) {
          add(
            PermissionActionItem(
              icon = AppIcons.NotificationsActive,
              title = stringResource(R.string.perm_notifications_title),
              description = stringResource(R.string.perm_notifications_desc),
              actionLabel = stringResource(R.string.perm_notifications_action),
              testTag = "grant_notifications_button",
              onClick = onRequestNotifications,
            )
          )
        }
      }

      items.forEachIndexed { index, item ->
        if (index > 0) {
          HorizontalDivider(color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f))
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(22.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = item.title,
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = item.description,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          FilledTonalButton(
            onClick = item.onClick,
            modifier = Modifier.testTag(item.testTag),
          ) {
            Text(item.actionLabel)
          }
        }
      }
    }
  }
}

private data class PermissionActionItem(
  val icon: ImageVector,
  val title: String,
  val description: String,
  val actionLabel: String,
  val testTag: String,
  val onClick: () -> Unit,
)
