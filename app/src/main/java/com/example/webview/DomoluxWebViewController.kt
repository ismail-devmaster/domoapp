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

/**
 * Owns the single long-lived WebView instance for Domolux Smart Panel.
 * Home Assistant authentication and WebSocket connectivity live inside the hosted HTML page.
 */
class DomoluxWebViewController(
  private val context: Context,
  private val configProvider: () -> PanelConfig,
  private val onProgressChanged: (Int) -> Unit,
  private val onPageStarted: (String) -> Unit,
  private val onPageFinished: (String) -> Unit,
  private val onMainFrameError: (Int, String) -> Unit,
  private val onBlockedNavigation: (String) -> Unit,
  private val onRendererGone: (Boolean) -> Unit,
  private val onRequestSettings: () -> Unit,
  private val onJsConnectionState: (String) -> Unit,
) {

  private var webView: WebView? = null
  private var lastLoadedUrl: String? = null
  private var cachedPackageVersion: String? = null
  private var hasClearedCacheThisSession = false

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
        isNestedScrollingEnabled = false
        setScrollContainer(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
          setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
        }
        isFocusable = true
        isFocusableInTouchMode = true
        // Do NOT force View.LAYER_TYPE_HARDWARE on WebView inside Compose AndroidView.
        configureSettings(settings)
        addJavascriptInterface(
          DomoluxJsBridge(
            onRequestSettings = onRequestSettings,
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
              }
              onPageFinished(url)
            },
            onMainFrameError = onMainFrameError,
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
      cacheMode = WebSettings.LOAD_NO_CACHE

      useWideViewPort = true
      loadWithOverviewMode = true
      setSupportZoom(false)
      builtInZoomControls = false
      displayZoomControls = false
      textZoom = 100

      mediaPlaybackRequiresUserGesture = false
      javaScriptCanOpenWindowsAutomatically = false
      setSupportMultipleWindows(false)
      setNeedInitialFocus(false)
      setGeolocationEnabled(false)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        offscreenPreRaster = false
      }

      allowFileAccess = false
      allowContentAccess = false
      allowFileAccessFromFileURLs = false
      allowUniversalAccessFromFileURLs = false
      mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        safeBrowsingEnabled = true
      }

      userAgentString = "$userAgentString DomoluxSmartPanel/${BuildConfig.VERSION_NAME}"
    }
  }

  private fun injectKioskErgonomicsCss(view: WebView) {
    val script =
      "(function(){var r=document.documentElement;if(r.dataset.dxR)return;r.dataset.dxR='1';" +
        "var s=document.createElement('style');" +
        "s.textContent='html,body{overscroll-behavior:none!important;-webkit-tap-highlight-color:transparent!important;-webkit-touch-callout:none!important;user-select:none!important;-webkit-user-select:none!important}input,textarea,select,[contenteditable=true]{user-select:text!important;-webkit-user-select:text!important}';" +
        "(document.head||r).appendChild(s);" +
        "var b=document.body?getComputedStyle(document.body).backgroundColor:'';" +
        "var h=getComputedStyle(r).backgroundColor;" +
        "if((!b||b==='transparent'||b==='rgba(0, 0, 0, 0)')&&(!h||h==='transparent'||h==='rgba(0, 0, 0, 0)'))r.style.backgroundColor='#fff';})();"
    view.evaluateJavascript(script, null)
  }

  fun loadUrlIfChanged(targetUrl: String, forceReload: Boolean = false) {
    val config = configProvider()
    if (
      !UrlSecurityValidator.isRequestPermitted(
        candidateUrl = targetUrl,
        configuredPanelUrl = config.panelUrl,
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
    if (forceReload) {
      view.stopLoading()
    }
    // Clear HTTP cache on first session load and forced refreshes (keeps localStorage/cookies intact).
    if (forceReload || !hasClearedCacheThisSession) {
      view.clearCache(true)
      hasClearedCacheThisSession = true
    }
    val requestUrl = if (forceReload) appendCacheBuster(targetUrl) else targetUrl
    view.loadUrl(requestUrl, NO_CACHE_HEADERS)
  }

  fun onResume() {
    webView?.onResume()
    webView?.resumeTimers()
  }

  fun onPause() {
    webView?.pauseTimers()
    webView?.onPause()
  }

  /** Clears only HTTP disk/RAM cache — safe under memory pressure without wiping localStorage. */
  fun clearHttpCache() {
    webView?.clearCache(true)
  }

  fun clearCache() {
    webView?.clearCache(true)
    webView?.clearHistory()
    WebStorage.getInstance().deleteAllData()
  }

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
    hasClearedCacheThisSession = false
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

    internal val NO_CACHE_HEADERS: Map<String, String> =
      mapOf(
        "Cache-Control" to "no-cache, no-store, must-revalidate",
        "Pragma" to "no-cache",
        "Expires" to "0",
      )

    internal fun appendCacheBuster(
      url: String,
      timestamp: Long = System.currentTimeMillis(),
    ): String {
      val hashIndex = url.indexOf('#')
      val base = if (hashIndex >= 0) url.substring(0, hashIndex) else url
      val fragment = if (hashIndex >= 0) url.substring(hashIndex) else ""
      val separator = if (base.contains('?')) "&" else "?"
      return "${base}${separator}_domolux_ts=${timestamp}${fragment}"
    }
  }
}
