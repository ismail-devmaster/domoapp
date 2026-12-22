package com.example.webview

import android.net.http.SslError
import android.os.Build
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.PanelConfig
import com.example.security.UrlSecurityValidator
import java.io.ByteArrayInputStream

/**
 * Security-hardened WebViewClient for Domolux Smart Panel:
 * - Restricts top-level navigation strictly to the configured Domolux panel origin.
 * - Blocks all cleartext HTTP traffic except to the configured private-LAN/mDNS origin.
 * - Strictly rejects all TLS/SSL certificate errors (never calls handler.proceed()).
 * - Tracks per-navigation main-frame errors so onPageFinished never hides an Offline error screen.
 * - Intercepts renderer process crashes cleanly without killing the Activity.
 */
class DomoluxWebViewClient(
  private val configProvider: () -> PanelConfig,
  private val onPageStartedCallback: (String) -> Unit,
  private val onPageFinishedCallback: (String) -> Unit,
  private val onMainFrameError: (errorCode: Int, description: String) -> Unit,
  private val onBlockedNavigation: (String) -> Unit,
  private val onRendererGone: (didCrash: Boolean) -> Unit,
) : WebViewClient() {

  private var hasMainFrameErrorForCurrentLoad = false

  override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
    val url = request.url?.toString() ?: return true
    val config = configProvider()
    val allowed =
      UrlSecurityValidator.isRequestPermitted(
        candidateUrl = url,
        configuredPanelUrl = config.panelUrl,
      )
    if (!allowed) {
      onBlockedNavigation(url)
      if (request.isForMainFrame) {
        hasMainFrameErrorForCurrentLoad = true
        val blockedHost = request.url?.host ?: "external host"
        onMainFrameError(403, "Redirect blocked to untrusted host ($blockedHost)")
      }
      return true
    }
    return false
  }

  override fun shouldInterceptRequest(
    view: WebView,
    request: WebResourceRequest,
  ): WebResourceResponse? {
    val uri = request.url ?: return super.shouldInterceptRequest(view, request)
    val scheme = uri.scheme?.lowercase() ?: return blockedResponse()

    if (scheme == "file" || scheme == "content" || scheme == "javascript") {
      return blockedResponse()
    }

    if (scheme == "http") {
      val config = configProvider()
      if (
        !UrlSecurityValidator.isRequestPermitted(
          candidateUrl = uri.toString(),
          configuredPanelUrl = config.panelUrl,
        )
      ) {
        return blockedResponse()
      }
    }

    return super.shouldInterceptRequest(view, request)
  }

  override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
    super.onPageStarted(view, url, favicon)
    hasMainFrameErrorForCurrentLoad = false
    if (!url.isNullOrEmpty()) {
      onPageStartedCallback(url)
    }
  }

  override fun onPageFinished(view: WebView, url: String?) {
    super.onPageFinished(view, url)
    if (url.isNullOrEmpty() || url == "about:blank") return
    if (hasMainFrameErrorForCurrentLoad) return
    onPageFinishedCallback(url)
  }

  override fun onReceivedSslError(
    view: WebView,
    handler: SslErrorHandler,
    error: SslError,
  ) {
    // STRICT SECURITY: Never bypass SSL certificate verification.
    handler.cancel()
    hasMainFrameErrorForCurrentLoad = true
    onMainFrameError(error.primaryError, "TLS certificate verification failed")
  }

  override fun onReceivedError(
    view: WebView,
    request: WebResourceRequest,
    error: WebResourceError,
  ) {
    super.onReceivedError(view, request, error)
    if (request.isForMainFrame) {
      hasMainFrameErrorForCurrentLoad = true
      val desc = error.description?.toString()?.take(140) ?: "Connection failed"
      onMainFrameError(error.errorCode, desc)
    }
  }

  override fun onReceivedHttpError(
    view: WebView,
    request: WebResourceRequest,
    errorResponse: WebResourceResponse,
  ) {
    super.onReceivedHttpError(view, request, errorResponse)
    if (!request.isForMainFrame) return
    val status = errorResponse.statusCode
    if (status >= 400) {
      hasMainFrameErrorForCurrentLoad = true
      val msg =
        when (status) {
          404 -> "Domolux page not found at configured URL (HTTP 404)"
          else -> "Server returned HTTP $status"
        }
      onMainFrameError(status, msg)
    }
  }

  override fun onRenderProcessGone(
    view: WebView,
    detail: RenderProcessGoneDetail,
  ): Boolean {
    val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) detail.didCrash() else true
    onRendererGone(didCrash)
    return true
  }

  private fun blockedResponse(): WebResourceResponse =
    WebResourceResponse(
      "text/plain",
      "UTF-8",
      403,
      "Forbidden",
      emptyMap(),
      ByteArrayInputStream(ByteArray(0)),
    )
}
