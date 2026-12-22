package com.example.security

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Hashes and verifies the installer administrator PIN using PBKDF2-HMAC-SHA256
 * with a random per-device 16-byte salt and constant-time comparison.
 */
object PinHasher {

  private const val ALGORITHM = "PBKDF2WithHmacSHA256"
  private const val ITERATIONS = 120_000
  private const val KEY_LENGTH_BITS = 256
  private const val SALT_BYTES = 16
  private val PIN_REGEX = Regex("^\\d{4,8}$")

  data class HashedPin(val saltBase64: String, val hashBase64: String)

  fun isValidPinFormat(pin: String): Boolean = PIN_REGEX.matches(pin)

  fun hash(pin: String): HashedPin {
    require(isValidPinFormat(pin)) { "PIN must be 4 to 8 digits" }
    val salt = ByteArray(SALT_BYTES)
    SecureRandom().nextBytes(salt)
    val hashBytes = derive(pin, salt)
    return HashedPin(
      saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
      hashBase64 = Base64.encodeToString(hashBytes, Base64.NO_WRAP),
    )
  }

  fun verify(pin: String, stored: HashedPin): Boolean {
    if (!isValidPinFormat(pin)) return false
    return runCatching {
        val salt = Base64.decode(stored.saltBase64, Base64.NO_WRAP)
        val expected = Base64.decode(stored.hashBase64, Base64.NO_WRAP)
        val actual = derive(pin, salt)
        MessageDigest.isEqual(expected, actual)
      }
      .getOrDefault(false)
  }

  private fun derive(pin: String, salt: ByteArray): ByteArray {
    val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
    return try {
      SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
    } finally {
      spec.clearPassword()
    }
  }
}
