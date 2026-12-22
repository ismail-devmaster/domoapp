package com.example

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.model.ConnectionPreference
import com.example.model.OrientationMode
import com.example.model.PanelConfig
import com.example.security.CipherProvider
import com.example.security.PinHasher
import com.example.security.SecureConfigStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DomoluxSecurityRobolectricTest {

  private class ReversibleTestCipher : CipherProvider {
    override fun encrypt(plaintext: String): String =
      if (plaintext.isEmpty()) ""
      else "ENC:" + Base64.encodeToString(plaintext.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

    override fun decrypt(ciphertext: String): String? =
      if (ciphertext.isEmpty()) ""
      else if (!ciphertext.startsWith("ENC:")) null
      else String(Base64.decode(ciphertext.removePrefix("ENC:"), Base64.NO_WRAP), Charsets.UTF_8)
  }

  @Test
  fun `app name matches Domolux Smart Panel`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Domolux Smart Panel", context.getString(R.string.app_name))
  }

  @Test
  fun `PinHasher produces salted hashes and validates correctly`() {
    val hash1 = PinHasher.hash("4829")
    val hash2 = PinHasher.hash("4829")
    assertNotEquals(hash1.saltBase64, hash2.saltBase64)
    assertNotEquals(hash1.hashBase64, hash2.hashBase64)
    assertTrue(PinHasher.verify("4829", hash1))
    assertFalse(PinHasher.verify("1234", hash1))
    assertFalse(PinHasher.isValidPinFormat("12"))
    assertFalse(PinHasher.isValidPinFormat("abcd"))
    assertTrue(PinHasher.isValidPinFormat("12345678"))
  }

  @Test
  fun `SecureConfigStore encrypts sensitive values in SharedPreferences`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = SecureConfigStore(context, cipher = ReversibleTestCipher())
    store.resetAll()

    val secretToken = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.test_token_value"
    val localUrl = "http://192.168.1.55:8123"
    store.savePin("90210")
    store.saveConfig(
      PanelConfig(
        isConfigured = true,
        localUrl = localUrl,
        externalUrl = "https://ha.domolux.example",
        frontendPath = "/local/domolux/index.html",
        connectionPreference = ConnectionPreference.LOCAL_FIRST,
        accessToken = secretToken,
        keepScreenAwake = true,
        brightnessPercent = 70,
        autoDimMinutes = 5,
        orientationMode = OrientationMode.LANDSCAPE,
        launchOnBoot = true,
        lockTaskEnabled = false,
      )
    )

    // Verify raw SharedPreferences file does NOT store plaintext token or URL
    val rawPrefs = context.getSharedPreferences("domolux_secure_prefs", Context.MODE_PRIVATE)
    val allValues = rawPrefs.all.values.joinToString(" ")
    assertFalse(allValues.contains(secretToken))
    assertFalse(allValues.contains(localUrl))
    assertFalse(allValues.contains("90210"))

    // Verify decryption round-trip succeeds
    val reloaded = SecureConfigStore(context, cipher = ReversibleTestCipher())
    assertTrue(reloaded.verifyPin("90210"))
    assertFalse(reloaded.verifyPin("00000"))
    assertEquals(secretToken, reloaded.config.value.accessToken)
    assertEquals(localUrl, reloaded.config.value.localUrl)
    assertEquals(70, reloaded.config.value.brightnessPercent)
    assertEquals(5, reloaded.config.value.autoDimMinutes)
    assertTrue(reloaded.config.value.launchOnBoot)

    reloaded.clearAccessToken()
    assertEquals("", reloaded.config.value.accessToken)
  }

  @Test
  fun `PanelViewModel instantiates cleanly via AndroidViewModelFactory`() {
    val app = ApplicationProvider.getApplicationContext<DomoluxApp>()
    val vm =
      androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.getInstance(app)
        .create(com.example.ui.PanelViewModel::class.java)
    assertEquals("System WebView", vm.diagnostics.value.webViewVersion)
    assertEquals("", vm.diagnostics.value.lastSwitchReason)
    assertEquals(com.example.model.PanelScreenState.Onboarding, vm.screenState.value)
  }

  @Test
  fun `onWebPageFinished never overwrites Offline or AuthError states`() {
    val app = ApplicationProvider.getApplicationContext<DomoluxApp>()
    app.configStore.resetAll()
    val vm =
      androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.getInstance(app)
        .create(com.example.ui.PanelViewModel::class.java)

    vm.onWebMainFrameError(-2, "ERR_NAME_NOT_RESOLVED")
    assertTrue(vm.screenState.value is com.example.model.PanelScreenState.Offline)
    vm.onWebPageFinished("https://example.com/local/domolux/index.html")
    assertTrue(vm.screenState.value is com.example.model.PanelScreenState.Offline)

    vm.onWebAuthFailure(401, "Unauthorized")
    assertTrue(vm.screenState.value is com.example.model.PanelScreenState.AuthError)
    vm.onWebPageFinished("about:blank")
    assertTrue(vm.screenState.value is com.example.model.PanelScreenState.AuthError)
    vm.onWebPageFinished("https://example.com/local/domolux/index.html")
    assertTrue(vm.screenState.value is com.example.model.PanelScreenState.AuthError)
  }
}
