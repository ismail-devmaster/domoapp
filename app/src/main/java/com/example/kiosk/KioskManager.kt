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
    val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
    val isSet = (activity.window.attributes.flags and flag) != 0
    if (keepAwake && !isSet) {
      activity.window.addFlags(flag)
    } else if (!keepAwake && isSet) {
      activity.window.clearFlags(flag)
    }
  }

  fun applyBrightness(activity: Activity, percent: Int, dimmed: Boolean = false) {
    val target = if (dimmed) 0.08f else (percent.coerceIn(10, 100) / 100f)
    val lp = activity.window.attributes
    if (lp.screenBrightness != target) {
      lp.screenBrightness = target
      activity.window.attributes = lp
    }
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

  fun isDefaultHomeLauncher(context: Context): Boolean {
    val homeIntent =
      android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
        addCategory(android.content.Intent.CATEGORY_HOME)
      }
    val resolved =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.resolveActivity(
          homeIntent,
          android.content.pm.PackageManager.ResolveInfoFlags.of(
            android.content.pm.PackageManager.MATCH_DEFAULT_ONLY.toLong()
          ),
        )
      } else {
        @Suppress("DEPRECATION")
        context.packageManager.resolveActivity(
          homeIntent,
          android.content.pm.PackageManager.MATCH_DEFAULT_ONLY,
        )
      }
    return resolved?.activityInfo?.packageName == context.packageName
  }

  fun openHomeSettings(activity: Activity) {
    val roleHandled =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching {
            val rm = activity.getSystemService(android.app.role.RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME)) {
              if (!rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)) {
                activity.startActivityForResult(
                  rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME),
                  REQUEST_CODE_HOME_ROLE,
                )
                true
              } else {
                false
              }
            } else {
              false
            }
          }
          .getOrDefault(false)
      } else {
        false
      }

    if (!roleHandled) {
      val settingsIntent =
        android.content.Intent(android.provider.Settings.ACTION_HOME_SETTINGS).apply {
          addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      runCatching { activity.startActivity(settingsIntent) }
    }
  }

  const val REQUEST_CODE_HOME_ROLE = 4101
}
