package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface CipherProvider {
  fun encrypt(plaintext: String): String
  fun decrypt(ciphertext: String): String?
}

/**
 * Hardware-backed AES-256-GCM encryption provider using the Android Keystore.
 * Every encrypted record uses a fresh random IV prepended to the ciphertext.
 */
class AndroidKeystoreCipherProvider : CipherProvider {

  companion object {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "domolux_smart_panel_master_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_LENGTH_BYTES = 12
    private const val GCM_TAG_LENGTH_BITS = 128
  }

  @Volatile private var cachedKey: SecretKey? = null

  private fun getOrCreateKey(): SecretKey {
    cachedKey?.let { return it }
    synchronized(this) {
      cachedKey?.let { return it }
      val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
      val existing = keyStore.getKey(KEY_ALIAS, null)
      if (existing is SecretKey) {
        cachedKey = existing
        return existing
      }

      val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
      val spec =
        KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
          )
          .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
          .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
          .setKeySize(256)
          .setRandomizedEncryptionRequired(true)
          .build()
      generator.init(spec)
      return generator.generateKey().also { cachedKey = it }
    }
  }

  override fun encrypt(plaintext: String): String {
    if (plaintext.isEmpty()) return ""
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
    val iv = cipher.iv
    val encrypted = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
    val combined = ByteArray(iv.size + encrypted.size)
    System.arraycopy(iv, 0, combined, 0, iv.size)
    System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
    return Base64.encodeToString(combined, Base64.NO_WRAP)
  }

  override fun decrypt(ciphertext: String): String? {
    if (ciphertext.isEmpty()) return ""
    return runCatching {
        val combined = Base64.decode(ciphertext, Base64.NO_WRAP)
        if (combined.size <= IV_LENGTH_BYTES) return null
        val iv = combined.copyOfRange(0, IV_LENGTH_BYTES)
        val payload = combined.copyOfRange(IV_LENGTH_BYTES, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
          Cipher.DECRYPT_MODE,
          getOrCreateKey(),
          GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv),
        )
        String(cipher.doFinal(payload), StandardCharsets.UTF_8)
      }
      .getOrNull()
  }
}
