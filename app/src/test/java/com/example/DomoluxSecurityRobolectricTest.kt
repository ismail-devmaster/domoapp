package com.example

import android.content.Context
import android.util.Base64
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.model.OrientationMode
import com.example.model.PanelConfig
import com.example.model.PanelScreenState
import com.example.security.CipherProvider
import com.example.security.SecureConfigStore
import com.example.ui.PanelViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
  fun `SecureConfigStore encrypts panelUrl and removes legacy fields`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = SecureConfigStore(context, cipher = ReversibleTestCipher())
    store.resetAll()

    val panelUrl = "http://192.168.1.55:8123/local/domolux/index.html"
    store.saveConfig(
      PanelConfig(
        isConfigured = true,
        panelUrl = panelUrl,
        keepScreenAwake = true,
        brightnessPercent = 70,
        autoDimMinutes = 5,
        orientationMode = OrientationMode.LANDSCAPE,
        launchOnBoot = true,
        lockTaskEnabled = false,
      )
    )

    val rawPrefs = context.getSharedPreferences("domolux_secure_prefs", Context.MODE_PRIVATE)
    val allValues = rawPrefs.all.values.joinToString(" ")
    assertFalse(allValues.contains(panelUrl))
    assertFalse(rawPrefs.contains("enc_access_token"))
    assertFalse(rawPrefs.contains("enc_pin_hash"))

    val reloaded = SecureConfigStore(context, cipher = ReversibleTestCipher())
    assertEquals(panelUrl, reloaded.config.value.panelUrl)
    assertEquals(70, reloaded.config.value.brightnessPercent)
    assertEquals(5, reloaded.config.value.autoDimMinutes)
    assertTrue(reloaded.config.value.launchOnBoot)
  }

  @Test
  fun `PanelViewModel instantiates cleanly and protects Offline from onWebPageFinished`() {
    val app = ApplicationProvider.getApplicationContext<DomoluxApp>()
    app.configStore.resetAll()
    val vm = ViewModelProvider.AndroidViewModelFactory.getInstance(app).create(PanelViewModel::class.java)

    assertEquals("Not initialized", vm.diagnostics.value.webViewVersion)
    assertEquals(PanelScreenState.Onboarding, vm.screenState.value)

    vm.onWebMainFrameError(-2, "ERR_NAME_NOT_RESOLVED")
    assertTrue(vm.screenState.value is PanelScreenState.Offline)
    vm.onWebPageFinished("https://example.com/local/domolux/index.html")
    assertTrue(vm.screenState.value is PanelScreenState.Offline)
    vm.onWebPageFinished("about:blank")
    assertTrue(vm.screenState.value is PanelScreenState.Offline)
  }

  @Test
  fun `MainActivity registers as Android Home launcher`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val homeIntent =
      android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
        addCategory(android.content.Intent.CATEGORY_HOME)
        addCategory(android.content.Intent.CATEGORY_DEFAULT)
      }
    val matches = context.packageManager.queryIntentActivities(homeIntent, 0)
    assertTrue(matches.any { it.activityInfo.packageName == context.packageName })
  }
}
