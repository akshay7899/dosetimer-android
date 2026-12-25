package com.example.alarm

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.AlarmRingingActivity
import com.example.MainActivity
import com.example.R
import com.example.data.TimeUtils

object NotificationHelper {
  const val CHANNEL_ID_REMINDERS = "dosetimer_dose_reminders"
  const val CHANNEL_ID_ALARMS = "dosetimer_alarm_ringing"
  const val EXTRA_MEDICINE_ID = "extra_medicine_id"
  const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
  const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
  const val ACTION_SNOOZE = "com.example.action.SNOOZE_DOSE"
  const val ACTION_STOP_ALARM = "com.example.action.STOP_ALARM_ONLY"
  const val TEST_NOTIFICATION_ID = 999999

  fun createNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(NotificationManager::class.java) ?: return

      val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
      val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

      val reminderChannel = NotificationChannel(
        CHANNEL_ID_REMINDERS,
        "Medicine & Eye-Drop Reminders",
        NotificationManager.IMPORTANCE_HIGH
      ).apply {
        description = "Fallback alerts when a scheduled medicine or eye-drop dose is overdue."
        enableVibration(true)
        vibrationPattern = longArrayOf(0, 280, 180, 280)
        setSound(soundUri, audioAttributes)
        setShowBadge(true)
      }
      manager.createNotificationChannel(reminderChannel)

