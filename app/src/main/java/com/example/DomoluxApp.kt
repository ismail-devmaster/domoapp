package com.example

import android.app.Application
import com.example.network.ConnectionTester
import com.example.network.EndpointFailoverManager
import com.example.network.NetworkMonitor
import com.example.security.SecureConfigStore

/**
 * Lightweight Application container using simple constructor injection
 * (zero heavy DI framework overhead for minimal cold-start latency).
 */
class DomoluxApp : Application() {

  lateinit var configStore: SecureConfigStore
    private set

  lateinit var connectionTester: ConnectionTester
    private set

  lateinit var networkMonitor: NetworkMonitor
    private set

  lateinit var failoverManager: EndpointFailoverManager
    private set

  override fun onCreate() {
    super.onCreate()
    configStore = SecureConfigStore(this)
    connectionTester = ConnectionTester()
    networkMonitor = NetworkMonitor(this)
    failoverManager = EndpointFailoverManager()
    networkMonitor.start()
  }

  override fun onTerminate() {
    networkMonitor.stop()
    super.onTerminate()
  }
}
