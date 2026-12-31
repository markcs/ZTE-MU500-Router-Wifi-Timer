package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import com.example.ui.theme.AppIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.InlineStatusBanner
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun RouterSettingsCard(
  baseUrlInput: String,
  passwordInput: String,
  hasSavedPasswordHash: Boolean,
  isTestingLogin: Boolean,
  isTurningOffNow: Boolean,
  statusBanner: InlineStatusBanner?,
  onBaseUrlChanged: (String) -> Unit,
  onPasswordChanged: (String) -> Unit,
  onSaveSettings: () -> Unit,
  onClearPasswordHash: () -> Unit,
  onTestLogin: () -> Unit,
  onRequestTurnOffNow: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var passwordVisible by remember { mutableStateOf(false) }

  Surface(
    modifier = modifier.fillMaxWidth().testTag("router_settings_card"),
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    tonalElevation = 2.dp,
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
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
            imageVector = AppIcons.Router,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
          Text(
            text = stringResource(R.string.router_settings_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        FilledTonalButton(
          onClick = onSaveSettings,
          modifier = Modifier.testTag("save_settings_button"),
        ) {
          Text(stringResource(R.string.action_save_settings))
        }
      }

      OutlinedTextField(
        value = baseUrlInput,
        onValueChange = onBaseUrlChanged,
        label = { Text(stringResource(R.string.label_router_url)) },
        placeholder = { Text(stringResource(R.string.placeholder_router_url)) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFontFamily),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth().testTag("router_url_input"),
      )

      OutlinedTextField(
        value = passwordInput,
        onValueChange = onPasswordChanged,
        label = { Text(stringResource(R.string.label_admin_password)) },
        placeholder = {
          Text(
            text =
              if (hasSavedPasswordHash) {
                stringResource(R.string.placeholder_admin_password_saved)
              } else {
                stringResource(R.string.placeholder_admin_password)
              }
          )
        },
        singleLine = true,
        visualTransformation =
          if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        leadingIcon = {
          Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        },
        trailingIcon = {
          IconButton(
            onClick = { passwordVisible = !passwordVisible },
            modifier = Modifier.testTag("toggle_password_visibility_button"),
          ) {
            Icon(
              imageVector =
                if (passwordVisible) AppIcons.VisibilityOff else AppIcons.Visibility,
              contentDescription = stringResource(R.string.cd_toggle_password_visibility),
            )
          }
        },
        modifier = Modifier.fillMaxWidth().testTag("admin_password_input"),
      )

      // Android Keystore SHA-256 hash indicator
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color =
          if (hasSavedPasswordHash) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
          } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
          },
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector =
                if (hasSavedPasswordHash) AppIcons.VerifiedUser else AppIcons.Key,
              contentDescription = null,
              tint =
                if (hasSavedPasswordHash) {
                  MaterialTheme.colorScheme.tertiary
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
              modifier = Modifier.size(16.dp),
            )
            Text(
              text =
                if (hasSavedPasswordHash) {
                  stringResource(R.string.password_hash_saved_badge)
                } else {
                  stringResource(R.string.password_hash_missing_badge)
                },
              style = MaterialTheme.typography.bodySmall,
              color =
                if (hasSavedPasswordHash) {
                  MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
          }

          if (hasSavedPasswordHash) {
            TextButton(
              onClick = onClearPasswordHash,
              modifier = Modifier.testTag("clear_password_button"),
            ) {
              Text(
                text = stringResource(R.string.action_clear_password),
                color = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      }

      AnimatedVisibility(visible = statusBanner != null) {
        statusBanner?.let { banner ->
          val containerColor =
            if (banner.isSuccess) {
              MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)
            } else {
              MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
            }
          val contentColor =
            if (banner.isSuccess) {
              MaterialTheme.colorScheme.onTertiaryContainer
            } else {
              MaterialTheme.colorScheme.onErrorContainer
            }
          val iconTint =
            if (banner.isSuccess) {
              MaterialTheme.colorScheme.tertiary
            } else {
              MaterialTheme.colorScheme.error
            }

          Surface(
            modifier = Modifier.fillMaxWidth().testTag("router_status_banner"),
            shape = MaterialTheme.shapes.medium,
            color = containerColor,
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.Top,
            ) {
              Icon(
                imageVector =
                  if (banner.isSuccess) Icons.Filled.CheckCircle else AppIcons.ErrorOutline,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
              )
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = banner.title,
                  style = MaterialTheme.typography.titleSmall,
                  color = contentColor,
                )
                if (!banner.detail.isNullOrBlank()) {
                  Text(
                    text = banner.detail,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor.copy(alpha = 0.85f),
                  )
                }
              }
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedButton(
          onClick = onTestLogin,
          enabled = !isTestingLogin && !isTurningOffNow,
          modifier = Modifier.weight(1f).height(50.dp).testTag("test_login_button"),
        ) {
          if (isTestingLogin) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.action_testing_login))
          } else {
            Text(stringResource(R.string.action_test_login))
          }
        }

        Button(
          onClick = onRequestTurnOffNow,
          enabled = !isTestingLogin && !isTurningOffNow,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.weight(1f).height(50.dp).testTag("turn_off_now_button"),
        ) {
          if (isTurningOffNow) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onError,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.action_turning_off))
          } else {
            Icon(
              imageVector = AppIcons.PowerSettingsNew,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_turn_off_now))
          }
        }
      }
    }
  }
}