      // Dedicated alarm channel: sound is played continuously by AlarmRingingService on USAGE_ALARM
      // so the channel stays silent to avoid double-audio.
      val alarmChannel = NotificationChannel(
        CHANNEL_ID_ALARMS,
        "Ringing Dose Alarms",
        NotificationManager.IMPORTANCE_HIGH
      ).apply {
        description = "Full-screen ringing alarms when a medicine or eye-drop dose is due."
        setSound(null, null)
        enableVibration(false)
        setBypassDnd(true)
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        setShowBadge(true)
      }
      manager.createNotificationChannel(alarmChannel)
    }
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
  }

  /**
   * Builds the foreground CATEGORY_ALARM notification with full-screen intent
   * for AlarmRingingService.
   * Opening or dismissing this notification NEVER marks a dose as GIVEN.
   */
  fun buildRingingAlarmNotification(
    context: Context,
    payload: ActiveAlarmPayload
  ): Notification {
    createNotificationChannel(context)

    val fullScreenIntent = AlarmRingingActivity.createIntent(context, payload)
    val fullScreenPendingIntent = PendingIntent.getActivity(
      context,
      payload.notificationId + 5,
      fullScreenIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val stopIntent = Intent(context, NotificationActionReceiver::class.java).apply {
      action = ACTION_STOP_ALARM
      data = Uri.parse("dosetimer://action/stop/${payload.medicineId}")
      putExtra(EXTRA_MEDICINE_ID, payload.medicineId)
      putExtra(EXTRA_NOTIFICATION_ID, payload.notificationId)
    }
    val stopPendingIntent = PendingIntent.getBroadcast(
      context,
      payload.notificationId + 3,
      stopIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
      action = ACTION_SNOOZE
      data = Uri.parse("dosetimer://action/snooze/${payload.medicineId}")
      putExtra(EXTRA_MEDICINE_ID, payload.medicineId)
      putExtra(EXTRA_NOTIFICATION_ID, payload.notificationId)
      putExtra(EXTRA_SNOOZE_MINUTES, payload.defaultSnoozeMinutes)
    }
    val snoozePendingIntent = PendingIntent.getBroadcast(
      context,
      payload.notificationId + 2,
      snoozeIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val title = when {
      payload.isTestAlarm -> "Test alarm ringing"
      payload.isSnoozeReminder -> "Snoozed alarm: ${payload.medicineName}"
      else -> "Alarm: ${payload.medicineName}"
    }

    val progressSuffix = if (payload.dailyTargetCount > 0 && !payload.isTestAlarm) {
      " • ${payload.todayGivenCount}/${payload.dailyTargetCount} today"
    } else ""

    val contentText = buildString {
      if (payload.notes.isNotBlank()) {
        append(payload.notes.trim())
        append(" • ")
      }
      append("Due ${TimeUtils.formatTime(payload.originalDueAtMillis)}")
      append(progressSuffix)
    }

    val builder = NotificationCompat.Builder(context, CHANNEL_ID_ALARMS)
      .setSmallIcon(R.drawable.ic_stat_dosetimer)
      .setContentTitle(title)
      .setContentText(contentText)
      .setPriority(NotificationCompat.PRIORITY_MAX)
      .setCategory(NotificationCompat.CATEGORY_ALARM)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setOngoing(true)
      .setAutoCancel(false)
      .setContentIntent(fullScreenPendingIntent)
      .setFullScreenIntent(fullScreenPendingIntent, true)
      .addAction(
        R.drawable.ic_stat_dosetimer,
        "Stop Alarm",
        stopPendingIntent
      )

    if (!payload.isTestAlarm) {
      builder.addAction(
        R.drawable.ic_stat_dosetimer,
        "Snooze ${payload.defaultSnoozeMinutes}m",
        snoozePendingIntent
      )
    }

    return builder.build()
  }

  /**
   * Shows a single reminder notification (used for missed-while-powered-off or fallback).
   * Opening or dismissing this notification NEVER marks a dose as GIVEN and
   * NEVER schedules another alarm.
   */
  fun showDoseReminderNotification(
    context: Context,
    medicineId: Long,
    medicineName: String,
    notes: String,
    intervalMinutes: Int,
    originalDueAtMillis: Long,
    notificationId: Int,
    isSnoozeReminder: Boolean,
    defaultSnoozeMinutes: Int,
    missedWhileOff: Boolean = false
  ) {
    if (!hasNotificationPermission(context)) return
    createNotificationChannel(context)

    val openIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      data = Uri.parse("dosetimer://medicine/$medicineId")
      putExtra(EXTRA_MEDICINE_ID, medicineId)
    }
    val openPendingIntent = PendingIntent.getActivity(
      context,
      notificationId,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
      action = ACTION_SNOOZE
      data = Uri.parse("dosetimer://action/snooze/$medicineId")
      putExtra(EXTRA_MEDICINE_ID, medicineId)
      putExtra(EXTRA_NOTIFICATION_ID, notificationId)
      putExtra(EXTRA_SNOOZE_MINUTES, defaultSnoozeMinutes)
    }
    val snoozePendingIntent = PendingIntent.getBroadcast(
      context,
      notificationId + 2,
      snoozeIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val title = when {
      missedWhileOff -> "Overdue: $medicineName"
      isSnoozeReminder -> "Snoozed reminder: $medicineName"
      else -> "Time for $medicineName"
    }

    val dueText = "Due ${TimeUtils.formatTime(originalDueAtMillis)} • Every ${TimeUtils.formatInterval(intervalMinutes)}"
    val body = buildString {
      if (notes.isNotBlank()) {
        append(notes.trim())
        append(" • ")
      }
      append(dueText)
      append("\nOpen app and tap GIVEN after administering.")
    }

    val notification = NotificationCompat.Builder(context, CHANNEL_ID_REMINDERS)
      .setSmallIcon(R.drawable.ic_stat_dosetimer)
      .setContentTitle(title)
      .setContentText(
        if (notes.isNotBlank()) "${notes.trim()} • Open and tap GIVEN after dose."
        else "Open and tap GIVEN after administering."
      )
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_REMINDER)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setAutoCancel(true)
      .setContentIntent(openPendingIntent)
      .addAction(
        R.drawable.ic_stat_dosetimer,
        "Snooze ${defaultSnoozeMinutes}m",
        snoozePendingIntent
      )
      .build()

    NotificationManagerCompat.from(context).notify(notificationId, notification)
  }

  fun showTestNotification(context: Context): Boolean {
    if (!hasNotificationPermission(context)) return false
    createNotificationChannel(context)

    val openIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val openPendingIntent = PendingIntent.getActivity(
      context,
      TEST_NOTIFICATION_ID,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val notification = NotificationCompat.Builder(context, CHANNEL_ID_REMINDERS)
      .setSmallIcon(R.drawable.ic_stat_dosetimer)
      .setContentTitle("DoseTimer test alert")
      .setContentText("Notifications are working. Use Test Alarm to preview the ringtone.")
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_REMINDER)
      .setAutoCancel(true)
      .setContentIntent(openPendingIntent)
      .build()

    NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification)
    return true
  }

  fun cancelNotification(context: Context, notificationId: Int) {
    NotificationManagerCompat.from(context).cancel(notificationId)
  }
}
