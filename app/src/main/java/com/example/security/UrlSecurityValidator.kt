package com.example.security

import java.net.URI
import java.util.Locale

/**
 * Enforces strict origin, scheme, and path validation for Home Assistant endpoints
 * and WebView navigation.
 *
 * Security policy:
 * - Only http:// and https:// schemes are permitted for Home Assistant endpoints.
 * - Cleartext HTTP is restricted strictly to private LAN / mDNS addresses for Local HA
 *   installations; public/external URLs MUST use HTTPS.
 * - Cloud metadata address (169.254.169.254) is always rejected.
 * - WebView navigation is strictly allowlisted to configured HA origins (exact scheme,
 *   host, and effective port).
 */
object UrlSecurityValidator {

  private val ALLOWED_FRONTEND_SCHEMES = setOf("http", "https")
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
    data class Valid(val normalizedUrl: String, val origin: ParsedOrigin) : ValidationResult
    data class Invalid(val reason: String) : ValidationResult
  }

  fun parseOrigin(rawUrl: String): ParsedOrigin? {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return null
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
    if (scheme !in ALLOWED_FRONTEND_SCHEMES) return null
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

  fun validateBaseUrl(rawUrl: String, allowPrivateHttp: Boolean): ValidationResult {
    val trimmed = rawUrl.trim().trimEnd('/')
    if (trimmed.isEmpty()) {
      return ValidationResult.Invalid("URL cannot be empty")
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

    if (origin.scheme == "http") {
      if (!allowPrivateHttp) {
        return ValidationResult.Invalid("External Home Assistant URL must use HTTPS")
      }
      if (!isPrivateLanOrLocalHost(origin.host)) {
        return ValidationResult.Invalid(
          "Unencrypted HTTP is only allowed for private LAN or .local addresses"
        )
      }
    }

    return ValidationResult.Valid(normalizedUrl = origin.asOriginString(), origin = origin)
  }

  fun sanitizeFrontendPath(rawPath: String): String? {
    val trimmed = rawPath.trim()
    if (trimmed.isEmpty()) return "/local/domolux/index.html"
    if (trimmed.contains("://") || trimmed.startsWith("//")) return null
    if (trimmed.contains("\n") || trimmed.contains("\r") || trimmed.contains("\\")) return null
    val withSlash = if (trimmed.startsWith("/")) trimmed else "/$trimmed"
    val pathOnly = withSlash.substringBefore('?').substringBefore('#')
    val segments = pathOnly.split('/')
    if (segments.any { it == ".." }) return null
    return withSlash
  }

  fun buildDashboardUrl(baseUrl: String, frontendPath: String): String? {
    val origin = parseOrigin(baseUrl) ?: return null
    val sanitizedPath = sanitizeFrontendPath(frontendPath) ?: return null
    return origin.asOriginString() + sanitizedPath
  }

  fun isOriginAllowed(candidateUrl: String, allowedBaseUrls: Collection<String>): Boolean {
    val candidate = parseOrigin(candidateUrl) ?: return false
    return allowedBaseUrls.any { base ->
      val allowed = parseOrigin(base)
      allowed != null && allowed == candidate
    }
  }

  /**
   * Guards outgoing cleartext HTTP calls at runtime: HTTP is only permitted when
   * targeting the configured Local HA origin AND that host is a private LAN / mDNS host.
   */
  fun isRequestPermitted(
    candidateUrl: String,
    configuredLocalUrl: String,
    configuredExternalUrl: String,
  ): Boolean {
    val candidate = parseOrigin(candidateUrl) ?: return false
    val allowedOrigins =
      listOfNotNull(
        parseOrigin(configuredLocalUrl),
        parseOrigin(configuredExternalUrl),
      )
    if (candidate !in allowedOrigins) return false
    if (candidate.scheme == "http") {
      val localOrigin = parseOrigin(configuredLocalUrl)
      return candidate == localOrigin && isPrivateLanOrLocalHost(candidate.host)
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
