package com.example

import android.content.ComponentCallbacks2
import android.os.Bundle
import android.os.SystemClock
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
  private var autoDimMinutes: Int = 0
  private var lastInteractionElapsedMs: Long = 0L
  private var isDefaultLauncherCached: Boolean = false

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

    val initialConfig = viewModel.config.value
    autoDimMinutes = initialConfig.autoDimMinutes
    isDefaultLauncherCached = KioskManager.isDefaultHomeLauncher(this)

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
          } else if (!isDefaultLauncherCached) {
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
        config.autoDimMinutes,
        config.orientationMode,
        config.lockTaskEnabled,
        isIdleDimmed,
      ) {
        autoDimMinutes = config.autoDimMinutes
        KioskManager.applyKeepScreenAwake(this@MainActivity, config.keepScreenAwake)
        KioskManager.applyBrightness(
          this@MainActivity,
          percent = config.brightnessPercent,
          dimmed = isIdleDimmed,
        )
        KioskManager.applyOrientation(this@MainActivity, config.orientationMode)
        val currentLockTask = KioskManager.isLockTaskActive(this@MainActivity)
        if (config.lockTaskEnabled != currentLockTask) {
          KioskManager.setLockTaskMode(this@MainActivity, config.lockTaskEnabled)
        }
        val updatedLockTask =
          if (config.lockTaskEnabled != currentLockTask) {
            KioskManager.isLockTaskActive(this@MainActivity)
          } else {
            currentLockTask
          }
        viewModel.updateRuntimeEnvironment(
          webViewVersion = webViewController.webViewVersion(),
          lockTaskActive = updatedLockTask,
        )
        scheduleIdleDimIfNeeded()
      }

      DomoluxSmartPanelTheme {
        DomoluxPanelRoot(
          viewModel = viewModel,
          webViewController = webViewController,
          isIdleDimmed = isIdleDimmed,
          onWakeFromDim = {
            isIdleDimmed = false
            lastInteractionElapsedMs = SystemClock.elapsedRealtime()
            scheduleIdleDimIfNeeded()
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
      if (autoDimMinutes > 0) {
        lastInteractionElapsedMs = SystemClock.elapsedRealtime()
        scheduleIdleDimIfNeeded()
      }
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
    isDefaultLauncherCached = KioskManager.isDefaultHomeLauncher(this)
    webViewController.onResume()
    lastInteractionElapsedMs = SystemClock.elapsedRealtime()
    scheduleIdleDimIfNeeded()
  }

  override fun onPause() {
    idleDimJob?.cancel()
    webViewController.onPause()
    super.onPause()
  }

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
      // Only free HTTP cache under RAM pressure so domolux.html localStorage/cookies stay intact.
      webViewController.clearHttpCache()
    }
  }

  override fun onDestroy() {
    idleDimJob?.cancel()
    webViewController.destroyAndReset()
    super.onDestroy()
  }

  private fun scheduleIdleDimIfNeeded() {
    val minutes = autoDimMinutes
    if (minutes <= 0) {
      idleDimJob?.cancel()
      idleDimJob = null
      isIdleDimmed = false
      return
    }
    if (idleDimJob?.isActive == true) return
    val timeoutMs = minutes * 60_000L
    if (lastInteractionElapsedMs == 0L) {
      lastInteractionElapsedMs = SystemClock.elapsedRealtime()
    }
    idleDimJob =
      lifecycleScope.launch {
        while (true) {
          val elapsed = SystemClock.elapsedRealtime() - lastInteractionElapsedMs
          val remaining = timeoutMs - elapsed
          if (remaining <= 0L) {
            isIdleDimmed = true
            break
          }
          delay(remaining)
        }
      }
  }
}
