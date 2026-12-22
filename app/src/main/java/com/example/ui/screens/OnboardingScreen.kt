package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.model.ConnectionPreference
import com.example.model.ConnectionTestResult
import com.example.model.PanelConfig
import com.example.ui.components.DomoluxAtmosphericBackground
import com.example.ui.components.DomoluxBrandMark
import com.example.ui.theme.DomoluxError
import com.example.ui.theme.DomoluxSuccess
import com.example.ui.theme.DomoluxWarning

@Composable
fun OnboardingScreen(
  isTesting: Boolean,
  testResult: ConnectionTestResult?,
  onTestConnection: (
    localUrl: String,
    externalUrl: String,
    frontendPath: String,
    accessToken: String,
    preference: ConnectionPreference,
  ) -> Unit,
  onSaveAndLaunch: (
    localUrl: String,
    externalUrl: String,
    frontendPath: String,
    accessToken: String,
    preference: ConnectionPreference,
    pin: String,
    confirmPin: String,
  ) -> String?,
) {
  var localUrl by remember { mutableStateOf("") }
  var externalUrl by remember { mutableStateOf("") }
  var frontendPath by remember { mutableStateOf(PanelConfig.DEFAULT_FRONTEND_PATH) }
  var accessToken by remember { mutableStateOf("") }
  var showToken by remember { mutableStateOf(false) }
  var preference by remember { mutableStateOf(ConnectionPreference.LOCAL_FIRST) }
  var pin by remember { mutableStateOf("") }
  var confirmPin by remember { mutableStateOf("") }
  var formError by remember { mutableStateOf<String?>(null) }

  DomoluxAtmosphericBackground {
    BoxWithConstraints(
      modifier =
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(20.dp)
    ) {
      val isWideTablet = maxWidth >= 840.dp
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        if (isWideTablet) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.widthIn(max = 1040.dp).fillMaxWidth(),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.weight(0.38f).padding(16.dp),
            ) {
              DomoluxBrandMark(size = 96.dp, showTagline = true)
              Spacer(modifier = Modifier.height(24.dp))
              Text(
                text = stringResource(R.string.onboarding_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = stringResource(R.string.onboarding_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            OnboardingFormCard(
              localUrl = localUrl,
              onLocalUrlChange = { localUrl = it; formError = null },
              externalUrl = externalUrl,
              onExternalUrlChange = { externalUrl = it; formError = null },
              frontendPath = frontendPath,
              onFrontendPathChange = { frontendPath = it; formError = null },
              accessToken = accessToken,
              onAccessTokenChange = { accessToken = it; formError = null },
              showToken = showToken,
              onToggleTokenVisibility = { showToken = !showToken },
              preference = preference,
              onPreferenceChange = { preference = it; formError = null },
              pin = pin,
              onPinChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin = it; formError = null },
              confirmPin = confirmPin,
              onConfirmPinChange = {
                if (it.length <= 8 && it.all(Char::isDigit)) confirmPin = it
                formError = null
              },
              isTesting = isTesting,
              testResult = testResult,
              formError = formError,
              onTestClick = {
                onTestConnection(localUrl, externalUrl, frontendPath, accessToken, preference)
              },
              onSaveClick = {
                formError =
                  onSaveAndLaunch(
                    localUrl,
                    externalUrl,
                    frontendPath,
                    accessToken,
                    preference,
                    pin,
                    confirmPin,
                  )
              },
              modifier = Modifier.weight(0.62f),
            )
          }
        } else {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
              Modifier.widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
          ) {
            DomoluxBrandMark(size = 76.dp, showTagline = true)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
              text = stringResource(R.string.onboarding_title),
              style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = stringResource(R.string.onboarding_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(20.dp))
            OnboardingFormCard(
              localUrl = localUrl,
              onLocalUrlChange = { localUrl = it; formError = null },
              externalUrl = externalUrl,
              onExternalUrlChange = { externalUrl = it; formError = null },
              frontendPath = frontendPath,
              onFrontendPathChange = { frontendPath = it; formError = null },
              accessToken = accessToken,
              onAccessTokenChange = { accessToken = it; formError = null },
              showToken = showToken,
              onToggleTokenVisibility = { showToken = !showToken },
              preference = preference,
              onPreferenceChange = { preference = it; formError = null },
              pin = pin,
              onPinChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin = it; formError = null },
              confirmPin = confirmPin,
              onConfirmPinChange = {
                if (it.length <= 8 && it.all(Char::isDigit)) confirmPin = it
                formError = null
              },
              isTesting = isTesting,
              testResult = testResult,
              formError = formError,
              onTestClick = {
                onTestConnection(localUrl, externalUrl, frontendPath, accessToken, preference)
              },
              onSaveClick = {
                formError =
                  onSaveAndLaunch(
                    localUrl,
                    externalUrl,
                    frontendPath,
                    accessToken,
                    preference,
                    pin,
                    confirmPin,
                  )
              },
              enableInternalScroll = false,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun OnboardingFormCard(
  localUrl: String,
  onLocalUrlChange: (String) -> Unit,
  externalUrl: String,
  onExternalUrlChange: (String) -> Unit,
  frontendPath: String,
  onFrontendPathChange: (String) -> Unit,
  accessToken: String,
  onAccessTokenChange: (String) -> Unit,
  showToken: Boolean,
  onToggleTokenVisibility: () -> Unit,
  preference: ConnectionPreference,
  onPreferenceChange: (ConnectionPreference) -> Unit,
  pin: String,
  onPinChange: (String) -> Unit,
  confirmPin: String,
  onConfirmPinChange: (String) -> Unit,
  isTesting: Boolean,
  testResult: ConnectionTestResult?,
  formError: String?,
  onTestClick: () -> Unit,
  onSaveClick: () -> Unit,
  enableInternalScroll: Boolean = true,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier =
        Modifier.padding(24.dp).let { base ->
          if (enableInternalScroll) base.verticalScroll(rememberScrollState()) else base
        },
    ) {
      OutlinedTextField(
        value = localUrl,
        onValueChange = onLocalUrlChange,
        label = { Text(stringResource(R.string.field_local_url)) },
        placeholder = { Text(stringResource(R.string.field_local_url_hint)) },
        leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth().testTag("onboarding_local_url"),
      )

      OutlinedTextField(
        value = externalUrl,
        onValueChange = onExternalUrlChange,
        label = { Text(stringResource(R.string.field_external_url)) },
        placeholder = { Text(stringResource(R.string.field_external_url_hint)) },
        leadingIcon = { Icon(Icons.Default.Public, contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth().testTag("onboarding_external_url"),
      )

      OutlinedTextField(
        value = frontendPath,
        onValueChange = onFrontendPathChange,
        label = { Text(stringResource(R.string.field_frontend_path)) },
        placeholder = { Text(stringResource(R.string.field_frontend_path_hint)) },
        leadingIcon = { Icon(Icons.Default.Web, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("onboarding_frontend_path"),
      )

      OutlinedTextField(
        value = accessToken,
        onValueChange = onAccessTokenChange,
        label = { Text(stringResource(R.string.field_access_token)) },
        placeholder = { Text(stringResource(R.string.field_access_token_hint)) },
        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
        trailingIcon = {
          IconButton(onClick = onToggleTokenVisibility) {
            Icon(
              imageVector =
                if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
              contentDescription = stringResource(R.string.cd_visibility_toggle),
            )
          }
        },
        visualTransformation =
          if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("onboarding_access_token"),
      )

      Text(
        text = stringResource(R.string.field_connection_pref),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        val options =
          listOf(
            ConnectionPreference.LOCAL_FIRST to R.string.pref_local_first,
            ConnectionPreference.LOCAL_ONLY to R.string.pref_local_only,
            ConnectionPreference.EXTERNAL_ONLY to R.string.pref_external_only,
          )
        options.forEach { (value, labelRes) ->
          FilterChip(
            selected = preference == value,
            onClick = { onPreferenceChange(value) },
            label = { Text(stringResource(labelRes), style = MaterialTheme.typography.bodySmall) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
            modifier = Modifier.testTag("pref_${value.name.lowercase()}"),
          )
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedTextField(
          value = pin,
          onValueChange = onPinChange,
          label = { Text(stringResource(R.string.field_admin_pin)) },
          leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("onboarding_pin"),
        )
        OutlinedTextField(
          value = confirmPin,
          onValueChange = onConfirmPinChange,
          label = { Text(stringResource(R.string.field_admin_pin_confirm)) },
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("onboarding_pin_confirm"),
        )
      }

      if (testResult != null) {
        val (tint, icon, message) =
          when (testResult) {
            is ConnectionTestResult.Success ->
              Triple(
                if (testResult.frontendFound) DomoluxSuccess else DomoluxWarning,
                Icons.Default.CheckCircle,
                testResult.detail,
              )
            is ConnectionTestResult.Failure ->
              Triple(DomoluxError, Icons.Default.ErrorOutline, testResult.detail)
          }
        Surface(
          shape = MaterialTheme.shapes.small,
          color = tint.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, tint.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp),
          ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(text = message, style = MaterialTheme.typography.bodySmall, color = tint)
          }
        }
      }

      if (!formError.isNullOrEmpty()) {
        Text(
          text = formError,
          style = MaterialTheme.typography.bodySmall,
          color = DomoluxError,
          modifier = Modifier.testTag("onboarding_error_text"),
        )
      }

      Spacer(modifier = Modifier.height(4.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = onTestClick,
          enabled = !isTesting && (localUrl.isNotBlank() || externalUrl.isNotBlank()),
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.weight(1f).height(50.dp).testTag("onboarding_test_button"),
        ) {
          if (isTesting) {
            CircularProgressIndicator(
              strokeWidth = 2.dp,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.action_testing))
          } else {
            Icon(
              Icons.Default.NetworkCheck,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.action_test_connection))
          }
        }
        Button(
          onClick = onSaveClick,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.weight(1f).height(50.dp).testTag("onboarding_save_button"),
        ) {
          Text(
            text = stringResource(R.string.action_save_launch),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}
