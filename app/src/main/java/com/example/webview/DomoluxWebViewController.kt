package com.example.webview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import com.example.BuildConfig
import com.example.model.PanelConfig
import com.example.security.UrlSecurityValidator
import org.json.JSONObject

/**
 * Owns the single long-lived, hardware-accelerated WebView instance for Domolux Smart Panel.
 *
 * Performance & reliability design:
 * - Instantiated once per Activity lifecycle and preserved across pause/resume & rotation.
 * - Uses hardware layer rendering with overscroll disabled and fixed 100% text zoom.
 * - Hardens file/content/mixed-content access and disables WebView debugging in release builds.
 * - Injects lightweight kiosk touch CSS (preserving form input selection) and optional
 *   origin-verified auth event delivery without exposing secrets via a global JS interface.
 */
class DomoluxWebViewController(
  private val context: Context,
  private val configProvider: () -> PanelConfig,
  private val onProgressChanged: (Int) -> Unit,
  private val onPageStarted: (String) -> Unit,
  private val onPageFinished: (String) -> Unit,
  private val onMainFrameError: (Int, String) -> Unit,
  private val onAuthFailure: (Int, String) -> Unit,
  private val onBlockedNavigation: (String) -> Unit,
  private val onRendererGone: (Boolean) -> Unit,
  private val onRequestAdminSettings: () -> Unit,
  private val onJsConnectionState: (String) -> Unit,
) {

  private var webView: WebView? = null
  private var lastLoadedUrl: String? = null

  fun getOrCreateWebView(): WebView {
    webView?.let { return it }

    WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)

    val view =
      WebView(context).apply {
        layoutParams =
          ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )
        setBackgroundColor(Color.parseColor("#0B101A"))
        overScrollMode = View.OVER_SCROLL_NEVER
        isHorizontalScrollBarEnabled = false
        isVerticalScrollBarEnabled = false
        isLongClickable = false
        setOnLongClickListener { true }
        isFocusable = true
        isFocusableInTouchMode = true
        // Do NOT call setLayerType(View.LAYER_TYPE_HARDWARE, null) on WebView inside Compose
        // AndroidView: Chromium manages its own GPU compositor, and forcing an extra offscreen
        // Android hardware layer causes blank/black WebView frames on many devices and emulators.
        configureSettings(settings)
        addJavascriptInterface(
          DomoluxJsBridge(
            onRequestAdminSettings = onRequestAdminSettings,
            onReportAuthError = { reason -> onAuthFailure(401, reason) },
            onConnectionStateChanged = onJsConnectionState,
          ),
          BRIDGE_NAME,
        )
        webChromeClient =
          DomoluxWebChromeClient(
            onProgressChangedCallback = onProgressChanged,
          )
        webViewClient =
          DomoluxWebViewClient(
            configProvider = configProvider,
            onPageStartedCallback = onPageStarted,
            onPageFinishedCallback = { url ->
              if (url != "about:blank") {
                injectKioskErgonomicsCss(this)
                deliverScopedAuthIfConfigured(this, url)
              }
              onPageFinished(url)
            },
            onMainFrameError = onMainFrameError,
            onAuthFailure = onAuthFailure,
            onBlockedNavigation = onBlockedNavigation,
            onRendererGone = onRendererGone,
          )
      }

    CookieManager.getInstance().apply {
      setAcceptCookie(true)
      setAcceptThirdPartyCookies(view, false)
    }

    webView = view
    return view
  }

  @SuppressLint("SetJavaScriptEnabled")
  @Suppress("DEPRECATION")
  private fun configureSettings(settings: WebSettings) {
    settings.apply {
      javaScriptEnabled = true
      domStorageEnabled = true
      databaseEnabled = true
      cacheMode = WebSettings.LOAD_DEFAULT

      // Responsive tablet viewport with zero accidental pinch zoom
      useWideViewPort = true
      loadWithOverviewMode = true
      setSupportZoom(false)
      builtInZoomControls = false
      displayZoomControls = false
      textZoom = 100

      // Smooth smart-home audio/media & popup hardening
      mediaPlaybackRequiresUserGesture = false
      javaScriptCanOpenWindowsAutomatically = false
      setSupportMultipleWindows(false)

      // Strict file/content/mixed-content hardening
      allowFileAccess = false
      allowContentAccess = false
      allowFileAccessFromFileURLs = false
      allowUniversalAccessFromFileURLs = false
      mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        safeBrowsingEnabled = true
      }

      // Remove default wv token noise only slightly; keep honest Android WebView UA
      userAgentString = "$userAgentString DomoluxSmartPanel/${BuildConfig.VERSION_NAME}"
    }
  }

  private fun injectKioskErgonomicsCss(view: WebView) {
    // Eliminates accidental text selection handles, tap callout flash, and pull-to-refresh glow
    // while keeping text selection intact inside interactive input fields.
    val script =
      """
      (function() {
        if (!document.getElementById('domolux-kiosk-style')) {
          var s = document.createElement('style');
          s.id = 'domolux-kiosk-style';
          s.textContent =
            'html, body { overscroll-behavior: none !important; -webkit-tap-highlight-color: transparent !important; -webkit-touch-callout: none !important; user-select: none !important; -webkit-user-select: none !important; }' +
            'input, textarea, select, [contenteditable="true"] { user-select: text !important; -webkit-user-select: text !important; }';
          (document.head || document.documentElement).appendChild(s);
        }
        try {
          var bodyBg = document.body ? window.getComputedStyle(document.body).backgroundColor : '';
          var htmlBg = window.getComputedStyle(document.documentElement).backgroundColor;
          var isTransparent = function(c) { return !c || c === 'transparent' || c === 'rgba(0, 0, 0, 0)'; };
          if (isTransparent(bodyBg) && isTransparent(htmlBg)) {
            document.documentElement.style.backgroundColor = '#ffffff';
          }
        } catch (e) {}
      })();
      """
        .trimIndent()
    view.evaluateJavascript(script, null)
  }

  private fun deliverScopedAuthIfConfigured(view: WebView, loadedUrl: String) {
    val config = configProvider()
    val token = config.accessToken
    if (token.isBlank()) return

    val allowed =
      UrlSecurityValidator.isRequestPermitted(
        candidateUrl = loadedUrl,
        configuredLocalUrl = config.localUrl,
        configuredExternalUrl = config.externalUrl,
      )
    if (!allowed) return

    val quotedToken = JSONObject.quote(token)
    val origin = UrlSecurityValidator.parseOrigin(loadedUrl)?.asOriginString() ?: return
    val quotedOrigin = JSONObject.quote(origin)
    // Deliver token strictly to verified main-frame configured HA origin via scoped event.
    // Never logs token values or attaches them to unrelated origins.
    val script =
      """
      (function() {
        if (window.location.origin !== $quotedOrigin) return;
        window.dispatchEvent(new CustomEvent('domolux:native-auth', {
          detail: { origin: $quotedOrigin, token: $quotedToken }
        }));
      })();
      """
        .trimIndent()
    view.evaluateJavascript(script, null)
  }

  fun loadUrlIfChanged(targetUrl: String, forceReload: Boolean = false) {
    val config = configProvider()
    if (
      !UrlSecurityValidator.isRequestPermitted(
        candidateUrl = targetUrl,
        configuredLocalUrl = config.localUrl,
        configuredExternalUrl = config.externalUrl,
      )
    ) {
      onBlockedNavigation(targetUrl)
      return
    }
    val view = getOrCreateWebView()
    if (!forceReload && lastLoadedUrl == targetUrl && !view.url.isNullOrEmpty()) {
      return
    }
    lastLoadedUrl = targetUrl
    view.loadUrl(targetUrl)
  }

  fun reload() {
    val current = lastLoadedUrl ?: webView?.url ?: return
    loadUrlIfChanged(current, forceReload = true)
  }

  fun onResume() {
    webView?.onResume()
    webView?.resumeTimers()
  }

  fun onPause() {
    webView?.onPause()
  }

  fun clearCache() {
    webView?.clearCache(true)
    webView?.clearHistory()
    WebStorage.getInstance().deleteAllData()
  }

  fun clearCookiesAndAuth() {
    CookieManager.getInstance().removeAllCookies(null)
    CookieManager.getInstance().flush()
    WebStorage.getInstance().deleteAllData()
  }

  private var cachedPackageVersion: String? = null

  fun webViewVersion(): String {
    cachedPackageVersion?.let { return it }
    if (webView == null) return "Not initialized"
    val version =
      runCatching {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WebView.getCurrentWebViewPackage()?.versionName ?: "Unknown"
          } else {
            "System WebView"
          }
        }
        .getOrDefault("Unknown")
    cachedPackageVersion = version
    return version
  }

  fun destroyAndReset() {
    val old = webView
    webView = null
    lastLoadedUrl = null
    old?.let { view ->
      (view.parent as? ViewGroup)?.removeView(view)
      view.stopLoading()
      view.removeJavascriptInterface(BRIDGE_NAME)
      view.loadUrl("about:blank")
      view.clearHistory()
      view.destroy()
    }
  }

  companion object {
    const val BRIDGE_NAME = "DomoluxPanel"
  }
}
