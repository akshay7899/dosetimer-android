package com.example.ui.components

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.example.alarm.NotificationHelper

data class ReliabilityStatus(
  val notificationsEnabled: Boolean,
  val exactAlarmsEnabled: Boolean,
  val fullScreenIntentEnabled: Boolean,
  val batteryOptimizationIgnored: Boolean
) {
  val allOptimal: Boolean
    get() = notificationsEnabled && exactAlarmsEnabled && fullScreenIntentEnabled && batteryOptimizationIgnored

  val needsUrgentAttention: Boolean
    get() = !notificationsEnabled || !exactAlarmsEnabled
}

object ReliabilityUtils {
  fun readStatus(context: Context): ReliabilityStatus {
    val notifications = NotificationHelper.hasNotificationPermission(context)

    val exactAlarms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val alarmManager = context.getSystemService(AlarmManager::class.java)
      alarmManager?.canScheduleExactAlarms() == true
    } else {
      true
    }

    val fullScreenIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      val nm = context.getSystemService(NotificationManager::class.java)
      nm?.canUseFullScreenIntent() == true
    } else {
      true
    }

    val batteryIgnored = try {
      val pm = context.getSystemService(PowerManager::class.java)
      pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    } catch (_: Exception) {
      true
    }

    return ReliabilityStatus(
      notificationsEnabled = notifications,
      exactAlarmsEnabled = exactAlarms,
      fullScreenIntentEnabled = fullScreenIntent,
      batteryOptimizationIgnored = batteryIgnored
    )
  }

  fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
      }
    } else {
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
      }
    }
    safeStartActivity(context, intent)
  }

  fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
        data = Uri.fromParts("package", context.packageName, null)
      }
      safeStartActivity(context, intent)
    } else {
      openNotificationSettings(context)
    }
  }

  fun openFullScreenIntentSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
        data = Uri.fromParts("package", context.packageName, null)
      }
      safeStartActivity(context, intent)
    } else {
      openNotificationSettings(context)
    }
  }

  fun openBatteryOptimizationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    safeStartActivity(context, intent)
  }

  private fun safeStartActivity(context: Context, intent: Intent) {
    runCatching {
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(intent)
    }.onFailure {
      runCatching {
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
          data = Uri.fromParts("package", context.packageName, null)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(fallback)
      }
    }
  }
}
