package com.example.webview

import android.webkit.JavascriptInterface
import com.example.BuildConfig

/**
 * Narrowly scoped JavaScript bridge exposed as `window.DomoluxPanel`.
 *
 * Security boundaries:
 * - Exposes ZERO filesystem, shell, preference, or unrestricted Android APIs.
 * - Exposes ZERO stored credentials or access tokens.
 * - Only allows the hosted Domolux frontend to read basic panel metadata and signal
 *   non-sensitive lifecycle/auth/UI events back to the native shell.
 */
class DomoluxJsBridge(
  private val onRequestAdminSettings: () -> Unit,
  private val onReportAuthError: (String) -> Unit,
  private val onConnectionStateChanged: (String) -> Unit,
) {

  @JavascriptInterface
  fun getPanelInfo(): String {
    return "{\"app\":\"Domolux Smart Panel\",\"version\":\"${BuildConfig.VERSION_NAME}\",\"platform\":\"android\"}"
  }

  @JavascriptInterface
  fun requestAdminSettings() {
    onRequestAdminSettings()
  }

  @JavascriptInterface
  fun reportAuthError(reason: String?) {
    val safeReason = (reason ?: "Session rejected").take(140)
    onReportAuthError(safeReason)
  }

  @JavascriptInterface
  fun notifyConnectionState(state: String?) {
    val safeState = (state ?: "unknown").take(40)
    onConnectionStateChanged(safeState)
  }
}
