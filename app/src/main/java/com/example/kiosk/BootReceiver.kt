package com.example.kiosk

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.MainActivity
import com.example.security.SecureConfigStore

/**
 * Optional boot-start receiver. Launches Domolux Smart Panel only when the installer
 * explicitly enabled "Launch on tablet boot" and valid connection settings exist.
 *
 * Note: On Android 10+ (API 29+), background activity launch restrictions may block
 * startActivity() unless the tablet is provisioned as a Device Owner, granted
 * SYSTEM_ALERT_WINDOW ("Display over other apps"), or configured with Domolux as the
 * Home/Launcher app. See DEVICE-SETUP.md for tablet provisioning guidance.
 */
class BootReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    if (
      action != Intent.ACTION_BOOT_COMPLETED &&
        action != "android.intent.action.QUICKBOOT_POWERON" &&
        action != "com.htc.intent.action.QUICKBOOT_POWERON"
    ) {
      return
    }

    val config = SecureConfigStore(context).config.value
    if (!config.isConfigured || !config.launchOnBoot) return

    val launchIntent =
      Intent(context, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
      }
    runCatching { context.startActivity(launchIntent) }
  }
}
