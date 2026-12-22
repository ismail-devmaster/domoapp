package com.example.model

enum class OrientationMode {
  LANDSCAPE,
  PORTRAIT,
  AUTO,
}

/**
 * Persisted configuration for a single Domolux Smart Panel installation.
 * Home Assistant URL and authentication live inside the hosted Domolux HTML file itself;
 * the Android app only stores the encrypted panel URL and kiosk/display preferences.
 */
data class PanelConfig(
  val isConfigured: Boolean = false,
  val panelUrl: String = "",
  val keepScreenAwake: Boolean = true,
  val brightnessPercent: Int = 85,
  val autoDimMinutes: Int = 0, // 0 = disabled
  val orientationMode: OrientationMode = OrientationMode.LANDSCAPE,
  val launchOnBoot: Boolean = false,
  val lockTaskEnabled: Boolean = false,
)

sealed interface ConnectionTestResult {
  data class Success(
    val endpointUrl: String,
    val httpStatus: Int,
    val latencyMs: Long,
    val detail: String,
  ) : ConnectionTestResult

  data class Failure(
    val endpointUrl: String,
    val errorCode: String,
    val detail: String,
  ) : ConnectionTestResult
}

data class NetworkSnapshot(
  val hasNetwork: Boolean = false,
  val isWifiOrEthernet: Boolean = false,
  val hasInternetCapability: Boolean = false,
)

data class DiagnosticSnapshot(
  val appVersion: String = "",
  val panelUrl: String = "",
  val webViewVersion: String = "Not initialized",
  val isDeviceOwner: Boolean = false,
  val isLockTaskActive: Boolean = false,
  val isDefaultLauncher: Boolean = false,
  val networkSnapshot: NetworkSnapshot = NetworkSnapshot(),
  val lastError: String? = null,
  val rendererRecoveries: Int = 0,
  val reconnectAttempts: Int = 0,
  val memoryUsedMb: Long = 0L,
)

sealed interface PanelScreenState {
  data object Onboarding : PanelScreenState

  data class Loading(
    val statusMessage: String,
    val progressPercent: Int = 0,
  ) : PanelScreenState

  data class Live(
    val activeUrl: String,
  ) : PanelScreenState

  data class Offline(
    val reason: String,
    val retryInSeconds: Int? = null,
  ) : PanelScreenState

  data class RendererError(
    val didCrash: Boolean,
    val recoveryCount: Int,
  ) : PanelScreenState
}
