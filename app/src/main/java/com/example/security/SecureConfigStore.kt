package com.example.security

import android.content.Context
import android.content.SharedPreferences
import com.example.model.OrientationMode
import com.example.model.PanelConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Encrypted configuration repository backed by Android Keystore AES-256-GCM.
 * Stores the Domolux Panel URL and kiosk/display preferences privately on-device
 * with Android backups and device transfer disabled.
 */
class SecureConfigStore(
  context: Context,
  private val cipher: CipherProvider = AndroidKeystoreCipherProvider(),
) {

  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _config = MutableStateFlow(loadConfig())
  val config: StateFlow<PanelConfig> = _config.asStateFlow()

  fun saveConfig(newConfig: PanelConfig) {
    prefs
      .edit()
      .putBoolean(KEY_CONFIGURED, newConfig.isConfigured)
      .putString(KEY_PANEL_URL, cipher.encrypt(newConfig.panelUrl))
      .putBoolean(KEY_KEEP_AWAKE, newConfig.keepScreenAwake)
      .putInt(KEY_BRIGHTNESS, newConfig.brightnessPercent.coerceIn(10, 100))
      .putInt(KEY_AUTO_DIM_MIN, newConfig.autoDimMinutes.coerceAtLeast(0))
      .putString(KEY_ORIENTATION, newConfig.orientationMode.name)
      .putBoolean(KEY_LAUNCH_ON_BOOT, newConfig.launchOnBoot)
      .putBoolean(KEY_LOCK_TASK, newConfig.lockTaskEnabled)
      // Remove any legacy keys from earlier versions
      .remove(LEGACY_KEY_LOCAL_URL)
      .remove(LEGACY_KEY_EXTERNAL_URL)
      .remove(LEGACY_KEY_FRONTEND_PATH)
      .remove(LEGACY_KEY_CONNECTION_PREF)
      .remove(LEGACY_KEY_ACCESS_TOKEN)
      .remove(LEGACY_KEY_PIN_SALT)
      .remove(LEGACY_KEY_PIN_HASH)
      .apply()
    _config.value = newConfig
  }

  fun resetAll() {
    prefs.edit().clear().apply()
    _config.value = PanelConfig()
  }

  private fun loadConfig(): PanelConfig {
    val configured = prefs.getBoolean(KEY_CONFIGURED, false)
    val panelUrl = prefs.getString(KEY_PANEL_URL, null)?.let { cipher.decrypt(it) }.orEmpty()
    val orientationName =
      prefs.getString(KEY_ORIENTATION, OrientationMode.LANDSCAPE.name)
        ?: OrientationMode.LANDSCAPE.name
    val orientationMode =
      runCatching { OrientationMode.valueOf(orientationName) }
        .getOrDefault(OrientationMode.LANDSCAPE)

    return PanelConfig(
      isConfigured = configured && panelUrl.isNotEmpty(),
      panelUrl = panelUrl,
      keepScreenAwake = prefs.getBoolean(KEY_KEEP_AWAKE, true),
      brightnessPercent = prefs.getInt(KEY_BRIGHTNESS, 85).coerceIn(10, 100),
      autoDimMinutes = prefs.getInt(KEY_AUTO_DIM_MIN, 0).coerceAtLeast(0),
      orientationMode = orientationMode,
      launchOnBoot = prefs.getBoolean(KEY_LAUNCH_ON_BOOT, false),
      lockTaskEnabled = prefs.getBoolean(KEY_LOCK_TASK, false),
    )
  }

  companion object {
    private const val PREFS_NAME = "domolux_secure_prefs"
    private const val KEY_CONFIGURED = "configured"
    private const val KEY_PANEL_URL = "enc_panel_url"
    private const val KEY_KEEP_AWAKE = "keep_awake"
    private const val KEY_BRIGHTNESS = "brightness_pct"
    private const val KEY_AUTO_DIM_MIN = "auto_dim_min"
    private const val KEY_ORIENTATION = "orientation_mode"
    private const val KEY_LAUNCH_ON_BOOT = "launch_on_boot"
    private const val KEY_LOCK_TASK = "lock_task"

    private const val LEGACY_KEY_LOCAL_URL = "enc_local_url"
    private const val LEGACY_KEY_EXTERNAL_URL = "enc_external_url"
    private const val LEGACY_KEY_FRONTEND_PATH = "frontend_path"
    private const val LEGACY_KEY_CONNECTION_PREF = "connection_pref"
    private const val LEGACY_KEY_ACCESS_TOKEN = "enc_access_token"
    private const val LEGACY_KEY_PIN_SALT = "enc_pin_salt"
    private const val LEGACY_KEY_PIN_HASH = "enc_pin_hash"
  }
}
