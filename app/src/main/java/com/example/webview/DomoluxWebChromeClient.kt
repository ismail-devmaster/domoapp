package com.example.webview

import android.webkit.ConsoleMessage
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebView

/**
 * Minimal hardened WebChromeClient:
 * - Tracks load progress for the native initial loading indicator.
 * - Blocks arbitrary popup windows / multi-window browsing.
 * - Prevents unexpected blocking alert/confirm/prompt dialogs from freezing wall panels.
 */
class DomoluxWebChromeClient(
  private val onProgressChangedCallback: (Int) -> Unit,
  private val onConsoleWarning: (String) -> Unit = {},
) : WebChromeClient() {

  override fun onProgressChanged(view: WebView?, newProgress: Int) {
    onProgressChangedCallback(newProgress.coerceIn(0, 100))
  }

  override fun onCreateWindow(
    view: WebView?,
    isDialog: Boolean,
    isUserGesture: Boolean,
    resultMsg: android.os.Message?,
  ): Boolean {
    // Disallow opening new browser tabs/windows in dedicated Smart Panel kiosk mode.
    return false
  }

  override fun onJsAlert(
    view: WebView?,
    url: String?,
    message: String?,
    result: JsResult,
  ): Boolean {
    result.cancel()
    return true
  }

  override fun onJsConfirm(
    view: WebView?,
    url: String?,
    message: String?,
    result: JsResult,
  ): Boolean {
    result.cancel()
    return true
  }

  override fun onJsPrompt(
    view: WebView?,
    url: String?,
    message: String?,
    defaultValue: String?,
    result: JsPromptResult,
  ): Boolean {
    result.cancel()
    return true
  }

  override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
    if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
      // Never forward long payloads that could accidentally contain tokens
      val sanitized = consoleMessage.message()?.take(120) ?: "JS error"
      onConsoleWarning(sanitized)
    }
    return true
  }
}
