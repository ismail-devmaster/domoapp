package com.example

import android.content.ComponentCallbacks2
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.kiosk.KioskManager
import com.example.model.PinGateTarget
import com.example.ui.DomoluxPanelRoot
import com.example.ui.PanelViewModel
import com.example.ui.theme.DomoluxSmartPanelTheme
import com.example.webview.DomoluxWebViewController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Minimal dedicated kiosk Activity hosting a single long-lived WebView instance
 * wrapped in lightweight native Compose onboarding, fallback, and PIN-protected admin shells.
 */
class MainActivity : ComponentActivity() {

  private val viewModel: PanelViewModel by viewModels()
  private lateinit var webViewController: DomoluxWebViewController

  private var isIdleDimmed by mutableStateOf(false)
  private var idleDimJob: Job? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    webViewController =
      DomoluxWebViewController(
        context = this,
        configProvider = { viewModel.config.value },
        onProgressChanged = viewModel::onWebProgressChanged,
        onPageStarted = viewModel::onWebPageStarted,
        onPageFinished = viewModel::onWebPageFinished,
        onMainFrameError = viewModel::onWebMainFrameError,
        onAuthFailure = viewModel::onWebAuthFailure,
        onBlockedNavigation = viewModel::onBlockedNavigation,
        onRendererGone = { didCrash ->
          viewModel.onRendererGone(didCrash) { webViewController.destroyAndReset() }
        },
        onRequestAdminSettings = {
          runOnUiThread { viewModel.requestPinGate(PinGateTarget.ADMIN_SETTINGS) }
        },
        onJsConnectionState = { state ->
          runOnUiThread { viewModel.onJsConnectionState(state) }
        },
      )

    viewModel.updateRuntimeEnvironment(
      webViewVersion = webViewController.webViewVersion(),
      lockTaskActive = KioskManager.isLockTaskActive(this),
    )

    // Guard system back press so household users cannot accidentally leave the wall panel
    onBackPressedDispatcher.addCallback(
      this,
      object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
          when {
            viewModel.pinGateTarget.value != null -> viewModel.dismissPinGate()
            viewModel.showAdminSettings.value -> viewModel.closeAdminSettings()
            viewModel.config.value.isConfigured -> viewModel.requestPinGate(PinGateTarget.EXIT_APP)
            else -> finish()
          }
        }
      },
    )

    KioskManager.applyImmersiveMode(this)

    setContent {
      val config by viewModel.config.collectAsStateWithLifecycle()

      LaunchedEffect(
        config.keepScreenAwake,
        config.brightnessPercent,
        config.orientationMode,
        config.lockTaskEnabled,
        isIdleDimmed,
      ) {
        KioskManager.applyKeepScreenAwake(this@MainActivity, config.keepScreenAwake)
        KioskManager.applyBrightness(
          this@MainActivity,
          percent = config.brightnessPercent,
          dimmed = isIdleDimmed,
        )
        KioskManager.applyOrientation(this@MainActivity, config.orientationMode)
        KioskManager.setLockTaskMode(this@MainActivity, config.lockTaskEnabled)
        viewModel.updateRuntimeEnvironment(
          webViewVersion = webViewController.webViewVersion(),
          lockTaskActive = KioskManager.isLockTaskActive(this@MainActivity),
        )
        resetIdleTimer()
      }

      DomoluxSmartPanelTheme {
        DomoluxPanelRoot(
          viewModel = viewModel,
          webViewController = webViewController,
          isIdleDimmed = isIdleDimmed,
          onWakeFromDim = {
            isIdleDimmed = false
            resetIdleTimer()
          },
          onExitAuthorized = {
            KioskManager.setLockTaskMode(this@MainActivity, false)
            finish()
          },
        )
      }
    }
  }

  override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
    if (ev?.actionMasked == MotionEvent.ACTION_DOWN) {
      if (isIdleDimmed) {
        isIdleDimmed = false
      }
      resetIdleTimer()
    }
    return super.dispatchTouchEvent(ev)
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) {
      KioskManager.applyImmersiveMode(this)
    }
  }

  override fun onResume() {
    super.onResume()
    KioskManager.applyImmersiveMode(this)
    webViewController.onResume()
    resetIdleTimer()
  }

  override fun onPause() {
    idleDimJob?.cancel()
    webViewController.onPause()
    super.onPause()
  }

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
      // Release transient WebView cache only under OS memory pressure
      webViewController.clearCache()
    }
  }

  override fun onDestroy() {
    idleDimJob?.cancel()
    webViewController.destroyAndReset()
    super.onDestroy()
  }

  private fun resetIdleTimer() {
    idleDimJob?.cancel()
    val minutes = viewModel.config.value.autoDimMinutes
    if (minutes <= 0) {
      isIdleDimmed = false
      return
    }
    idleDimJob =
      lifecycleScope.launch {
        delay(minutes * 60_000L)
        isIdleDimmed = true
      }
  }
}
