package com.example.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.DomoluxApp
import com.example.kiosk.KioskManager
import com.example.model.ActiveEndpoint
import com.example.model.ConnectionPreference
import com.example.model.ConnectionTestResult
import com.example.model.DiagnosticSnapshot
import com.example.model.EndpointHealth
import com.example.model.OrientationMode
import com.example.model.PanelConfig
import com.example.model.PanelScreenState
import com.example.model.PinGateTarget
import com.example.security.PinHasher
import com.example.security.UrlSecurityValidator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Central MVVM controller coordinating encrypted panel config, local-first HA failover,
 * PIN-protected admin workflows, renderer recovery, and live diagnostics.
 */
class PanelViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as DomoluxApp
  private val configStore = app.configStore
  private val connectionTester = app.connectionTester
  private val networkMonitor = app.networkMonitor
  private val failoverManager = app.failoverManager

  val config: StateFlow<PanelConfig> = configStore.config

  private val _screenState =
    MutableStateFlow<PanelScreenState>(
      if (configStore.config.value.isConfigured) {
        PanelScreenState.Loading(
          endpoint = ActiveEndpoint.NONE,
          statusMessage = "Initializing Domolux Smart Panel…",
          progressPercent = 10,
        )
      } else {
        PanelScreenState.Onboarding
      }
    )
  val screenState: StateFlow<PanelScreenState> = _screenState.asStateFlow()

  private val _showAdminSettings = MutableStateFlow(false)
  val showAdminSettings: StateFlow<Boolean> = _showAdminSettings.asStateFlow()

  private val _pinGateTarget = MutableStateFlow<PinGateTarget?>(null)
  val pinGateTarget: StateFlow<PinGateTarget?> = _pinGateTarget.asStateFlow()

  private val _pinError = MutableStateFlow<String?>(null)
  val pinError: StateFlow<String?> = _pinError.asStateFlow()

  private val _pinLockoutSeconds = MutableStateFlow(0)
  val pinLockoutSeconds: StateFlow<Int> = _pinLockoutSeconds.asStateFlow()

  private val _testResult = MutableStateFlow<ConnectionTestResult?>(null)
  val testResult: StateFlow<ConnectionTestResult?> = _testResult.asStateFlow()

  private val _isTesting = MutableStateFlow(false)
  val isTesting: StateFlow<Boolean> = _isTesting.asStateFlow()

  private val _toastMessage = MutableStateFlow<String?>(null)
  val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

  private var retryJob: Job? = null
  private var localReturnProbeJob: Job? = null
  private var lockoutJob: Job? = null
  private var failedPinAttempts = 0
  private var rendererRecoveryCount = 0
  private var lastSwitchReason = ""
  private var endpointHealth = EndpointHealth()
  private var cachedWebViewVersion = "System WebView"
  private var lastIsLockTaskActive = false

  private val _diagnostics = MutableStateFlow(buildDiagnosticsSnapshot())
  val diagnostics: StateFlow<DiagnosticSnapshot> = _diagnostics.asStateFlow()

  private val _loadUrlEvent = MutableStateFlow<LoadCommand?>(null)
  val loadUrlEvent: StateFlow<LoadCommand?> = _loadUrlEvent.asStateFlow()

  data class LoadCommand(val url: String, val forceReload: Boolean, val nonce: Long)

  init {
    viewModelScope.launch {
      networkMonitor.snapshot.collect { snap ->
        _diagnostics.value = buildDiagnosticsSnapshot()
        if (snap.hasNetwork && _screenState.value is PanelScreenState.Offline) {
          connectActiveEndpoint(forceReload = true)
        } else if (snap.isWifiOrEthernet && failoverManager.activeEndpoint() == ActiveEndpoint.EXTERNAL) {
          scheduleLocalReturnProbe()
        }
      }
    }

    if (configStore.config.value.isConfigured) {
      failoverManager.selectInitialEndpoint(configStore.config.value)
      connectActiveEndpoint(forceReload = false)
    }
  }

  fun updateRuntimeEnvironment(webViewVersion: String, lockTaskActive: Boolean) {
    cachedWebViewVersion = webViewVersion
    lastIsLockTaskActive = lockTaskActive
    _diagnostics.value = buildDiagnosticsSnapshot()
  }

  fun clearToast() {
    _toastMessage.value = null
  }

  fun clearTestResult() {
    _testResult.value = null
  }

  fun testConnection(
    localUrl: String,
    externalUrl: String,
    frontendPath: String,
    accessToken: String,
    preference: ConnectionPreference,
  ) {
    viewModelScope.launch {
      _isTesting.value = true
      _testResult.value = null
      val targetLocal =
        when (preference) {
          ConnectionPreference.EXTERNAL_ONLY -> false
          ConnectionPreference.LOCAL_ONLY -> true
          ConnectionPreference.LOCAL_FIRST -> localUrl.isNotBlank()
        }
      val urlToTest = if (targetLocal) localUrl else externalUrl
      val result =
        connectionTester.testEndpoint(
          baseUrl = urlToTest,
          frontendPath = frontendPath,
          accessToken = accessToken.trim(),
          isLocalEndpoint = targetLocal,
        )
      _testResult.value = result
      _isTesting.value = false
    }
  }

  fun completeOnboarding(
    localUrl: String,
    externalUrl: String,
    frontendPath: String,
    accessToken: String,
    preference: ConnectionPreference,
    pin: String,
    confirmPin: String,
  ): String? {
    val cleanLocal = localUrl.trim()
    val cleanExternal = externalUrl.trim()
    if (cleanLocal.isEmpty() && cleanExternal.isEmpty()) {
      return "Enter at least one Home Assistant URL."
    }

    var normalizedLocal = ""
    if (cleanLocal.isNotEmpty()) {
      when (val res = UrlSecurityValidator.validateBaseUrl(cleanLocal, allowPrivateHttp = true)) {
        is UrlSecurityValidator.ValidationResult.Invalid -> return "Local URL: ${res.reason}"
        is UrlSecurityValidator.ValidationResult.Valid -> normalizedLocal = res.normalizedUrl
      }
    }

    var normalizedExternal = ""
    if (cleanExternal.isNotEmpty()) {
      when (val res = UrlSecurityValidator.validateBaseUrl(cleanExternal, allowPrivateHttp = false)) {
        is UrlSecurityValidator.ValidationResult.Invalid -> return "External URL: ${res.reason}"
        is UrlSecurityValidator.ValidationResult.Valid -> normalizedExternal = res.normalizedUrl
      }
    }

    if (preference == ConnectionPreference.LOCAL_ONLY && normalizedLocal.isEmpty()) {
      return "Local Only mode requires a valid Local Home Assistant URL."
    }
    if (preference == ConnectionPreference.EXTERNAL_ONLY && normalizedExternal.isEmpty()) {
      return "External Only mode requires a valid HTTPS External URL."
    }

    val safePath =
      UrlSecurityValidator.sanitizeFrontendPath(frontendPath)
        ?: return "Frontend path is invalid. Example: /local/domolux/index.html"

    if (!PinHasher.isValidPinFormat(pin)) {
      return "Administrator PIN must be 4 to 8 digits."
    }
    if (pin != confirmPin) {
      return "Administrator PIN confirmation does not match."
    }

    configStore.savePin(pin)
    val newConfig =
      configStore.config.value.copy(
        isConfigured = true,
        localUrl = normalizedLocal,
        externalUrl = normalizedExternal,
        frontendPath = safePath,
        connectionPreference = preference,
        accessToken = accessToken.trim(),
      )
    configStore.saveConfig(newConfig)
    failoverManager.reset()
    failoverManager.selectInitialEndpoint(newConfig)
    _testResult.value = null
    rendererRecoveryCount = 0
    connectActiveEndpoint(forceReload = true)
    return null
  }

  fun updateSettings(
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
  ): String? {
    val cleanLocal = localUrl.trim()
    val cleanExternal = externalUrl.trim()
    if (cleanLocal.isEmpty() && cleanExternal.isEmpty()) {
      return "Enter at least one Home Assistant URL."
    }

    var normalizedLocal = ""
    if (cleanLocal.isNotEmpty()) {
      when (val res = UrlSecurityValidator.validateBaseUrl(cleanLocal, allowPrivateHttp = true)) {
        is UrlSecurityValidator.ValidationResult.Invalid -> return "Local URL: ${res.reason}"
        is UrlSecurityValidator.ValidationResult.Valid -> normalizedLocal = res.normalizedUrl
      }
    }

    var normalizedExternal = ""
    if (cleanExternal.isNotEmpty()) {
      when (val res = UrlSecurityValidator.validateBaseUrl(cleanExternal, allowPrivateHttp = false)) {
        is UrlSecurityValidator.ValidationResult.Invalid -> return "External URL: ${res.reason}"
        is UrlSecurityValidator.ValidationResult.Valid -> normalizedExternal = res.normalizedUrl
      }
    }

    val safePath =
      UrlSecurityValidator.sanitizeFrontendPath(frontendPath)
        ?: return "Frontend path is invalid."

    val updated =
      configStore.config.value.copy(
        isConfigured = true,
        localUrl = normalizedLocal,
        externalUrl = normalizedExternal,
        frontendPath = safePath,
        connectionPreference = preference,
        accessToken = accessToken.trim(),
        keepScreenAwake = keepAwake,
        brightnessPercent = brightnessPercent.coerceIn(10, 100),
        autoDimMinutes = autoDimMinutes.coerceAtLeast(0),
        orientationMode = orientationMode,
        launchOnBoot = launchOnBoot,
        lockTaskEnabled = lockTaskEnabled,
      )
    configStore.saveConfig(updated)
    _toastMessage.value = "Settings saved"
    _diagnostics.value = buildDiagnosticsSnapshot()
    if (reconnectAfterSave) {
      _showAdminSettings.value = false
      failoverManager.reset()
      failoverManager.selectInitialEndpoint(updated)
      connectActiveEndpoint(forceReload = true)
    }
    return null
  }

  fun changePin(newPin: String, confirmPin: String): String? {
    if (!PinHasher.isValidPinFormat(newPin)) {
      return "PIN must be 4 to 8 digits."
    }
    if (newPin != confirmPin) {
      return "PIN confirmation does not match."
    }
    configStore.savePin(newPin)
    _toastMessage.value = "Administrator PIN updated"
    return null
  }

  fun requestPinGate(target: PinGateTarget) {
    if (!configStore.hasPin()) {
      if (target == PinGateTarget.ADMIN_SETTINGS) {
        _showAdminSettings.value = true
      }
      return
    }
    _pinError.value = null
    _pinGateTarget.value = target
  }

  fun dismissPinGate() {
    _pinGateTarget.value = null
    _pinError.value = null
  }

  fun submitPin(pin: String, onExitAuthorized: () -> Unit) {
    if (_pinLockoutSeconds.value > 0) return
    val target = _pinGateTarget.value ?: return
    if (configStore.verifyPin(pin)) {
      failedPinAttempts = 0
      _pinError.value = null
      _pinGateTarget.value = null
      when (target) {
        PinGateTarget.ADMIN_SETTINGS -> {
          _diagnostics.value = buildDiagnosticsSnapshot()
          _showAdminSettings.value = true
        }
        PinGateTarget.EXIT_APP -> onExitAuthorized()
      }
    } else {
      failedPinAttempts++
      if (failedPinAttempts >= 5) {
        failedPinAttempts = 0
        startPinLockout(30)
      } else {
        _pinError.value = "Incorrect PIN (${5 - failedPinAttempts} attempts remaining)"
      }
    }
  }

  private fun startPinLockout(seconds: Int) {
    lockoutJob?.cancel()
    lockoutJob =
      viewModelScope.launch {
        for (remaining in seconds downTo 1) {
          _pinLockoutSeconds.value = remaining
          _pinError.value = "Too many attempts. Wait ${remaining}s."
          delay(1_000L)
        }
        _pinLockoutSeconds.value = 0
        _pinError.value = null
      }
  }

  fun closeAdminSettings() {
    _showAdminSettings.value = false
  }

  fun clearStoredAuth() {
    configStore.clearAccessToken()
    _toastMessage.value = "Stored token cleared"
  }

  fun resetAllConfiguration() {
    retryJob?.cancel()
    localReturnProbeJob?.cancel()
    _showAdminSettings.value = false
    configStore.resetAll()
    failoverManager.reset()
    rendererRecoveryCount = 0
    _loadUrlEvent.value = null
    _screenState.value = PanelScreenState.Onboarding
  }

  fun connectActiveEndpoint(forceReload: Boolean = false) {
    retryJob?.cancel()
    val cfg = configStore.config.value
    if (!cfg.isConfigured) {
      _screenState.value = PanelScreenState.Onboarding
      return
    }
    var endpoint = failoverManager.activeEndpoint()
    if (endpoint == ActiveEndpoint.NONE || failoverManager.urlFor(endpoint, cfg).isBlank()) {
      endpoint = failoverManager.selectInitialEndpoint(cfg)
    }
    val baseUrl = failoverManager.urlFor(endpoint, cfg)
    val fullUrl = UrlSecurityValidator.buildDashboardUrl(baseUrl, cfg.frontendPath)
    if (fullUrl == null) {
      _screenState.value =
        PanelScreenState.Offline(
          endpoint = endpoint,
          reason = "Invalid Home Assistant URL or Domolux frontend path.",
          canSwitchEndpoint = failoverManager.canSwitchToAlternate(cfg),
        )
      return
    }
    _screenState.value =
      PanelScreenState.Loading(
        endpoint = endpoint,
        statusMessage =
          if (endpoint == ActiveEndpoint.LOCAL) {
            "Connecting to local Home Assistant…"
          } else {
            "Connecting to external Home Assistant…"
          },
        progressPercent = 12,
      )
    _loadUrlEvent.value = LoadCommand(url = fullUrl, forceReload = forceReload, nonce = SystemClock.elapsedRealtimeNanos())
    _diagnostics.value = buildDiagnosticsSnapshot()
  }

  fun switchEndpointManually() {
    val cfg = configStore.config.value
    if (!failoverManager.canSwitchToAlternate(cfg)) return
    val next = failoverManager.forceSwitchToAlternate(cfg, System.currentTimeMillis())
    lastSwitchReason = "Switched manually to ${next.name.lowercase()}"
    connectActiveEndpoint(forceReload = true)
  }

  fun onWebProgressChanged(progress: Int) {
    val current = _screenState.value
    if (current is PanelScreenState.Loading) {
      _screenState.value =
        current.copy(
          progressPercent = progress,
          statusMessage =
            if (progress > 60) "Loading Domolux interface…" else current.statusMessage,
        )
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
      current is PanelScreenState.AuthError ||
        current is PanelScreenState.RendererError ||
        current is PanelScreenState.Offline ||
        current is PanelScreenState.Onboarding
    ) {
      return
    }
    val endpoint = failoverManager.activeEndpoint()
    failoverManager.onConnectionSuccess(endpoint)
    rendererRecoveryCount = 0
    _screenState.value = PanelScreenState.Live(endpoint = endpoint, activeUrl = url)
    _diagnostics.value = buildDiagnosticsSnapshot()
    if (endpoint == ActiveEndpoint.EXTERNAL) {
      scheduleLocalReturnProbe()
    } else {
      localReturnProbeJob?.cancel()
    }
  }

  fun onWebMainFrameError(errorCode: Int, description: String) {
    val cfg = configStore.config.value
    val decision = failoverManager.onBackgroundLocalProbeResult(cfg, false, System.currentTimeMillis())
    if (decision == null) {
      val failover = failoverManager.onConnectionFailure(cfg, System.currentTimeMillis())
      lastSwitchReason = failover.reason
      endpointHealth = endpointHealth.copy(lastError = description, lastCheckedEpochMs = System.currentTimeMillis())
      _diagnostics.value = buildDiagnosticsSnapshot()

      if (failover.shouldSwitch) {
        _screenState.value =
          PanelScreenState.Loading(
            endpoint = failover.nextEndpoint,
            statusMessage =
              if (failover.nextEndpoint == ActiveEndpoint.EXTERNAL) {
                "Local unreachable — switching to external endpoint…"
              } else {
                "External unreachable — retrying local endpoint…"
              },
            progressPercent = 15,
          )
        retryJob?.cancel()
        retryJob =
          viewModelScope.launch {
            delay(failover.retryDelayMs)
            connectActiveEndpoint(forceReload = true)
          }
      } else {
        val retrySeconds = (failover.retryDelayMs / 1000L).toInt().coerceAtLeast(3)
        _screenState.value =
          PanelScreenState.Offline(
            endpoint = failoverManager.activeEndpoint(),
            reason = description,
            canSwitchEndpoint = failoverManager.canSwitchToAlternate(cfg),
            retryInSeconds = retrySeconds,
          )
        retryJob?.cancel()
        retryJob =
          viewModelScope.launch {
            delay(failover.retryDelayMs)
            connectActiveEndpoint(forceReload = true)
          }
      }
    }
  }

  fun onWebAuthFailure(httpStatus: Int, description: String) {
    retryJob?.cancel()
    endpointHealth =
      endpointHealth.copy(
        lastError = "Auth HTTP $httpStatus",
        lastCheckedEpochMs = System.currentTimeMillis(),
      )
    _screenState.value =
      PanelScreenState.AuthError(
        endpoint = failoverManager.activeEndpoint(),
        detail = description,
      )
    _diagnostics.value = buildDiagnosticsSnapshot()
  }

  fun onBlockedNavigation(url: String) {
    _toastMessage.value = "Blocked external navigation"
    _diagnostics.value = buildDiagnosticsSnapshot()
  }

  fun onJsConnectionState(state: String) {
    if (state == "connected") {
      failoverManager.onConnectionSuccess(failoverManager.activeEndpoint())
    }
    _diagnostics.value = buildDiagnosticsSnapshot()
  }

  fun onRendererGone(didCrash: Boolean, resetWebView: () -> Unit) {
    retryJob?.cancel()
    rendererRecoveryCount++
    _diagnostics.value = buildDiagnosticsSnapshot()
    resetWebView()
    if (rendererRecoveryCount <= MAX_AUTO_RENDERER_RECOVERIES) {
      connectActiveEndpoint(forceReload = true)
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
    connectActiveEndpoint(forceReload = true)
  }

  private fun scheduleLocalReturnProbe() {
    val cfg = configStore.config.value
    if (
      cfg.connectionPreference != ConnectionPreference.LOCAL_FIRST ||
        cfg.localUrl.isBlank() ||
        failoverManager.activeEndpoint() != ActiveEndpoint.EXTERNAL
    ) {
      localReturnProbeJob?.cancel()
      return
    }
    if (localReturnProbeJob?.isActive == true) return
    localReturnProbeJob =
      viewModelScope.launch {
        while (failoverManager.activeEndpoint() == ActiveEndpoint.EXTERNAL) {
          delay(LOCAL_RETURN_PROBE_INTERVAL_MS)
          val (reachable, latencyMs) = connectionTester.probeQuick(cfg.localUrl, isLocalEndpoint = true)
          endpointHealth =
            endpointHealth.copy(
              localReachable = reachable,
              localLatencyMs = latencyMs,
              lastCheckedEpochMs = System.currentTimeMillis(),
            )
          val decision =
            failoverManager.onBackgroundLocalProbeResult(
              config = configStore.config.value,
              localReachable = reachable,
              nowEpochMs = System.currentTimeMillis(),
            )
          _diagnostics.value = buildDiagnosticsSnapshot()
          if (decision != null && decision.shouldSwitch) {
            lastSwitchReason = decision.reason
            connectActiveEndpoint(forceReload = true)
            break
          }
        }
      }
  }

  private fun buildDiagnosticsSnapshot(): DiagnosticSnapshot {
    val runtime = Runtime.getRuntime()
    val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)
    val cfg = configStore.config.value
    val active = failoverManager.activeEndpoint()
    return DiagnosticSnapshot(
      appVersion = BuildConfig.VERSION_NAME,
      activeEndpoint = active,
      activeUrl = failoverManager.urlFor(active, cfg),
      webViewVersion = cachedWebViewVersion,
      isDeviceOwner = KioskManager.isDeviceOwner(app),
      isLockTaskActive = lastIsLockTaskActive,
      networkSnapshot = networkMonitor.snapshot.value,
      health = endpointHealth,
      rendererRecoveries = rendererRecoveryCount,
      reconnectAttempts = failoverManager.reconnectAttempts(),
      lastSwitchReason = lastSwitchReason,
      memoryUsedMb = usedMb,
    )
  }

  override fun onCleared() {
    retryJob?.cancel()
    localReturnProbeJob?.cancel()
    lockoutJob?.cancel()
    super.onCleared()
  }

  companion object {
    private const val MAX_AUTO_RENDERER_RECOVERIES = 3
    private const val LOCAL_RETURN_PROBE_INTERVAL_MS = 45_000L
  }
}
