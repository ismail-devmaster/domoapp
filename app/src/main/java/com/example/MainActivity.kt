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
import com.example.ui.DomoluxPanelRoot
import com.example.ui.PanelViewModel
import com.example.ui.theme.DomoluxSmartPanelTheme
import com.example.webview.DomoluxWebViewController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Minimal dedicated kiosk Activity hosting a single long-lived WebView instance
 * displaying the hosted Domolux HTML interface.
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
        onBlockedNavigation = viewModel::onBlockedNavigation,
        onRendererGone = { didCrash ->
          viewModel.onRendererGone(didCrash) { webViewController.destroyAndReset() }
        },
        onRequestSettings = {
          runOnUiThread { viewModel.openSettings() }
        },
        onJsConnectionState = { state ->
          runOnUiThread { viewModel.onJsConnectionState(state) }
        },
      )

    viewModel.updateRuntimeEnvironment(
      webViewVersion = webViewController.webViewVersion(),
      lockTaskActive = KioskManager.isLockTaskActive(this),
    )

    onBackPressedDispatcher.addCallback(
      this,
      object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
          if (viewModel.showSettings.value) {
            viewModel.closeSettings()
          } else if (!KioskManager.isDefaultHomeLauncher(this@MainActivity)) {
            KioskManager.setLockTaskMode(this@MainActivity, false)
            finish()
          }
        }
      },
    )

    // Apply saved orientation before setContent to avoid a mid-launch SurfaceSyncGroup resize
    KioskManager.applyOrientation(this, viewModel.config.value.orientationMode)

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
        val lockTaskActive = KioskManager.isLockTaskActive(this@MainActivity)
        if (config.lockTaskEnabled != lockTaskActive) {
          KioskManager.setLockTaskMode(this@MainActivity, config.lockTaskEnabled)
        }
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
          onOpenHomeSettings = {
            KioskManager.openHomeSettings(this@MainActivity)
          },
          onExitApp = {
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
