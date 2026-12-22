package com.example.network

import com.example.model.ConnectionTestResult
import com.example.security.UrlSecurityValidator
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Performs real HTTP/HTTPS reachability and latency checks against Home Assistant
 * endpoints and the configured Domolux frontend path.
 *
 * Strictly validates TLS certificates via system trust anchors and enforces
 * runtime private-LAN cleartext restrictions (never logs tokens).
 */
class ConnectionTester {

  private val httpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(4, TimeUnit.SECONDS)
      .readTimeout(5, TimeUnit.SECONDS)
      .callTimeout(7, TimeUnit.SECONDS)
      .followRedirects(false)
      .followSslRedirects(false)
      .retryOnConnectionFailure(false)
      .build()

  suspend fun testEndpoint(
    baseUrl: String,
    frontendPath: String,
    accessToken: String,
    isLocalEndpoint: Boolean,
  ): ConnectionTestResult =
    withContext(Dispatchers.IO) {
      val validation =
        UrlSecurityValidator.validateBaseUrl(baseUrl, allowPrivateHttp = isLocalEndpoint)
      if (validation is UrlSecurityValidator.ValidationResult.Invalid) {
        return@withContext ConnectionTestResult.Failure(
          endpointUrl = baseUrl,
          errorCode = "INVALID_URL",
          detail = validation.reason,
        )
      }
      val normalizedBase = (validation as UrlSecurityValidator.ValidationResult.Valid).normalizedUrl
      val dashboardUrl =
        UrlSecurityValidator.buildDashboardUrl(normalizedBase, frontendPath)
          ?: return@withContext ConnectionTestResult.Failure(
            endpointUrl = normalizedBase,
            errorCode = "INVALID_PATH",
            detail = "Frontend path is invalid or contains disallowed characters.",
          )

      val startNanos = System.nanoTime()
      try {
        // Step 1: Probe Home Assistant root or /api/ with optional Bearer auth header
        val apiUrl = if (accessToken.isNotBlank()) "$normalizedBase/api/" else normalizedBase
        val apiRequestBuilder = Request.Builder().url(apiUrl).get()
        if (accessToken.isNotBlank()) {
          apiRequestBuilder.header("Authorization", "Bearer $accessToken")
        }

        val apiResult =
          httpClient.newCall(apiRequestBuilder.build()).execute().use { response ->
            response.code
          }
        val latencyMs = (System.nanoTime() - startNanos) / 1_000_000L

        if (apiResult == 401 || apiResult == 403) {
          return@withContext ConnectionTestResult.Failure(
            endpointUrl = normalizedBase,
            errorCode = "HTTP_$apiResult",
            detail = "Home Assistant rejected the access token (HTTP $apiResult).",
            isAuthError = true,
          )
        }

        if (apiResult !in 200..399) {
          return@withContext ConnectionTestResult.Failure(
            endpointUrl = normalizedBase,
            errorCode = "HTTP_$apiResult",
            detail = "Server responded with HTTP $apiResult.",
          )
        }

        // Step 2: Check whether the configured Domolux frontend path responds
        val frontendCode =
          runCatching {
              val req = Request.Builder().url(dashboardUrl).head().build()
              httpClient.newCall(req).execute().use { it.code }
            }
            .getOrDefault(0)

        val frontendFound = frontendCode in 200..399
        val detail =
          if (frontendFound) {
            "Connected (${latencyMs}ms) · Domolux frontend verified"
          } else {
            "HA reachable (${latencyMs}ms) · Frontend returned HTTP $frontendCode"
          }

        ConnectionTestResult.Success(
          endpointUrl = normalizedBase,
          httpStatus = apiResult,
          latencyMs = latencyMs,
          frontendFound = frontendFound,
          detail = detail,
        )
      } catch (e: SSLException) {
        ConnectionTestResult.Failure(
          endpointUrl = normalizedBase,
          errorCode = "TLS_ERROR",
          detail = "Secure TLS certificate verification failed.",
        )
      } catch (e: UnknownHostException) {
        ConnectionTestResult.Failure(
          endpointUrl = normalizedBase,
          errorCode = "DNS_ERROR",
          detail = "Host could not be resolved on this network.",
        )
      } catch (e: SocketTimeoutException) {
        ConnectionTestResult.Failure(
          endpointUrl = normalizedBase,
          errorCode = "TIMEOUT",
          detail = "Connection timed out after 5 seconds.",
        )
      } catch (e: IOException) {
        ConnectionTestResult.Failure(
          endpointUrl = normalizedBase,
          errorCode = "UNREACHABLE",
          detail = "Unable to connect to Home Assistant endpoint.",
        )
      }
    }

  suspend fun probeQuick(baseUrl: String, isLocalEndpoint: Boolean): Pair<Boolean, Long?> =
    withContext(Dispatchers.IO) {
      val validation =
        UrlSecurityValidator.validateBaseUrl(baseUrl, allowPrivateHttp = isLocalEndpoint)
      if (validation !is UrlSecurityValidator.ValidationResult.Valid) {
        return@withContext false to null
      }
      val startNanos = System.nanoTime()
      runCatching {
          val request = Request.Builder().url(validation.normalizedUrl).head().build()
          httpClient.newCall(request).execute().use { response ->
            val latencyMs = (System.nanoTime() - startNanos) / 1_000_000L
            (response.code in 200..405) to latencyMs
          }
        }
        .getOrDefault(false to null)
    }
}
