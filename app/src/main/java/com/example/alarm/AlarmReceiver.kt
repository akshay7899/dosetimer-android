package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.DoseTimerApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Fires when a single one-time dose or snooze alarm triggers.
 *
 * CRITICAL PRD RULES:
 * 1. Marks the alarm as delivered in Room.
 * 2. Starts AlarmRingingService to ring continuously like a real alarm clock.
 * 3. NEVER marks the dose as GIVEN.
 * 4. NEVER schedules another alarm automatically.
 */
class AlarmReceiver : BroadcastReceiver() {
  companion object {
    const val ACTION_ALARM_FIRED = "com.example.action.ONE_TIME_ALARM_FIRED"
    const val EXTRA_MEDICINE_ID = "extra_medicine_id"
    const val EXTRA_ALARM_REQUEST_CODE = "extra_alarm_request_code"
    const val EXTRA_TRIGGER_AT_MILLIS = "extra_trigger_at_millis"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
  }

  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != ACTION_ALARM_FIRED) return
    val medicineId = intent.getLongExtra(EXTRA_MEDICINE_ID, -1L)
    if (medicineId <= 0L) return

    val expectedTriggerAt = intent.getLongExtra(EXTRA_TRIGGER_AT_MILLIS, 0L)
    val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)

    val app = context.applicationContext as? DoseTimerApplication ?: return
    val pendingResult = goAsync()

    CoroutineScope(Dispatchers.IO).launch {
      try {
        val result = app.repository.handleAlarmFired(
          medicineId = medicineId,
          expectedTriggerAt = expectedTriggerAt,
          isSnooze = isSnooze,
          firedAtMillis = System.currentTimeMillis()
        )

        if (result != null) {
          val payload = ActiveAlarmPayload(
            medicineId = result.medicine.id,
            medicineName = result.medicine.name,
            notes = result.medicine.notes,
            intervalMinutes = result.medicine.intervalMinutes,
            originalDueAtMillis = result.originalDueAtMillis,
            notificationId = result.notificationId,
            isSnoozeReminder = result.isSnoozeReminder,
            defaultSnoozeMinutes = result.defaultSnoozeMinutes,
            todayGivenCount = result.todayGivenCount,
            dailyTargetCount = result.dailyTargetCount,
            isTestAlarm = false
          )

          runCatching {
            AlarmRingingService.startAlarm(context.applicationContext, payload)
          }.onFailure {
            // Fallback notification if foreground service start is restricted by OEM policy
            NotificationHelper.showDoseReminderNotification(
              context = context.applicationContext,
              medicineId = result.medicine.id,
              medicineName = result.medicine.name,
              notes = result.medicine.notes,
              intervalMinutes = result.medicine.intervalMinutes,
              originalDueAtMillis = result.originalDueAtMillis,
              notificationId = result.notificationId,
              isSnoozeReminder = result.isSnoozeReminder,
              defaultSnoozeMinutes = result.defaultSnoozeMinutes
            )
          }
        }
      } finally {
        pendingResult.finish()
      }
    }
  }
}
