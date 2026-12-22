package com.example.security

import android.content.Context
import android.content.SharedPreferences
import com.example.model.ConnectionPreference
import com.example.model.OrientationMode
import com.example.model.PanelConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Encrypted configuration repository backed by Android Keystore AES-256-GCM.
 *
 * All sensitive values (endpoints, access token, PIN salt/hash) are encrypted at rest inside
 * private MODE_PRIVATE preferences that are excluded from Android cloud backup & device transfer.
 * No sensitive values are ever written to logs.
 */
class SecureConfigStore(
  context: Context,
  private val cipher: CipherProvider = AndroidKeystoreCipherProvider(),
) {

  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _config = MutableStateFlow(loadConfig())
  val config: StateFlow<PanelConfig> = _config.asStateFlow()

  fun hasPin(): Boolean =
    !prefs.getString(KEY_PIN_SALT, null).isNullOrEmpty() &&
      !prefs.getString(KEY_PIN_HASH, null).isNullOrEmpty()

  fun savePin(pin: String) {
    val hashed = PinHasher.hash(pin)
    prefs
      .edit()
      .putString(KEY_PIN_SALT, cipher.encrypt(hashed.saltBase64))
      .putString(KEY_PIN_HASH, cipher.encrypt(hashed.hashBase64))
      .apply()
  }

  fun verifyPin(pin: String): Boolean {
    val saltEnc = prefs.getString(KEY_PIN_SALT, null) ?: return false
    val hashEnc = prefs.getString(KEY_PIN_HASH, null) ?: return false
    val salt = cipher.decrypt(saltEnc) ?: return false
    val hash = cipher.decrypt(hashEnc) ?: return false
    return PinHasher.verify(pin, PinHasher.HashedPin(saltBase64 = salt, hashBase64 = hash))
  }

  fun saveConfig(newConfig: PanelConfig) {
    val editor =
      prefs
        .edit()
        .putBoolean(KEY_CONFIGURED, newConfig.isConfigured)
        .putString(KEY_LOCAL_URL, cipher.encrypt(newConfig.localUrl))
        .putString(KEY_EXTERNAL_URL, cipher.encrypt(newConfig.externalUrl))
        .putString(KEY_FRONTEND_PATH, newConfig.frontendPath)
        .putString(KEY_CONNECTION_PREF, newConfig.connectionPreference.name)
        .putBoolean(KEY_KEEP_AWAKE, newConfig.keepScreenAwake)
        .putInt(KEY_BRIGHTNESS, newConfig.brightnessPercent.coerceIn(10, 100))
        .putInt(KEY_AUTO_DIM_MIN, newConfig.autoDimMinutes.coerceAtLeast(0))
        .putString(KEY_ORIENTATION, newConfig.orientationMode.name)
        .putBoolean(KEY_LAUNCH_ON_BOOT, newConfig.launchOnBoot)
        .putBoolean(KEY_LOCK_TASK, newConfig.lockTaskEnabled)

    if (newConfig.accessToken.isNotEmpty()) {
      editor.putString(KEY_ACCESS_TOKEN, cipher.encrypt(newConfig.accessToken))
    } else {
      editor.remove(KEY_ACCESS_TOKEN)
    }

    editor.apply()
    _config.value = newConfig
  }

  fun clearAccessToken() {
    prefs.edit().remove(KEY_ACCESS_TOKEN).apply()
    _config.value = _config.value.copy(accessToken = "")
  }

  fun resetAll() {
    prefs.edit().clear().apply()
    _config.value = PanelConfig()
  }

  private fun loadConfig(): PanelConfig {
    val configured = prefs.getBoolean(KEY_CONFIGURED, false)
    val localUrl = prefs.getString(KEY_LOCAL_URL, null)?.let { cipher.decrypt(it) }.orEmpty()
    val externalUrl = prefs.getString(KEY_EXTERNAL_URL, null)?.let { cipher.decrypt(it) }.orEmpty()
    val accessToken = prefs.getString(KEY_ACCESS_TOKEN, null)?.let { cipher.decrypt(it) }.orEmpty()
    val frontendPath =
      prefs.getString(KEY_FRONTEND_PATH, PanelConfig.DEFAULT_FRONTEND_PATH)
        ?: PanelConfig.DEFAULT_FRONTEND_PATH
    val prefName =
      prefs.getString(KEY_CONNECTION_PREF, ConnectionPreference.LOCAL_FIRST.name)
        ?: ConnectionPreference.LOCAL_FIRST.name
    val connectionPreference =
      runCatching { ConnectionPreference.valueOf(prefName) }
        .getOrDefault(ConnectionPreference.LOCAL_FIRST)
    val orientationName =
      prefs.getString(KEY_ORIENTATION, OrientationMode.LANDSCAPE.name)
        ?: OrientationMode.LANDSCAPE.name
    val orientationMode =
      runCatching { OrientationMode.valueOf(orientationName) }
        .getOrDefault(OrientationMode.LANDSCAPE)

    return PanelConfig(
      isConfigured = configured && (localUrl.isNotEmpty() || externalUrl.isNotEmpty()),
      localUrl = localUrl,
      externalUrl = externalUrl,
      frontendPath = frontendPath,
      connectionPreference = connectionPreference,
      accessToken = accessToken,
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
    private const val KEY_LOCAL_URL = "enc_local_url"
    private const val KEY_EXTERNAL_URL = "enc_external_url"
    private const val KEY_FRONTEND_PATH = "frontend_path"
    private const val KEY_CONNECTION_PREF = "connection_pref"
    private const val KEY_ACCESS_TOKEN = "enc_access_token"
    private const val KEY_PIN_SALT = "enc_pin_salt"
    private const val KEY_PIN_HASH = "enc_pin_hash"
    private const val KEY_KEEP_AWAKE = "keep_awake"
    private const val KEY_BRIGHTNESS = "brightness_pct"
    private const val KEY_AUTO_DIM_MIN = "auto_dim_min"
    private const val KEY_ORIENTATION = "orientation_mode"
    private const val KEY_LAUNCH_ON_BOOT = "launch_on_boot"
    private const val KEY_LOCK_TASK = "lock_task"
  }
}
