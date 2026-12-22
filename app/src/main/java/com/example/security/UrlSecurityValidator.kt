package com.example.security

import java.net.URI
import java.util.Locale

/**
 * Enforces strict URL, origin, and private-LAN cleartext validation for the Home Assistant
 * base URL and always resolves the hosted panel to `/local/domolux/domolux.html`.
 */
object UrlSecurityValidator {

  const val DOMOLUX_HTML_PATH = "/local/domolux/domolux.html"

  private val ALLOWED_SCHEMES = setOf("http", "https")
  private val IPV4_REGEX = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")

  data class ParsedOrigin(
    val scheme: String,
    val host: String,
    val port: Int,
  ) {
    fun asOriginString(): String {
      val isDefault = (scheme == "http" && port == 80) || (scheme == "https" && port == 443)
      return if (isDefault) "$scheme://$host" else "$scheme://$host:$port"
    }
  }

  sealed interface ValidationResult {
    data class Valid(
      val normalizedBaseUrl: String,
      val dashboardUrl: String,
      val origin: ParsedOrigin,
    ) : ValidationResult
    data class Invalid(val reason: String) : ValidationResult
  }

  fun parseOrigin(rawUrl: String): ParsedOrigin? {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return null
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
    if (scheme !in ALLOWED_SCHEMES) return null
    val host = uri.host?.lowercase(Locale.ROOT) ?: return null
    if (host.isEmpty()) return null
    val port =
      when {
        uri.port > 0 -> uri.port
        scheme == "https" -> 443
        else -> 80
      }
    if (port !in 1..65535) return null
    return ParsedOrigin(scheme = scheme, host = host, port = port)
  }

  /**
   * Validates the Home Assistant base URL (normalizing away any trailing slash or accidental path)
   * and always builds the full dashboard URL with `/local/domolux/domolux.html`.
   */
  fun validatePanelUrl(rawUrl: String): ValidationResult {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) {
      return ValidationResult.Invalid("Home Assistant URL cannot be empty")
    }
    if (trimmed.contains(" ") || trimmed.contains("\n") || trimmed.contains("\r")) {
      return ValidationResult.Invalid("URL contains invalid whitespace")
    }
    val uri =
      runCatching { URI(trimmed) }.getOrNull()
        ?: return ValidationResult.Invalid("Malformed URL syntax")

    if (!uri.userInfo.isNullOrEmpty()) {
      return ValidationResult.Invalid("Embedded URL credentials are not allowed")
    }

    val origin =
      parseOrigin(trimmed)
        ?: return ValidationResult.Invalid("Only valid http:// or https:// URLs are supported")

    if (origin.host == "169.254.169.254") {
      return ValidationResult.Invalid("Address is not permitted")
    }

    if (origin.scheme == "http" && !isPrivateLanOrLocalHost(origin.host)) {
      return ValidationResult.Invalid(
        "Unencrypted HTTP is only allowed for private LAN or .local addresses"
      )
    }

    val base = origin.asOriginString()
    return ValidationResult.Valid(
      normalizedBaseUrl = base,
      dashboardUrl = base + DOMOLUX_HTML_PATH,
      origin = origin,
    )
  }

  fun buildDomoluxUrl(rawBaseOrFullUrl: String): String? {
    val origin = parseOrigin(rawBaseOrFullUrl) ?: return null
    return origin.asOriginString() + DOMOLUX_HTML_PATH
  }

  /**
   * Guards navigation and outgoing cleartext HTTP calls at runtime:
   * - Only the exact configured Home Assistant origin is allowed for navigation.
   * - Cleartext HTTP is only permitted when matching that configured private LAN/mDNS origin.
   */
  fun isRequestPermitted(candidateUrl: String, configuredPanelUrl: String): Boolean {
    val candidate = parseOrigin(candidateUrl) ?: return false
    val allowed = parseOrigin(configuredPanelUrl) ?: return false
    if (candidate != allowed) return false
    if (candidate.scheme == "http" && !isPrivateLanOrLocalHost(candidate.host)) {
      return false
    }
    return true
  }

  fun isPrivateLanOrLocalHost(rawHost: String): Boolean {
    val host = rawHost.trim().lowercase(Locale.ROOT)
    if (host == "localhost" || host == "127.0.0.1" || host == "::1") return true
    if (host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".home.arpa")) {
      return true
    }
    val match = IPV4_REGEX.matchEntire(host) ?: return false
    val octets = match.groupValues.drop(1).map { it.toIntOrNull() ?: return false }
    if (octets.any { it !in 0..255 }) return false
    val (a, b) = octets[0] to octets[1]
    return when {
      a == 10 -> true // 10.0.0.0/8
      a == 172 && b in 16..31 -> true // 172.16.0.0/12
      a == 192 && b == 168 -> true // 192.168.0.0/16
      else -> false
    }
  }
}
