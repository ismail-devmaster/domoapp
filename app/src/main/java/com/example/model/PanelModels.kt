package com.example.model

enum class ConnectionPreference {
  LOCAL_FIRST,
  LOCAL_ONLY,
  EXTERNAL_ONLY,
}

enum class OrientationMode {
  LANDSCAPE,
  PORTRAIT,
  AUTO,
}

enum class ActiveEndpoint {
  NONE,
  LOCAL,
  EXTERNAL,
}

/**
 * Persisted configuration for a single Domolux Smart Panel tablet installation.
 * Sensitive fields (accessToken) are encrypted via Android Keystore before storage
 * and never written to logs or backups.
 */
data class PanelConfig(
  val isConfigured: Boolean = false,
  val localUrl: String = "",
  val externalUrl: String = "",
  val frontendPath: String = DEFAULT_FRONTEND_PATH,
  val connectionPreference: ConnectionPreference = ConnectionPreference.LOCAL_FIRST,
  val accessToken: String = "",
  val keepScreenAwake: Boolean = true,
  val brightnessPercent: Int = 85,
  val autoDimMinutes: Int = 0, // 0 = disabled
  val orientationMode: OrientationMode = OrientationMode.LANDSCAPE,
  val launchOnBoot: Boolean = false,
  val lockTaskEnabled: Boolean = false,
) {
  companion object {
    const val DEFAULT_FRONTEND_PATH = "/local/domolux/index.html"
  }
}

sealed interface ConnectionTestResult {
  data class Success(
    val endpointUrl: String,
    val httpStatus: Int,
    val latencyMs: Long,
    val frontendFound: Boolean,
    val detail: String,
  ) : ConnectionTestResult

  data class Failure(
    val endpointUrl: String,
    val errorCode: String,
    val detail: String,
    val isAuthError: Boolean = false,
  ) : ConnectionTestResult
}

data class EndpointHealth(
  val localReachable: Boolean? = null,
  val externalReachable: Boolean? = null,
  val localLatencyMs: Long? = null,
  val externalLatencyMs: Long? = null,
  val lastError: String? = null,
  val lastCheckedEpochMs: Long = 0L,
)

data class NetworkSnapshot(
  val hasNetwork: Boolean = false,
  val isWifiOrEthernet: Boolean = false,
  val hasInternetCapability: Boolean = false,
)

data class DiagnosticSnapshot(
  val appVersion: String = "",
  val activeEndpoint: ActiveEndpoint = ActiveEndpoint.NONE,
  val activeUrl: String = "",
  val webViewVersion: String = "Unknown",
  val isDeviceOwner: Boolean = false,
  val isLockTaskActive: Boolean = false,
  val networkSnapshot: NetworkSnapshot = NetworkSnapshot(),
  val health: EndpointHealth = EndpointHealth(),
  val rendererRecoveries: Int = 0,
  val reconnectAttempts: Int = 0,
  val lastSwitchReason: String = "",
  val memoryUsedMb: Long = 0L,
)

sealed interface PanelScreenState {
  data object Onboarding : PanelScreenState

  data class Loading(
    val endpoint: ActiveEndpoint,
    val statusMessage: String,
    val progressPercent: Int = 0,
  ) : PanelScreenState

  data class Live(
    val endpoint: ActiveEndpoint,
    val activeUrl: String,
  ) : PanelScreenState

  data class Offline(
    val endpoint: ActiveEndpoint,
    val reason: String,
    val canSwitchEndpoint: Boolean,
    val retryInSeconds: Int? = null,
  ) : PanelScreenState

  data class AuthError(
    val endpoint: ActiveEndpoint,
    val detail: String,
  ) : PanelScreenState

  data class RendererError(
    val didCrash: Boolean,
    val recoveryCount: Int,
  ) : PanelScreenState
}

enum class PinGateTarget {
  ADMIN_SETTINGS,
  EXIT_APP,
}
