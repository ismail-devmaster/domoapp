package com.example.ui

import android.os.SystemClock
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.PanelScreenState
import com.example.ui.screens.AdminSettingsScreen
import com.example.ui.screens.LoadingFallbackScreen
import com.example.ui.screens.OfflineFallbackScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.RendererErrorFallbackScreen
import com.example.webview.DomoluxWebViewController
import kotlinx.coroutines.delay

@Composable
fun DomoluxPanelRoot(
  viewModel: PanelViewModel,
  webViewController: DomoluxWebViewController,
  isIdleDimmed: Boolean,
  onWakeFromDim: () -> Unit,
  onOpenHomeSettings: () -> Unit,
  onExitApp: () -> Unit,
) {
  val config by viewModel.config.collectAsStateWithLifecycle()
  val screenState by viewModel.screenState.collectAsStateWithLifecycle()
  val showSettings by viewModel.showSettings.collectAsStateWithLifecycle()
  val isTesting by viewModel.isTesting.collectAsStateWithLifecycle()
  val testResult by viewModel.testResult.collectAsStateWithLifecycle()
  val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
  val loadCommand by viewModel.loadUrlEvent.collectAsStateWithLifecycle()
  val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

  LaunchedEffect(loadCommand?.nonce) {
    val cmd = loadCommand ?: return@LaunchedEffect
    webViewController.loadUrlIfChanged(cmd.url, forceReload = cmd.forceReload)
  }

  LaunchedEffect(toastMessage) {
    if (toastMessage != null) {
      delay(2_600L)
      viewModel.clearToast()
    }
  }

  var tapCount by remember { mutableIntStateOf(0) }
  var firstTapTimeMs by remember { mutableLongStateOf(0L) }
  val settingsTriggerDesc = stringResource(R.string.cd_settings_trigger)

  val rootModifier =
    if (screenState is PanelScreenState.Live) {
      Modifier.fillMaxSize()
    } else {
      Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
    }

  Box(modifier = rootModifier) {
    if (config.isConfigured && screenState !is PanelScreenState.Onboarding) {
      AndroidView(
        factory = {
          webViewController.getOrCreateWebView().apply {
            (parent as? ViewGroup)?.removeView(this)
            visibility = android.view.View.VISIBLE
            onResume()
            resumeTimers()
          }
        },
        update = { view ->
          if (view.visibility != android.view.View.VISIBLE) {
            view.visibility = android.view.View.VISIBLE
          }
        },
        modifier = Modifier.fillMaxSize().testTag("domolux_webview"),
      )
    }

    when (val state = screenState) {
      is PanelScreenState.Onboarding -> {
        OnboardingScreen(
          isTesting = isTesting,
          testResult = testResult,
          onTestConnection = viewModel::testConnection,
          onSaveAndLaunch = viewModel::completeOnboarding,
        )
      }
      is PanelScreenState.Loading -> {
        LoadingFallbackScreen(
          statusMessage = state.statusMessage,
          progressPercent = state.progressPercent,
        )
      }
      is PanelScreenState.Offline -> {
        OfflineFallbackScreen(
          reason = state.reason,
          retryInSeconds = state.retryInSeconds,
          onRetry = { viewModel.connectPanel(forceReload = true) },
          onOpenSettings = viewModel::openSettings,
        )
      }
      is PanelScreenState.RendererError -> {
        RendererErrorFallbackScreen(
          didCrash = state.didCrash,
          recoveryCount = state.recoveryCount,
          onRestore = viewModel::recoverFromRendererError,
          onOpenSettings = viewModel::openSettings,
        )
      }
      is PanelScreenState.Live -> {
        // Hidden 5-tap corner trigger opens Panel Settings directly (no PIN gate)
        Box(
          modifier =
            Modifier.align(Alignment.TopEnd)
              .size(56.dp)
              .semantics { contentDescription = settingsTriggerDesc }
              .testTag("hidden_settings_trigger")
              .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
              ) {
                val now = SystemClock.elapsedRealtime()
                if (now - firstTapTimeMs > 3_000L) {
                  tapCount = 1
                  firstTapTimeMs = now
                } else {
                  tapCount++
                }
                if (tapCount >= 5) {
                  tapCount = 0
                  viewModel.openSettings()
                }
              }
        )

        // Subtle manual Refresh button so users can reload Domolux anytime with one tap
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.62f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          modifier =
            Modifier.align(Alignment.BottomEnd)
              .padding(16.dp)
              .size(48.dp),
        ) {
          IconButton(
            onClick = viewModel::refreshPanel,
            modifier = Modifier.fillMaxSize().testTag("live_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Default.Refresh,
              contentDescription = stringResource(R.string.cd_refresh_panel),
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }
    }

    if (showSettings) {
      AdminSettingsScreen(
        config = config,
        diagnostics = diagnostics,
        isTesting = isTesting,
        testResult = testResult,
        onClose = viewModel::closeSettings,
        onTestConnection = viewModel::testConnection,
        onSaveSettings = viewModel::updateSettings,
        onReconnectNow = { viewModel.connectPanel(forceReload = true) },
        onOpenHomeSettings = onOpenHomeSettings,
        onClearCache = { webViewController.clearCache() },
        onExitApp = onExitApp,
        onResetSetup = {
          webViewController.clearCache()
          viewModel.resetAllConfiguration()
        },
      )
    }

    if (isIdleDimmed && screenState is PanelScreenState.Live) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(
              indication = null,
              interactionSource = remember { MutableInteractionSource() },
              onClick = onWakeFromDim,
            )
      )
    }

    if (!toastMessage.isNullOrEmpty()) {
      Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
        tonalElevation = 6.dp,
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
      ) {
        Text(
          text = toastMessage!!,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
      }
    }
  }
}
