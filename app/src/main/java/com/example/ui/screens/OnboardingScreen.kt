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
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ConnectionTestResult
import com.example.ui.components.DomoluxAtmosphericBackground
import com.example.ui.components.DomoluxBrandMark
import com.example.ui.theme.DomoluxError
import com.example.ui.theme.DomoluxSuccess

@Composable
fun OnboardingScreen(
  isTesting: Boolean,
  testResult: ConnectionTestResult?,
  onTestConnection: (panelUrl: String) -> Unit,
  onSaveAndLaunch: (panelUrl: String) -> String?,
) {
  var panelUrl by remember { mutableStateOf("") }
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
            modifier = Modifier.widthIn(max = 960.dp).fillMaxWidth(),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.weight(0.42f).padding(16.dp),
            ) {
              DomoluxBrandMark(size = 96.dp, showTagline = true)
              Spacer(modifier = Modifier.height(22.dp))
              Text(
                text = stringResource(R.string.onboarding_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = stringResource(R.string.onboarding_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
            OnboardingFormCard(
              panelUrl = panelUrl,
              onPanelUrlChange = { panelUrl = it; formError = null },
              isTesting = isTesting,
              testResult = testResult,
              formError = formError,
              onTestClick = { onTestConnection(panelUrl) },
              onSaveClick = { formError = onSaveAndLaunch(panelUrl) },
              modifier = Modifier.weight(0.58f),
            )
          }
        } else {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
              Modifier.widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
          ) {
            DomoluxBrandMark(size = 80.dp, showTagline = true)
            Spacer(modifier = Modifier.height(18.dp))
            Text(
              text = stringResource(R.string.onboarding_title),
              style = MaterialTheme.typography.headlineSmall,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = stringResource(R.string.onboarding_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(22.dp))
            OnboardingFormCard(
              panelUrl = panelUrl,
              onPanelUrlChange = { panelUrl = it; formError = null },
              isTesting = isTesting,
              testResult = testResult,
              formError = formError,
              onTestClick = { onTestConnection(panelUrl) },
              onSaveClick = { formError = onSaveAndLaunch(panelUrl) },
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
  panelUrl: String,
  onPanelUrlChange: (String) -> Unit,
  isTesting: Boolean,
  testResult: ConnectionTestResult?,
  formError: String?,
  onTestClick: () -> Unit,
  onSaveClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier.padding(24.dp),
    ) {
      OutlinedTextField(
        value = panelUrl,
        onValueChange = onPanelUrlChange,
        label = { Text(stringResource(R.string.field_panel_url)) },
        placeholder = { Text(stringResource(R.string.field_panel_url_hint)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_web), contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth().testTag("onboarding_panel_url"),
      )

      Text(
        text = stringResource(R.string.onboarding_helper_html),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (testResult != null) {
        val (tint, isSuccess, message) =
          when (testResult) {
            is ConnectionTestResult.Success ->
              Triple(DomoluxSuccess, true, testResult.detail)
            is ConnectionTestResult.Failure ->
              Triple(DomoluxError, false, testResult.detail)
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
            if (isSuccess) {
              Icon(Icons.Default.CheckCircle, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            } else {
              Icon(painterResource(R.drawable.ic_error_outline), contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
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

      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = onTestClick,
          enabled = !isTesting && panelUrl.isNotBlank(),
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.weight(1f).height(50.dp).testTag("onboarding_test_button"),
        ) {
          if (isTesting) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.action_testing))
          } else {
            Icon(painterResource(R.drawable.ic_network_check), contentDescription = null, modifier = Modifier.size(18.dp))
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
