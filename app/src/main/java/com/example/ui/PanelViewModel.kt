package com.example.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.DomoluxApp
import com.example.kiosk.KioskManager
import com.example.model.ConnectionTestResult
import com.example.model.DiagnosticSnapshot
import com.example.model.OrientationMode
import com.example.model.PanelConfig
import com.example.model.PanelScreenState
import com.example.security.UrlSecurityValidator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Simple MVVM controller managing the Domolux panel URL, live connection status,
 * automatic reconnect with exponential backoff, renderer recovery, and kiosk settings.
 * No admin PIN, Home Assistant API URL, or access token is stored by the app.
 */
class PanelViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as DomoluxApp
  private val configStore = app.configStore
  private val connectionTester = app.connectionTester
  private val networkMonitor = app.networkMonitor

  val config: StateFlow<PanelConfig> = configStore.config

  private val _screenState =
    MutableStateFlow<PanelScreenState>(
      if (configStore.config.value.isConfigured) {
        PanelScreenState.Loading(
          statusMessage = "Initializing Domolux Smart Panel…",
          progressPercent = 10,
        )
      } else {
        PanelScreenState.Onboarding
      }
    )
  val screenState: StateFlow<PanelScreenState> = _screenState.asStateFlow()

  private val _showSettings = MutableStateFlow(false)
  val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

  private val _testResult = MutableStateFlow<ConnectionTestResult?>(null)
  val testResult: StateFlow<ConnectionTestResult?> = _testResult.asStateFlow()

  private val _isTesting = MutableStateFlow(false)
  val isTesting: StateFlow<Boolean> = _isTesting.asStateFlow()

  private val _toastMessage = MutableStateFlow<String?>(null)
  val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

  private var retryJob: Job? = null
  private var reconnectAttempts = 0
  private var rendererRecoveryCount = 0
  private var lastError: String? = null
  private var cachedWebViewVersion = "Not initialized"
  private var lastIsLockTaskActive = false
  private val cachedIsDeviceOwner: Boolean = KioskManager.isDeviceOwner(app)

  private val _diagnostics = MutableStateFlow(buildDiagnosticsSnapshot(includePackageQueries = false))
  val diagnostics: StateFlow<DiagnosticSnapshot> = _diagnostics.asStateFlow()

  private val _loadUrlEvent = MutableStateFlow<LoadCommand?>(null)
  val loadUrlEvent: StateFlow<LoadCommand?> = _loadUrlEvent.asStateFlow()

  data class LoadCommand(val url: String, val forceReload: Boolean, val nonce: Long)

  init {
    viewModelScope.launch {
      networkMonitor.snapshot.collect { snap ->
        refreshDiagnosticsIfVisible()
        if (snap.hasNetwork && _screenState.value is PanelScreenState.Offline) {
          connectPanel(forceReload = true)
        }
      }
    }

    if (configStore.config.value.isConfigured) {
      connectPanel(forceReload = false)
    }
  }

  fun updateRuntimeEnvironment(webViewVersion: String, lockTaskActive: Boolean) {
    val changed = cachedWebViewVersion != webViewVersion || lastIsLockTaskActive != lockTaskActive
    cachedWebViewVersion = webViewVersion
    lastIsLockTaskActive = lockTaskActive
    if (changed) {
      refreshDiagnosticsIfVisible()
    }
  }

  fun clearToast() {
    _toastMessage.value = null
  }

  fun testConnection(panelUrl: String) {
    viewModelScope.launch {
      _isTesting.value = true
      _testResult.value = null
      _testResult.value = connectionTester.testPanelUrl(panelUrl)
      _isTesting.value = false
    }
  }

  fun completeOnboarding(panelUrl: String): String? {
    val baseUrl =
      when (val res = UrlSecurityValidator.validatePanelUrl(panelUrl)) {
        is UrlSecurityValidator.ValidationResult.Invalid -> return res.reason
        is UrlSecurityValidator.ValidationResult.Valid -> res.normalizedBaseUrl
      }

    val newConfig =
      configStore.config.value.copy(
        isConfigured = true,
        panelUrl = baseUrl,
      )
    configStore.saveConfig(newConfig)
    _testResult.value = null
    reconnectAttempts = 0
    rendererRecoveryCount = 0
    lastError = null
    connectPanel(forceReload = true)
    return null
  }

  fun updateSettings(
    panelUrl: String,
    keepAwake: Boolean,
    brightnessPercent: Int,
    autoDimMinutes: Int,
    orientationMode: OrientationMode,
    launchOnBoot: Boolean,
    lockTaskEnabled: Boolean,
    reconnectAfterSave: Boolean,
  ): String? {
    val baseUrl =
      when (val res = UrlSecurityValidator.validatePanelUrl(panelUrl)) {
        is UrlSecurityValidator.ValidationResult.Invalid -> return res.reason
        is UrlSecurityValidator.ValidationResult.Valid -> res.normalizedBaseUrl
      }

    val updated =
      configStore.config.value.copy(
        isConfigured = true,
        panelUrl = baseUrl,
        keepScreenAwake = keepAwake,
        brightnessPercent = brightnessPercent.coerceIn(10, 100),
        autoDimMinutes = autoDimMinutes.coerceAtLeast(0),
        orientationMode = orientationMode,
        launchOnBoot = launchOnBoot,
        lockTaskEnabled = lockTaskEnabled,
      )
    configStore.saveConfig(updated)
    _toastMessage.value = "Settings saved"
    refreshDiagnosticsIfVisible()
    if (reconnectAfterSave) {
      _showSettings.value = false
      reconnectAttempts = 0
      connectPanel(forceReload = true)
    }
    return null
  }

  fun openSettings() {
    _testResult.value = null
    _diagnostics.value = buildDiagnosticsSnapshot(includePackageQueries = true)
    _showSettings.value = true
  }

  fun closeSettings() {
    _showSettings.value = false
  }

  fun resetAllConfiguration() {
    retryJob?.cancel()
    _showSettings.value = false
    configStore.resetAll()
    reconnectAttempts = 0
    rendererRecoveryCount = 0
    lastError = null
    _loadUrlEvent.value = null
    _screenState.value = PanelScreenState.Onboarding
  }

  fun connectPanel(forceReload: Boolean = false) {
    retryJob?.cancel()
    val cfg = configStore.config.value
    if (!cfg.isConfigured || cfg.panelUrl.isBlank()) {
      _screenState.value = PanelScreenState.Onboarding
      return
    }
    val targetUrl =
      UrlSecurityValidator.buildDomoluxUrl(cfg.panelUrl)
        ?: run {
          _screenState.value =
            PanelScreenState.Offline(
              reason = "Invalid Home Assistant URL.",
            )
          return
        }
    _screenState.value =
      PanelScreenState.Loading(
        statusMessage = "Loading Domolux interface…",
        progressPercent = 12,
      )
    _loadUrlEvent.value =
      LoadCommand(
        url = targetUrl,
        forceReload = forceReload,
        nonce = SystemClock.elapsedRealtimeNanos(),
      )
    refreshDiagnosticsIfVisible()
  }

  fun onWebProgressChanged(progress: Int) {
    val current = _screenState.value
    if (current is PanelScreenState.Loading) {
      _screenState.value = current.copy(progressPercent = progress)
    }
  }

  fun onWebPageStarted(url: String) {
    val current = _screenState.value
    if (current is PanelScreenState.Loading) {
      _screenState.value = current.copy(progressPercent = current.progressPercent.coerceAtLeast(25))
    }
  }

  fun onWebPageFinished(url: String) {
    if (url.isBlank() || url == "about:blank") return
    val current = _screenState.value
    if (
      current is PanelScreenState.RendererError ||
        current is PanelScreenState.Offline ||
        current is PanelScreenState.Onboarding
    ) {
      return
    }
    reconnectAttempts = 0
    rendererRecoveryCount = 0
    lastError = null
    _screenState.value = PanelScreenState.Live(activeUrl = url)
    refreshDiagnosticsIfVisible()
  }

  fun refreshPanel() {
    connectPanel(forceReload = true)
  }

  fun onWebMainFrameError(errorCode: Int, description: String) {
    reconnectAttempts++
    lastError = description
    _screenState.value =
      PanelScreenState.Offline(
        reason = description,
        retryInSeconds = AUTO_RETRY_INTERVAL_SECONDS,
      )
    refreshDiagnosticsIfVisible()

    retryJob?.cancel()
    retryJob =
      viewModelScope.launch {
        for (remaining in AUTO_RETRY_INTERVAL_SECONDS downTo 1) {
          val current = _screenState.value
          if (current is PanelScreenState.Offline) {
            _screenState.value = current.copy(retryInSeconds = remaining)
          } else {
            return@launch
          }
          delay(1_000L)
        }
        connectPanel(forceReload = true)
      }
  }

  fun onBlockedNavigation(url: String) {
    _toastMessage.value = "Blocked external navigation"
    refreshDiagnosticsIfVisible()
  }

  fun onJsConnectionState(state: String) {
    if (state == "connected") {
      reconnectAttempts = 0
    }
    refreshDiagnosticsIfVisible()
  }

  fun onRendererGone(didCrash: Boolean, resetWebView: () -> Unit) {
    retryJob?.cancel()
    rendererRecoveryCount++
    refreshDiagnosticsIfVisible()
    resetWebView()
    if (rendererRecoveryCount <= MAX_AUTO_RENDERER_RECOVERIES) {
      connectPanel(forceReload = true)
    } else {
      _screenState.value =
        PanelScreenState.RendererError(
          didCrash = didCrash,
          recoveryCount = rendererRecoveryCount,
        )
    }
  }

  fun recoverFromRendererError() {
    rendererRecoveryCount = 0
    connectPanel(forceReload = true)
  }

  private fun refreshDiagnosticsIfVisible() {
    if (_showSettings.value) {
      _diagnostics.value = buildDiagnosticsSnapshot(includePackageQueries = true)
    }
  }

  private fun buildDiagnosticsSnapshot(includePackageQueries: Boolean): DiagnosticSnapshot {
    val runtime = Runtime.getRuntime()
    val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)
    val fullPanelUrl = UrlSecurityValidator.buildDomoluxUrl(configStore.config.value.panelUrl).orEmpty()
    val isDefaultLauncher =
      if (includePackageQueries) KioskManager.isDefaultHomeLauncher(app) else false
    return DiagnosticSnapshot(
      appVersion = BuildConfig.VERSION_NAME,
      panelUrl = fullPanelUrl,
      webViewVersion = cachedWebViewVersion,
      isDeviceOwner = cachedIsDeviceOwner,
      isLockTaskActive = lastIsLockTaskActive,
      isDefaultLauncher = isDefaultLauncher,
      networkSnapshot = networkMonitor.snapshot.value,
      lastError = lastError,
      rendererRecoveries = rendererRecoveryCount,
      reconnectAttempts = reconnectAttempts,
      memoryUsedMb = usedMb,
    )
  }

  override fun onCleared() {
    retryJob?.cancel()
    super.onCleared()
  }

  companion object {
    private const val MAX_AUTO_RENDERER_RECOVERIES = 3
    const val AUTO_RETRY_INTERVAL_SECONDS = 10
    const val AUTO_RETRY_INTERVAL_MS = AUTO_RETRY_INTERVAL_SECONDS * 1_000L
  }
}
