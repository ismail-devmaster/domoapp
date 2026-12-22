package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.KeyOff
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.example.model.ConnectionPreference
import com.example.model.ConnectionTestResult
import com.example.model.DiagnosticSnapshot
import com.example.model.OrientationMode
import com.example.model.PanelConfig
import com.example.ui.components.DomoluxAtmosphericBackground
import com.example.ui.theme.DomoluxError
import com.example.ui.theme.DomoluxSuccess
import com.example.ui.theme.DomoluxWarning

@Composable
fun AdminSettingsScreen(
  config: PanelConfig,
  diagnostics: DiagnosticSnapshot,
  isTesting: Boolean,
  testResult: ConnectionTestResult?,
  onClose: () -> Unit,
  onTestConnection: (String, String, String, String, ConnectionPreference) -> Unit,
  onSaveSettings: (
    localUrl: String,
    externalUrl: String,
    frontendPath: String,
    accessToken: String,
    preference: ConnectionPreference,
    keepAwake: Boolean,
    brightnessPercent: Int,
    autoDimMinutes: Int,
    orientationMode: OrientationMode,
    launchOnBoot: Boolean,
    lockTaskEnabled: Boolean,
    reconnectAfterSave: Boolean,
  ) -> String?,
  onChangePin: (String, String) -> String?,
  onReconnectNow: () -> Unit,
  onClearAuth: () -> Unit,
  onClearCache: () -> Unit,
  onExitKiosk: () -> Unit,
  onResetSetup: () -> Unit,
) {
  BackHandler(onBack = onClose)

  var localUrl by remember(config.localUrl) { mutableStateOf(config.localUrl) }
  var externalUrl by remember(config.externalUrl) { mutableStateOf(config.externalUrl) }
  var frontendPath by remember(config.frontendPath) { mutableStateOf(config.frontendPath) }
  var accessToken by remember(config.accessToken) { mutableStateOf(config.accessToken) }
  var showToken by remember { mutableStateOf(false) }
  var preference by remember(config.connectionPreference) { mutableStateOf(config.connectionPreference) }
  var keepAwake by remember(config.keepScreenAwake) { mutableStateOf(config.keepScreenAwake) }
  var brightness by remember(config.brightnessPercent) { mutableFloatStateOf(config.brightnessPercent.toFloat()) }
  var autoDimMinutes by remember(config.autoDimMinutes) { mutableStateOf(config.autoDimMinutes) }
  var orientationMode by remember(config.orientationMode) { mutableStateOf(config.orientationMode) }
  var launchOnBoot by remember(config.launchOnBoot) { mutableStateOf(config.launchOnBoot) }
  var lockTaskEnabled by remember(config.lockTaskEnabled) { mutableStateOf(config.lockTaskEnabled) }

  var newPin by remember { mutableStateOf("") }
  var confirmPin by remember { mutableStateOf("") }
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var isError by remember { mutableStateOf(false) }

  DomoluxAtmosphericBackground {
    Column(
      modifier =
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
      // Top header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
      ) {
        IconButton(onClick = onClose, modifier = Modifier.testTag("admin_back_button")) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.cd_back),
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = stringResource(R.string.admin_title),
          style = MaterialTheme.typography.headlineSmall,
          modifier = Modifier.weight(1f),
        )
        OutlinedButton(
          onClick = {
            onReconnectNow()
            onClose()
          },
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.height(48.dp).testTag("admin_reconnect_button"),
        ) {
          Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.action_reconnect))
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(16.dp),
          modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
        ) {
          // Connection Section
          SettingsSectionCard(title = stringResource(R.string.section_connection)) {
            OutlinedTextField(
              value = localUrl,
              onValueChange = { localUrl = it },
              label = { Text(stringResource(R.string.field_local_url)) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
              modifier = Modifier.fillMaxWidth().testTag("admin_local_url"),
            )
            OutlinedTextField(
              value = externalUrl,
              onValueChange = { externalUrl = it },
              label = { Text(stringResource(R.string.field_external_url)) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
              modifier = Modifier.fillMaxWidth().testTag("admin_external_url"),
            )
            OutlinedTextField(
              value = frontendPath,
              onValueChange = { frontendPath = it },
              label = { Text(stringResource(R.string.field_frontend_path)) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("admin_frontend_path"),
            )
            OutlinedTextField(
              value = accessToken,
              onValueChange = { accessToken = it },
              label = { Text(stringResource(R.string.field_access_token)) },
              trailingIcon = {
                IconButton(onClick = { showToken = !showToken }) {
                  Icon(
                    if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = stringResource(R.string.cd_visibility_toggle),
                  )
                }
              },
              visualTransformation =
                if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("admin_access_token"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(
                  ConnectionPreference.LOCAL_FIRST to R.string.pref_local_first,
                  ConnectionPreference.LOCAL_ONLY to R.string.pref_local_only,
                  ConnectionPreference.EXTERNAL_ONLY to R.string.pref_external_only,
                )
                .forEach { (value, labelRes) ->
                  FilterChip(
                    selected = preference == value,
                    onClick = { preference = value },
                    label = { Text(stringResource(labelRes)) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                      ),
                  )
                }
            }
            if (testResult != null) {
              val color =
                when (testResult) {
                  is ConnectionTestResult.Success ->
                    if (testResult.frontendFound) DomoluxSuccess else DomoluxWarning
                  is ConnectionTestResult.Failure -> DomoluxError
                }
              val text =
                when (testResult) {
                  is ConnectionTestResult.Success -> testResult.detail
                  is ConnectionTestResult.Failure -> testResult.detail
                }
              Text(text = text, style = MaterialTheme.typography.bodySmall, color = color)
            }
            Row(
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              OutlinedButton(
                onClick = {
                  onTestConnection(localUrl, externalUrl, frontendPath, accessToken, preference)
                },
                enabled = !isTesting,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_test_button"),
              ) {
                if (isTesting) {
                  CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                } else {
                  Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_test_connection))
              }
              Button(
                onClick = {
                  val err =
                    onSaveSettings(
                      localUrl,
                      externalUrl,
                      frontendPath,
                      accessToken,
                      preference,
                      keepAwake,
                      brightness.toInt(),
                      autoDimMinutes,
                      orientationMode,
                      launchOnBoot,
                      lockTaskEnabled,
                      true,
                    )
                  statusMessage = err
                  isError = err != null
                },
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                  ),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_save_button"),
              ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_save_settings))
              }
            }
          }

          // Display & Kiosk Section
          SettingsSectionCard(title = stringResource(R.string.section_display)) {
            ToggleRow(
              label = stringResource(R.string.label_keep_awake),
              checked = keepAwake,
              onCheckedChange = { keepAwake = it },
              testTag = "admin_keep_awake_switch",
            )
            ToggleRow(
              label = stringResource(R.string.label_launch_boot),
              checked = launchOnBoot,
              onCheckedChange = { launchOnBoot = it },
              testTag = "admin_boot_switch",
            )
            ToggleRow(
              label = stringResource(R.string.label_lock_task),
              checked = lockTaskEnabled,
              onCheckedChange = { lockTaskEnabled = it },
              testTag = "admin_lock_task_switch",
            )
            Column {
              Text(
                text = "${stringResource(R.string.label_brightness)}: ${brightness.toInt()}%",
                style = MaterialTheme.typography.bodyMedium,
              )
              Slider(
                value = brightness,
                onValueChange = { brightness = it },
                valueRange = 10f..100f,
                modifier = Modifier.fillMaxWidth(),
              )
            }
            Text(
              text = stringResource(R.string.label_auto_dim),
              style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(0 to "Off", 2 to "2m", 5 to "5m", 15 to "15m").forEach { (mins, label) ->
                FilterChip(
                  selected = autoDimMinutes == mins,
                  onClick = { autoDimMinutes = mins },
                  label = { Text(label) },
                )
              }
            }
            Text(
              text = stringResource(R.string.label_orientation),
              style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(
                  OrientationMode.LANDSCAPE to R.string.orientation_landscape,
                  OrientationMode.PORTRAIT to R.string.orientation_portrait,
                  OrientationMode.AUTO to R.string.orientation_auto,
                )
                .forEach { (mode, labelRes) ->
                  FilterChip(
                    selected = orientationMode == mode,
                    onClick = { orientationMode = mode },
                    label = { Text(stringResource(labelRes)) },
                  )
                }
            }
          }

          // Security & Maintenance
          SettingsSectionCard(title = stringResource(R.string.section_security)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              OutlinedTextField(
                value = newPin,
                onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) newPin = it },
                label = { Text("New PIN") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = confirmPin,
                onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) confirmPin = it },
                label = { Text("Confirm PIN") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
            }
            OutlinedButton(
              onClick = {
                val err = onChangePin(newPin, confirmPin)
                statusMessage = err ?: "Administrator PIN updated."
                isError = err != null
                if (err == null) {
                  newPin = ""
                  confirmPin = ""
                }
              },
              enabled = newPin.length >= 4 && confirmPin.length >= 4,
              shape = MaterialTheme.shapes.small,
              modifier = Modifier.height(48.dp),
            ) {
              Text(stringResource(R.string.action_change_pin))
            }

            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              OutlinedButton(
                onClick = {
                  accessToken = ""
                  onClearAuth()
                },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f).height(48.dp),
              ) {
                Icon(Icons.Default.KeyOff, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_clear_auth), maxLines = 1)
              }
              OutlinedButton(
                onClick = onClearCache,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f).height(48.dp),
              ) {
                Icon(
                  Icons.Default.CleaningServices,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_clear_cache), maxLines = 1)
              }
            }
            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              OutlinedButton(
                onClick = onExitKiosk,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_exit_button"),
              ) {
                Icon(
                  Icons.AutoMirrored.Filled.ExitToApp,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_exit_kiosk), maxLines = 1)
              }
              OutlinedButton(
                onClick = onResetSetup,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DomoluxError),
                border = BorderStroke(1.dp, DomoluxError.copy(alpha = 0.5f)),
                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_reset_button"),
              ) {
                Icon(
                  Icons.Default.DeleteForever,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_reset_setup), maxLines = 1)
              }
            }
            if (!statusMessage.isNullOrEmpty()) {
              Text(
                text = statusMessage!!,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) DomoluxError else DomoluxSuccess,
              )
            }
          }

          // Diagnostics Section
          SettingsSectionCard(title = stringResource(R.string.section_diagnostics)) {
            DiagnosticRow("App Version", diagnostics.appVersion)
            DiagnosticRow("WebView Engine", diagnostics.webViewVersion)
            DiagnosticRow("Active Endpoint", diagnostics.activeEndpoint.name)
            DiagnosticRow(
              "Active Host",
              diagnostics.activeUrl.ifBlank { "None" },
            )
            DiagnosticRow(
              "Network",
              if (!diagnostics.networkSnapshot.hasNetwork) "Disconnected"
              else if (diagnostics.networkSnapshot.isWifiOrEthernet) "Wi-Fi / Ethernet"
              else "Cellular / Other",
            )
            DiagnosticRow(
              "Internet Validated",
              if (diagnostics.networkSnapshot.hasInternetCapability) "Yes" else "LAN Only / No",
            )
            DiagnosticRow("Device Owner", if (diagnostics.isDeviceOwner) "Provisioned" else "No")
            DiagnosticRow("Lock Task Mode", if (diagnostics.isLockTaskActive) "Active" else "Off")
            DiagnosticRow("JVM Memory Used", "${diagnostics.memoryUsedMb} MB")
            DiagnosticRow("Reconnect Attempts", diagnostics.reconnectAttempts.toString())
            DiagnosticRow("Renderer Recoveries", diagnostics.rendererRecoveries.toString())
            if (diagnostics.lastSwitchReason.isNotBlank()) {
              DiagnosticRow("Last Failover Event", diagnostics.lastSwitchReason)
            }
            if (!diagnostics.health.lastError.isNullOrBlank()) {
              DiagnosticRow("Last Error", diagnostics.health.lastError)
            }
          }

          Spacer(modifier = Modifier.height(16.dp))
        }
      }
    }
  }
}

@Composable
private fun SettingsSectionCard(
  title: String,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.padding(18.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
      )
      content()
    }
  }
}

@Composable
private fun ToggleRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium)
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
  Row(
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
