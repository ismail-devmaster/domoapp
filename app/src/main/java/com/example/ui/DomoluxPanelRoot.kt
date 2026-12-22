package com.example.ui

import android.os.SystemClock
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.example.model.PinGateTarget
import com.example.ui.components.PinGateOverlay
import com.example.ui.screens.AdminSettingsScreen
import com.example.ui.screens.AuthErrorFallbackScreen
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
  onExitAuthorized: () -> Unit,
) {
  val config by viewModel.config.collectAsStateWithLifecycle()
  val screenState by viewModel.screenState.collectAsStateWithLifecycle()
  val showAdminSettings by viewModel.showAdminSettings.collectAsStateWithLifecycle()
  val pinGateTarget by viewModel.pinGateTarget.collectAsStateWithLifecycle()
  val pinError by viewModel.pinError.collectAsStateWithLifecycle()
  val pinLockoutSeconds by viewModel.pinLockoutSeconds.collectAsStateWithLifecycle()
  val isTesting by viewModel.isTesting.collectAsStateWithLifecycle()
  val testResult by viewModel.testResult.collectAsStateWithLifecycle()
  val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
  val loadCommand by viewModel.loadUrlEvent.collectAsStateWithLifecycle()
  val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

  // Forward URL load commands to the single long-lived WebView
  LaunchedEffect(loadCommand?.nonce) {
    val cmd = loadCommand ?: return@LaunchedEffect
    webViewController.loadUrlIfChanged(cmd.url, forceReload = cmd.forceReload)
  }

  // Auto-dismiss transient toast feedback
  LaunchedEffect(toastMessage) {
    if (toastMessage != null) {
      delay(2_600L)
      viewModel.clearToast()
    }
  }

  // Hidden 5-tap corner trigger to open installer PIN gate without cluttering Domolux UI
  var tapCount by remember { mutableIntStateOf(0) }
  var firstTapTimeMs by remember { mutableLongStateOf(0L) }
  val adminTriggerDesc = stringResource(R.string.cd_admin_trigger)

  Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    // Keep the single long-lived WebView mounted whenever configured so state persists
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

    // Native state overlays layered cleanly above the single WebView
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
          endpoint = state.endpoint,
          statusMessage = state.statusMessage,
          progressPercent = state.progressPercent,
        )
      }
      is PanelScreenState.Offline -> {
        OfflineFallbackScreen(
          endpoint = state.endpoint,
          reason = state.reason,
          canSwitchEndpoint = state.canSwitchEndpoint,
          retryInSeconds = state.retryInSeconds,
          onRetry = { viewModel.connectActiveEndpoint(forceReload = true) },
          onSwitchEndpoint = viewModel::switchEndpointManually,
          onOpenAdminSettings = { viewModel.requestPinGate(PinGateTarget.ADMIN_SETTINGS) },
        )
      }
      is PanelScreenState.AuthError -> {
        AuthErrorFallbackScreen(
          endpoint = state.endpoint,
          detail = state.detail,
          onRetry = { viewModel.connectActiveEndpoint(forceReload = true) },
          onOpenAdminSettings = { viewModel.requestPinGate(PinGateTarget.ADMIN_SETTINGS) },
        )
      }
      is PanelScreenState.RendererError -> {
        RendererErrorFallbackScreen(
          didCrash = state.didCrash,
          recoveryCount = state.recoveryCount,
          onRestore = viewModel::recoverFromRendererError,
          onOpenAdminSettings = { viewModel.requestPinGate(PinGateTarget.ADMIN_SETTINGS) },
        )
      }
      is PanelScreenState.Live -> {
        // Pure unobstructed Domolux interface; invisible 5-tap corner trigger for installer access
        Box(
          modifier =
            Modifier.align(Alignment.TopEnd)
              .size(56.dp)
              .semantics { contentDescription = adminTriggerDesc }
              .testTag("hidden_admin_trigger")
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
                  viewModel.requestPinGate(PinGateTarget.ADMIN_SETTINGS)
                }
              }
        )
      }
    }

    // Administrator Settings full-screen overlay
    if (showAdminSettings) {
      AdminSettingsScreen(
        config = config,
        diagnostics = diagnostics,
        isTesting = isTesting,
        testResult = testResult,
        onClose = viewModel::closeAdminSettings,
        onTestConnection = viewModel::testConnection,
        onSaveSettings = viewModel::updateSettings,
        onChangePin = viewModel::changePin,
        onReconnectNow = { viewModel.connectActiveEndpoint(forceReload = true) },
        onClearAuth = {
          viewModel.clearStoredAuth()
          webViewController.clearCookiesAndAuth()
        },
        onClearCache = {
          webViewController.clearCache()
        },
        onExitKiosk = {
          viewModel.closeAdminSettings()
          viewModel.requestPinGate(PinGateTarget.EXIT_APP)
        },
        onResetSetup = {
          webViewController.clearCookiesAndAuth()
          webViewController.clearCache()
          viewModel.resetAllConfiguration()
        },
      )
    }

    // PIN Gate overlay
    if (pinGateTarget != null) {
      PinGateOverlay(
        errorMessage = pinError,
        lockoutSeconds = pinLockoutSeconds,
        onSubmitPin = { pin -> viewModel.submitPin(pin, onExitAuthorized) },
        onDismiss = viewModel::dismissPinGate,
      )
    }

    // Idle dimming veil (touch anywhere wakes smoothly without reloading WebView)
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

    // Lightweight transient status toast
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
