package com.example.network

import com.example.model.ActiveEndpoint
import com.example.model.ConnectionPreference
import com.example.model.PanelConfig

/**
 * Deterministic local-first endpoint failover state machine with anti-flapping protection.
 *
 * Guarantees:
 * - Prefers Local Home Assistant whenever configured and reachable.
 * - Requires consecutive failures before failing over to External.
 * - Enforces a minimum hold-down cooldown between endpoint switches.
 * - Requires consecutive healthy Local probes before returning from External to Local.
 * - Computes bounded exponential backoff for retry scheduling.
 */
class EndpointFailoverManager(
  private val failureThreshold: Int = 2,
  private val localRecoveryThreshold: Int = 2,
  private val switchCooldownMs: Long = 30_000L,
) {

  data class FailoverDecision(
    val nextEndpoint: ActiveEndpoint,
    val shouldSwitch: Boolean,
    val reason: String,
    val retryDelayMs: Long,
  )

  private var currentEndpoint: ActiveEndpoint = ActiveEndpoint.NONE
  private var consecutiveFailures: Int = 0
  private var consecutiveLocalRecoveries: Int = 0
  private var totalReconnectAttempts: Int = 0
  private var lastSwitchEpochMs: Long = 0L

  fun activeEndpoint(): ActiveEndpoint = currentEndpoint

  fun reconnectAttempts(): Int = totalReconnectAttempts

  fun selectInitialEndpoint(config: PanelConfig): ActiveEndpoint {
    val hasLocal = config.localUrl.isNotBlank()
    val hasExternal = config.externalUrl.isNotBlank()
    val selected =
      when (config.connectionPreference) {
        ConnectionPreference.LOCAL_ONLY -> if (hasLocal) ActiveEndpoint.LOCAL else ActiveEndpoint.NONE
        ConnectionPreference.EXTERNAL_ONLY ->
          if (hasExternal) ActiveEndpoint.EXTERNAL else ActiveEndpoint.NONE
        ConnectionPreference.LOCAL_FIRST ->
          when {
            hasLocal -> ActiveEndpoint.LOCAL
            hasExternal -> ActiveEndpoint.EXTERNAL
            else -> ActiveEndpoint.NONE
          }
      }
    currentEndpoint = selected
    consecutiveFailures = 0
    consecutiveLocalRecoveries = 0
    return selected
  }

  fun urlFor(endpoint: ActiveEndpoint, config: PanelConfig): String =
    when (endpoint) {
      ActiveEndpoint.LOCAL -> config.localUrl
      ActiveEndpoint.EXTERNAL -> config.externalUrl
      ActiveEndpoint.NONE -> ""
    }

  fun canSwitchToAlternate(config: PanelConfig): Boolean =
    when (config.connectionPreference) {
      ConnectionPreference.LOCAL_FIRST ->
        config.localUrl.isNotBlank() && config.externalUrl.isNotBlank()
      ConnectionPreference.LOCAL_ONLY,
      ConnectionPreference.EXTERNAL_ONLY -> false
    }

  fun onConnectionSuccess(endpoint: ActiveEndpoint) {
    currentEndpoint = endpoint
    consecutiveFailures = 0
    totalReconnectAttempts = 0
    if (endpoint == ActiveEndpoint.LOCAL) {
      consecutiveLocalRecoveries = 0
    }
  }

  fun onConnectionFailure(
    config: PanelConfig,
    nowEpochMs: Long,
  ): FailoverDecision {
    consecutiveFailures++
    totalReconnectAttempts++
    consecutiveLocalRecoveries = 0

    val canFailover =
      config.connectionPreference == ConnectionPreference.LOCAL_FIRST &&
        config.localUrl.isNotBlank() &&
        config.externalUrl.isNotBlank()

    val cooldownElapsed = nowEpochMs - lastSwitchEpochMs >= switchCooldownMs || lastSwitchEpochMs == 0L

    if (canFailover && consecutiveFailures >= failureThreshold && cooldownElapsed) {
      val next =
        if (currentEndpoint == ActiveEndpoint.LOCAL) {
          ActiveEndpoint.EXTERNAL
        } else {
          ActiveEndpoint.LOCAL
        }
      currentEndpoint = next
      consecutiveFailures = 0
      lastSwitchEpochMs = nowEpochMs
      return FailoverDecision(
        nextEndpoint = next,
        shouldSwitch = true,
        reason =
          if (next == ActiveEndpoint.EXTERNAL) {
            "Local unreachable after $failureThreshold attempts; switching to external"
          } else {
            "External unreachable after $failureThreshold attempts; retrying local"
          },
        retryDelayMs = 1_500L,
      )
    }

    return FailoverDecision(
      nextEndpoint = currentEndpoint,
      shouldSwitch = false,
      reason = "Endpoint error (attempt $consecutiveFailures); retrying with backoff",
      retryDelayMs = computeBackoffMs(totalReconnectAttempts),
    )
  }

  /**
   * Called when currently running on External while Local is preferred.
   * Requires consecutive healthy Local probes AND cooldown expiry before returning to Local.
   */
  fun onBackgroundLocalProbeResult(
    config: PanelConfig,
    localReachable: Boolean,
    nowEpochMs: Long,
  ): FailoverDecision? {
    if (
      config.connectionPreference != ConnectionPreference.LOCAL_FIRST ||
        currentEndpoint != ActiveEndpoint.EXTERNAL ||
        config.localUrl.isBlank()
    ) {
      return null
    }
    if (!localReachable) {
      consecutiveLocalRecoveries = 0
      return null
    }
    consecutiveLocalRecoveries++
    val cooldownElapsed = nowEpochMs - lastSwitchEpochMs >= switchCooldownMs
    if (consecutiveLocalRecoveries >= localRecoveryThreshold && cooldownElapsed) {
      currentEndpoint = ActiveEndpoint.LOCAL
      consecutiveLocalRecoveries = 0
      consecutiveFailures = 0
      lastSwitchEpochMs = nowEpochMs
      return FailoverDecision(
        nextEndpoint = ActiveEndpoint.LOCAL,
        shouldSwitch = true,
        reason = "Local HA stable again; returning from external endpoint",
        retryDelayMs = 0L,
      )
    }
    return null
  }

  fun forceSwitchToAlternate(config: PanelConfig, nowEpochMs: Long): ActiveEndpoint {
    if (!canSwitchToAlternate(config)) return currentEndpoint
    val next =
      if (currentEndpoint == ActiveEndpoint.LOCAL) {
        ActiveEndpoint.EXTERNAL
      } else {
        ActiveEndpoint.LOCAL
      }
    currentEndpoint = next
    consecutiveFailures = 0
    consecutiveLocalRecoveries = 0
    lastSwitchEpochMs = nowEpochMs
    return next
  }

  fun reset() {
    consecutiveFailures = 0
    consecutiveLocalRecoveries = 0
    totalReconnectAttempts = 0
    lastSwitchEpochMs = 0L
  }

  companion object {
    fun computeBackoffMs(attempt: Int): Long {
      val clamped = attempt.coerceIn(1, 5)
      val base = 3_000L * (1L shl (clamped - 1))
      return base.coerceAtMost(45_000L)
    }
  }
}
