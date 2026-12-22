package com.example.webview

import android.webkit.JavascriptInterface
import com.example.BuildConfig

/**
 * Narrowly scoped JavaScript bridge exposed as `window.DomoluxPanel`.
 * Exposes only non-sensitive panel metadata and safe settings/connection signals.
 */
class DomoluxJsBridge(
  private val onRequestSettings: () -> Unit,
  private val onConnectionStateChanged: (String) -> Unit,
) {

  @JavascriptInterface
  fun getPanelInfo(): String {
    return "{\"app\":\"Domolux Smart Panel\",\"version\":\"${BuildConfig.VERSION_NAME}\",\"platform\":\"android\"}"
  }

  @JavascriptInterface
  fun requestSettings() {
    onRequestSettings()
  }

  @JavascriptInterface
  fun notifyConnectionState(state: String?) {
    val safeState = (state ?: "unknown").take(40)
    onConnectionStateChanged(safeState)
  }
}
