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
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Performs real HTTP/HTTPS reachability and latency checks against the configured
 * Domolux panel URL using strict system TLS verification.
 */
class ConnectionTester {

  private val httpClient: OkHttpClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
    OkHttpClient.Builder()
      .connectionPool(ConnectionPool(1, 30, TimeUnit.SECONDS))
      .connectTimeout(4, TimeUnit.SECONDS)
      .readTimeout(5, TimeUnit.SECONDS)
      .callTimeout(7, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .retryOnConnectionFailure(false)
      .build()
  }

  suspend fun testPanelUrl(rawUrl: String): ConnectionTestResult =
    withContext(Dispatchers.IO) {
      val validation = UrlSecurityValidator.validatePanelUrl(rawUrl)
      if (validation is UrlSecurityValidator.ValidationResult.Invalid) {
        return@withContext ConnectionTestResult.Failure(
          endpointUrl = rawUrl,
          errorCode = "INVALID_URL",
          detail = validation.reason,
        )
      }
      val dashboardUrl = (validation as UrlSecurityValidator.ValidationResult.Valid).dashboardUrl
      val startNanos = System.nanoTime()
      try {
        val request = Request.Builder().url(dashboardUrl).get().build()
        val statusCode = httpClient.newCall(request).execute().use { it.code }
        val latencyMs = (System.nanoTime() - startNanos) / 1_000_000L

        if (statusCode !in 200..399) {
          return@withContext ConnectionTestResult.Failure(
            endpointUrl = dashboardUrl,
            errorCode = "HTTP_$statusCode",
            detail = "Server responded with HTTP $statusCode for /local/domolux/domolux.html.",
          )
        }

        ConnectionTestResult.Success(
          endpointUrl = dashboardUrl,
          httpStatus = statusCode,
          latencyMs = latencyMs,
          detail = "Connected (${latencyMs}ms) · HTTP $statusCode",
        )
      } catch (e: SSLException) {
        ConnectionTestResult.Failure(
          endpointUrl = dashboardUrl,
          errorCode = "TLS_ERROR",
          detail = "Secure TLS certificate verification failed.",
        )
      } catch (e: UnknownHostException) {
        ConnectionTestResult.Failure(
          endpointUrl = dashboardUrl,
          errorCode = "DNS_ERROR",
          detail = "Host could not be resolved on this network.",
        )
      } catch (e: SocketTimeoutException) {
        ConnectionTestResult.Failure(
          endpointUrl = dashboardUrl,
          errorCode = "TIMEOUT",
          detail = "Connection timed out after 5 seconds.",
        )
      } catch (e: IOException) {
        ConnectionTestResult.Failure(
          endpointUrl = dashboardUrl,
          errorCode = "UNREACHABLE",
          detail = "Unable to reach the configured Home Assistant URL.",
        )
      }
    }
}
