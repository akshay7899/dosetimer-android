package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.DoseTimerApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restores pending (undelivered) one-time alarms after device reboot, app update,
 * or system clock/time-zone change.
 */
class BootCompletedReceiver : BroadcastReceiver() {
  private val supportedActions = setOf(
    Intent.ACTION_BOOT_COMPLETED,
    Intent.ACTION_MY_PACKAGE_REPLACED,
    Intent.ACTION_TIME_CHANGED,
    Intent.ACTION_TIMEZONE_CHANGED
  )

  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action !in supportedActions) return

    val app = context.applicationContext as? DoseTimerApplication ?: return
    val pendingResult = goAsync()

    CoroutineScope(Dispatchers.IO).launch {
      try {
        val overdueResults = app.repository.restorePendingAlarms(System.currentTimeMillis())
        for (result in overdueResults) {
          NotificationHelper.showDoseReminderNotification(
            context = context.applicationContext,
            medicineId = result.medicine.id,
            medicineName = result.medicine.name,
            notes = result.medicine.notes,
            intervalMinutes = result.medicine.intervalMinutes,
            originalDueAtMillis = result.originalDueAtMillis,
            notificationId = result.notificationId,
            isSnoozeReminder = result.isSnoozeReminder,
            defaultSnoozeMinutes = result.defaultSnoozeMinutes,
            missedWhileOff = true
          )
        }
      } finally {
        pendingResult.finish()
      }
    }
  }
}
