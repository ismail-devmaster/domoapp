package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.LockPerson
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ActiveEndpoint
import com.example.ui.components.DomoluxAtmosphericBackground
import com.example.ui.components.DomoluxBrandMark
import com.example.ui.components.StatusPill
import com.example.ui.theme.DomoluxError
import com.example.ui.theme.DomoluxGold
import com.example.ui.theme.DomoluxWarning

@Composable
fun LoadingFallbackScreen(
  endpoint: ActiveEndpoint,
  statusMessage: String,
  progressPercent: Int,
) {
  DomoluxAtmosphericBackground {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(32.dp),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
      ) {
        DomoluxBrandMark(size = 88.dp, showTagline = true)
        Spacer(modifier = Modifier.height(28.dp))
        LinearProgressIndicator(
          progress = { (progressPercent.coerceIn(5, 100)) / 100f },
          color = DomoluxGold,
          trackColor = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth().height(4.dp).clip(MaterialTheme.shapes.small),
        )
        Spacer(modifier = Modifier.height(14.dp))
        StatusPill(
          label =
            if (endpoint == ActiveEndpoint.NONE) statusMessage
            else "${endpoint.name} · $statusMessage",
          dotColor = DomoluxGold,
        )
      }
    }
  }
}

@Composable
fun OfflineFallbackScreen(
  endpoint: ActiveEndpoint,
  reason: String,
  canSwitchEndpoint: Boolean,
  retryInSeconds: Int?,
  onRetry: () -> Unit,
  onSwitchEndpoint: () -> Unit,
  onOpenAdminSettings: () -> Unit,
) {
  DomoluxAtmosphericBackground {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
    ) {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.padding(28.dp),
        ) {
          DomoluxBrandMark(size = 64.dp, showTagline = false)
          Spacer(modifier = Modifier.height(16.dp))
          StatusPill(
            label =
              if (retryInSeconds != null) "${endpoint.name} OFFLINE · RETRY IN ${retryInSeconds}s"
              else "${endpoint.name} OFFLINE",
            dotColor = DomoluxError,
          )
          Spacer(modifier = Modifier.height(14.dp))
          Icon(
            imageVector = Icons.Default.CloudOff,
            contentDescription = null,
            tint = DomoluxError,
            modifier = Modifier.size(34.dp),
          )
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = stringResource(R.string.offline_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.offline_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = reason,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(22.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Button(
              onClick = onRetry,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
              shape = MaterialTheme.shapes.small,
              modifier = Modifier.weight(1f).height(48.dp).testTag("offline_retry_button"),
            ) {
              Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.action_retry))
            }
            if (canSwitchEndpoint) {
              OutlinedButton(
                onClick = onSwitchEndpoint,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f).height(48.dp).testTag("offline_switch_button"),
              ) {
                Icon(
                  Icons.Default.SwapHoriz,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_switch_endpoint))
              }
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
          TextButton(
            onClick = onOpenAdminSettings,
            modifier = Modifier.height(48.dp).testTag("offline_admin_button"),
          ) {
            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_admin_settings))
          }
        }
      }
    }
  }
}

@Composable
fun AuthErrorFallbackScreen(
  endpoint: ActiveEndpoint,
  detail: String,
  onRetry: () -> Unit,
  onOpenAdminSettings: () -> Unit,
) {
  DomoluxAtmosphericBackground {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
    ) {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, DomoluxWarning.copy(alpha = 0.5f)),
        modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.padding(28.dp),
        ) {
          DomoluxBrandMark(size = 64.dp, showTagline = false)
          Spacer(modifier = Modifier.height(16.dp))
          Icon(
            imageVector = Icons.Default.LockPerson,
            contentDescription = null,
            tint = DomoluxWarning,
            modifier = Modifier.size(36.dp),
          )
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = stringResource(R.string.auth_error_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.auth_error_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "${endpoint.name} · $detail",
            style = MaterialTheme.typography.labelSmall,
            color = DomoluxWarning,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(22.dp))
          Button(
            onClick = onOpenAdminSettings,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("auth_admin_button"),
          ) {
            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.action_admin_settings))
          }
          Spacer(modifier = Modifier.height(8.dp))
          TextButton(
            onClick = onRetry,
            modifier = Modifier.height(48.dp).testTag("auth_retry_button"),
          ) {
            Text(stringResource(R.string.action_retry))
          }
        }
      }
    }
  }
}

@Composable
fun RendererErrorFallbackScreen(
  didCrash: Boolean,
  recoveryCount: Int,
  onRestore: () -> Unit,
  onOpenAdminSettings: () -> Unit,
) {
  DomoluxAtmosphericBackground {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
    ) {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.padding(28.dp),
        ) {
          DomoluxBrandMark(size = 64.dp, showTagline = false)
          Spacer(modifier = Modifier.height(16.dp))
          Icon(
            imageVector = Icons.Default.RestartAlt,
            contentDescription = null,
            tint = DomoluxGold,
            modifier = Modifier.size(36.dp),
          )
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = stringResource(R.string.renderer_error_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.renderer_error_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "Reason: ${if (didCrash) "crash" else "killed"} · Attempts: $recoveryCount",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(22.dp))
          Button(
            onClick = onRestore,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("renderer_restore_button"),
          ) {
            Text(stringResource(R.string.action_restore_panel))
          }
          Spacer(modifier = Modifier.height(8.dp))
          TextButton(
            onClick = onOpenAdminSettings,
            modifier = Modifier.height(48.dp),
          ) {
            Text(stringResource(R.string.action_admin_settings))
          }
        }
      }
    }
  }
}
