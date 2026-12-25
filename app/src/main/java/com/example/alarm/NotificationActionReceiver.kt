package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.DoseTimerApplication
import com.example.data.SettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles explicit user action buttons on a ringing alarm or reminder notification:
 * - ACTION_STOP_ALARM: silences ringing ONLY (never marks dose given, never reschedules).
 * - ACTION_SNOOZE: silences ringing and schedules a separate one-time snooze alarm.
 */
class NotificationActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val medicineId = intent.getLongExtra(NotificationHelper.EXTRA_MEDICINE_ID, -1L)
    val notificationId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, -1)

    when (intent.action) {
      NotificationHelper.ACTION_STOP_ALARM -> {
        AlarmRingingService.stopAlarm(context.applicationContext)
        if (notificationId >= 0) {
          NotificationHelper.cancelNotification(context.applicationContext, notificationId)
        }
      }
      NotificationHelper.ACTION_SNOOZE -> {
        if (medicineId <= 0L) return
        AlarmRingingService.stopAlarm(context.applicationContext)
        val snoozeMinutes = intent.getIntExtra(
          NotificationHelper.EXTRA_SNOOZE_MINUTES,
          SettingsDataStore.DEFAULT_SNOOZE_MINUTES
        )
        val app = context.applicationContext as? DoseTimerApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
          try {
            if (notificationId >= 0) {
              NotificationHelper.cancelNotification(context.applicationContext, notificationId)
            }
            app.repository.snoozeMedicine(
              medicineId = medicineId,
              snoozeMinutes = snoozeMinutes,
              nowMillis = System.currentTimeMillis()
            )
          } finally {
            pendingResult.finish()
          }
        }
      }
    }
  }
}
