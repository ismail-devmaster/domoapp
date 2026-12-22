package com.example.kiosk

import android.app.Activity
import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.Build
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.model.OrientationMode

/**
 * Controls immersive sticky kiosk presentation, screen wake lock, brightness,
 * orientation policy, and optional Lock Task Mode / Screen Pinning.
 */
object KioskManager {

  fun applyImmersiveMode(activity: Activity) {
    WindowCompat.setDecorFitsSystemWindows(activity.window, false)
    val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
    controller.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
  }

  fun applyKeepScreenAwake(activity: Activity, keepAwake: Boolean) {
    if (keepAwake) {
      activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
      activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
  }

  fun applyBrightness(activity: Activity, percent: Int, dimmed: Boolean = false) {
    val lp = activity.window.attributes
    lp.screenBrightness =
      if (dimmed) {
        0.08f
      } else {
        (percent.coerceIn(10, 100) / 100f)
      }
    activity.window.attributes = lp
  }

  fun applyOrientation(activity: Activity, mode: OrientationMode) {
    val requested =
      when (mode) {
        OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_USER
      }
    if (activity.requestedOrientation != requested) {
      activity.requestedOrientation = requested
    }
  }

  fun isDeviceOwner(context: Context): Boolean {
    val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return false
    return runCatching { dpm.isDeviceOwnerApp(context.packageName) }.getOrDefault(false)
  }

  fun isLockTaskActive(context: Context): Boolean {
    val am = context.getSystemService(ActivityManager::class.java) ?: return false
    return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
  }

  fun setLockTaskMode(activity: Activity, enable: Boolean): Boolean {
    return runCatching {
        if (enable) {
          if (isDeviceOwner(activity)) {
            val dpm = activity.getSystemService(DevicePolicyManager::class.java)
            val admin = ComponentName(activity, DomoluxDeviceAdminReceiver::class.java)
            dpm?.setLockTaskPackages(admin, arrayOf(activity.packageName))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
              dpm?.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
            }
          }
          if (!isLockTaskActive(activity)) {
            activity.startLockTask()
          }
        } else {
          if (isLockTaskActive(activity)) {
            activity.stopLockTask()
          }
        }
        true
      }
      .getOrDefault(false)
  }
}
