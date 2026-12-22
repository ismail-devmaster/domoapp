package com.example

import android.app.Application
import com.example.network.ConnectionTester
import com.example.network.NetworkMonitor
import com.example.security.SecureConfigStore

/**
 * Lightweight Application container using simple constructor injection.
 */
class DomoluxApp : Application() {

  lateinit var configStore: SecureConfigStore
    private set

  lateinit var connectionTester: ConnectionTester
    private set

  lateinit var networkMonitor: NetworkMonitor
    private set

  override fun onCreate() {
    super.onCreate()
    configStore = SecureConfigStore(this)
    connectionTester = ConnectionTester()
    networkMonitor = NetworkMonitor(this)
    networkMonitor.start()
  }

  override fun onTerminate() {
    networkMonitor.stop()
    super.onTerminate()
  }
}
