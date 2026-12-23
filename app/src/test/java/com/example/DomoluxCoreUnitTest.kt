package com.example

import com.example.security.UrlSecurityValidator
import com.example.ui.PanelViewModel
import com.example.webview.DomoluxWebViewController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomoluxCoreUnitTest {

  @Test
  fun `validatePanelUrl always appends fixed domolux html path`() {
    val local = UrlSecurityValidator.validatePanelUrl("http://192.168.1.50:8123/")
    assertTrue(local is UrlSecurityValidator.ValidationResult.Valid)
    local as UrlSecurityValidator.ValidationResult.Valid
    assertEquals("http://192.168.1.50:8123", local.normalizedBaseUrl)
    assertEquals(
      "http://192.168.1.50:8123/local/domolux/domolux.html",
      local.dashboardUrl,
    )

    val withOldPath =
      UrlSecurityValidator.validatePanelUrl("https://ha.domolux-home.example/other/page.html")
    assertTrue(withOldPath is UrlSecurityValidator.ValidationResult.Valid)
    withOldPath as UrlSecurityValidator.ValidationResult.Valid
    assertEquals("https://ha.domolux-home.example", withOldPath.normalizedBaseUrl)
    assertEquals(
      "https://ha.domolux-home.example/local/domolux/domolux.html",
      withOldPath.dashboardUrl,
    )
  }

  @Test
  fun `validatePanelUrl allows mDNS local HTTP`() {
    val result = UrlSecurityValidator.validatePanelUrl("http://homeassistant.local:8123")
    assertTrue(result is UrlSecurityValidator.ValidationResult.Valid)
    assertEquals(
      "http://homeassistant.local:8123/local/domolux/domolux.html",
      (result as UrlSecurityValidator.ValidationResult.Valid).dashboardUrl,
    )
  }

  @Test
  fun `validatePanelUrl rejects public HTTP`() {
    val result = UrlSecurityValidator.validatePanelUrl("http://home.example.com")
    assertTrue(result is UrlSecurityValidator.ValidationResult.Invalid)
  }

  @Test
  fun `validatePanelUrl rejects metadata IP and embedded credentials`() {
    assertTrue(
      UrlSecurityValidator.validatePanelUrl("http://169.254.169.254")
        is UrlSecurityValidator.ValidationResult.Invalid
    )
    assertTrue(
      UrlSecurityValidator.validatePanelUrl("https://user:pass@ha.example.com")
        is UrlSecurityValidator.ValidationResult.Invalid
    )
  }

  @Test
  fun `isRequestPermitted enforces exact configured origin and cleartext policy`() {
    val baseUrl = "http://192.168.1.50:8123"

    assertTrue(
      UrlSecurityValidator.isRequestPermitted(
        "http://192.168.1.50:8123/local/domolux/domolux.html",
        baseUrl,
      )
    )
    assertFalse(
      UrlSecurityValidator.isRequestPermitted("http://untrusted.example.com/evil", baseUrl)
    )
    assertFalse(
      UrlSecurityValidator.isRequestPermitted("https://untrusted.example.com/phish", baseUrl)
    )
    assertFalse(
      UrlSecurityValidator.isRequestPermitted("http://192.168.1.50:9999/other", baseUrl)
    )
  }

  @Test
  fun `offline auto retry interval is 10 seconds`() {
    assertEquals(10, PanelViewModel.AUTO_RETRY_INTERVAL_SECONDS)
    assertEquals(10_000L, PanelViewModel.AUTO_RETRY_INTERVAL_MS)
  }

  @Test
  fun `appendCacheBuster adds timestamp cleanly with query and fragment`() {
    val plain = "http://192.168.1.50:8123/local/domolux/domolux.html"
    assertEquals(
      "http://192.168.1.50:8123/local/domolux/domolux.html?_domolux_ts=12345",
      DomoluxWebViewController.appendCacheBuster(plain, 12345L),
    )

    val withQueryAndFragment = "https://ha.example.com/local/domolux/domolux.html?v=1#home"
    assertEquals(
      "https://ha.example.com/local/domolux/domolux.html?v=1&_domolux_ts=99#home",
      DomoluxWebViewController.appendCacheBuster(withQueryAndFragment, 99L),
    )
  }
}
