package com.example

import com.example.model.ActiveEndpoint
import com.example.model.ConnectionPreference
import com.example.model.PanelConfig
import com.example.network.EndpointFailoverManager
import com.example.security.UrlSecurityValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomoluxCoreUnitTest {

  @Test
  fun `validateBaseUrl allows private LAN HTTP for local endpoint`() {
    val result =
      UrlSecurityValidator.validateBaseUrl("http://192.168.1.50:8123/", allowPrivateHttp = true)
    assertTrue(result is UrlSecurityValidator.ValidationResult.Valid)
    val valid = result as UrlSecurityValidator.ValidationResult.Valid
    assertEquals("http://192.168.1.50:8123", valid.normalizedUrl)
  }

  @Test
  fun `validateBaseUrl rejects public HTTP even for local endpoint`() {
    val result =
      UrlSecurityValidator.validateBaseUrl("http://home.example.com", allowPrivateHttp = true)
    assertTrue(result is UrlSecurityValidator.ValidationResult.Invalid)
  }

  @Test
  fun `validateBaseUrl rejects HTTP for external endpoint`() {
    val result =
      UrlSecurityValidator.validateBaseUrl("http://192.168.1.50:8123", allowPrivateHttp = false)
    assertTrue(result is UrlSecurityValidator.ValidationResult.Invalid)
  }

  @Test
  fun `validateBaseUrl accepts HTTPS external Cloudflare tunnel`() {
    val result =
      UrlSecurityValidator.validateBaseUrl(
        "https://ha.domolux-home.example",
        allowPrivateHttp = false,
      )
    assertTrue(result is UrlSecurityValidator.ValidationResult.Valid)
  }

  @Test
  fun `validateBaseUrl rejects metadata IP and embedded credentials`() {
    assertTrue(
      UrlSecurityValidator.validateBaseUrl("http://169.254.169.254", allowPrivateHttp = true)
        is UrlSecurityValidator.ValidationResult.Invalid
    )
    assertTrue(
      UrlSecurityValidator.validateBaseUrl("https://user:pass@ha.example.com", false)
        is UrlSecurityValidator.ValidationResult.Invalid
    )
  }

  @Test
  fun `sanitizeFrontendPath prevents traversal and external schemes`() {
    assertNull(UrlSecurityValidator.sanitizeFrontendPath("/local/../secrets.yaml"))
    assertNull(UrlSecurityValidator.sanitizeFrontendPath("https://evil.example/index.html"))
    assertNull(UrlSecurityValidator.sanitizeFrontendPath("//evil.example/x"))
    assertEquals(
      "/local/domolux/index.html",
      UrlSecurityValidator.sanitizeFrontendPath("local/domolux/index.html"),
    )
  }

  @Test
  fun `isRequestPermitted enforces exact configured origin and cleartext policy`() {
    val local = "http://192.168.1.50:8123"
    val external = "https://ha.example.com"

    assertTrue(
      UrlSecurityValidator.isRequestPermitted(
        "http://192.168.1.50:8123/local/domolux/index.html",
        local,
        external,
      )
    )
    assertTrue(
      UrlSecurityValidator.isRequestPermitted(
        "https://ha.example.com/api/websocket",
        local,
        external,
      )
    )
    assertFalse(
      UrlSecurityValidator.isRequestPermitted(
        "http://ha.example.com/local/domolux/index.html",
        local,
        external,
      )
    )
    assertFalse(
      UrlSecurityValidator.isRequestPermitted(
        "https://untrusted.example.com/phish",
        local,
        external,
      )
    )
    assertFalse(
      UrlSecurityValidator.isRequestPermitted(
        "http://192.168.1.50:9999/other",
        local,
        external,
      )
    )
  }

  @Test
  fun `failover switches local to external only after threshold and respects cooldown`() {
    val manager =
      EndpointFailoverManager(
        failureThreshold = 2,
        localRecoveryThreshold = 2,
        switchCooldownMs = 30_000L,
      )
    val config =
      PanelConfig(
        isConfigured = true,
        localUrl = "http://192.168.1.50:8123",
        externalUrl = "https://ha.example.com",
        connectionPreference = ConnectionPreference.LOCAL_FIRST,
      )

    assertEquals(ActiveEndpoint.LOCAL, manager.selectInitialEndpoint(config))

    val firstFail = manager.onConnectionFailure(config, nowEpochMs = 1_000L)
    assertFalse(firstFail.shouldSwitch)
    assertEquals(ActiveEndpoint.LOCAL, firstFail.nextEndpoint)

    val secondFail = manager.onConnectionFailure(config, nowEpochMs = 5_000L)
    assertTrue(secondFail.shouldSwitch)
    assertEquals(ActiveEndpoint.EXTERNAL, secondFail.nextEndpoint)

    // Probe success before cooldown expires should NOT flap back
    val tooSoon1 = manager.onBackgroundLocalProbeResult(config, true, nowEpochMs = 10_000L)
    val tooSoon2 = manager.onBackgroundLocalProbeResult(config, true, nowEpochMs = 15_000L)
    assertNull(tooSoon1)
    assertNull(tooSoon2)

    // Once cooldown expires and consecutive local probes succeed, return safely to local
    val returned = manager.onBackgroundLocalProbeResult(config, true, nowEpochMs = 40_000L)
    assertNotNull(returned)
    assertTrue(returned!!.shouldSwitch)
    assertEquals(ActiveEndpoint.LOCAL, returned.nextEndpoint)
  }

  @Test
  fun `exponential backoff is bounded`() {
    assertEquals(3_000L, EndpointFailoverManager.computeBackoffMs(1))
    assertEquals(6_000L, EndpointFailoverManager.computeBackoffMs(2))
    assertEquals(12_000L, EndpointFailoverManager.computeBackoffMs(3))
    assertEquals(24_000L, EndpointFailoverManager.computeBackoffMs(4))
    assertEquals(45_000L, EndpointFailoverManager.computeBackoffMs(5))
    assertEquals(45_000L, EndpointFailoverManager.computeBackoffMs(20))
  }
}
