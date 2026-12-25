package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.MainActivity

/**
 * Abstraction over Android AlarmManager so repository logic can be deterministically
 * tested with Robolectric/JVM fakes while guaranteeing strict one-time alarm behavior.
 */
interface OneTimeAlarmScheduler {
  /**
   * Schedules exactly ONE single, one-time alarm for [medicineId] at [triggerAtMillis].
   * Cancels any prior alarm of the same type ([isSnooze]) before scheduling.
   * Returns true if scheduled as an exact alarm clock, false if fell back to inexact.
   */
  fun scheduleOneTimeAlarm(
    medicineId: Long,
    triggerAtMillis: Long,
    alarmRequestCode: Int,
    isSnooze: Boolean
  ): Boolean

  /** Cancels both the dose alarm and snooze alarm for [medicineId]. */
  fun cancelAllAlarmsForMedicine(medicineId: Long, baseAlarmId: Int)

  /** Checks whether exact alarms are currently permitted by the OS. */
  fun canScheduleExactAlarms(): Boolean
}

class AndroidOneTimeAlarmScheduler(private val context: Context) : OneTimeAlarmScheduler {
  private val alarmManager: AlarmManager?
    get() = context.getSystemService(AlarmManager::class.java)

  override fun canScheduleExactAlarms(): Boolean {
    val manager = alarmManager ?: return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      manager.canScheduleExactAlarms()
    } else {
      true
    }
  }

  override fun scheduleOneTimeAlarm(
    medicineId: Long,
    triggerAtMillis: Long,
    alarmRequestCode: Int,
    isSnooze: Boolean
  ): Boolean {
    val manager = alarmManager ?: return false
    val pendingIntent = buildPendingIntent(
      medicineId = medicineId,
      alarmRequestCode = alarmRequestCode,
      triggerAtMillis = triggerAtMillis,
      isSnooze = isSnooze
    )

    // Always cancel any existing matching alarm before setting the new one-time trigger.
    manager.cancel(pendingIntent)

    val safeTriggerAt = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 500L)
    val exactAllowed = canScheduleExactAlarms()

    return try {
      if (exactAllowed) {
        // setAlarmClock gives true alarm-clock priority: wakes deep Doze reliably,
        // displays the system alarm icon, and remains strictly ONE-TIME.
        val showIntent = Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
          data = Uri.parse("dosetimer://medicine/$medicineId")
          putExtra(NotificationHelper.EXTRA_MEDICINE_ID, medicineId)
        }
        val showPendingIntent = PendingIntent.getActivity(
          context,
          alarmRequestCode + 4,
          showIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val clockInfo = AlarmManager.AlarmClockInfo(safeTriggerAt, showPendingIntent)
        manager.setAlarmClock(clockInfo, pendingIntent)
        true
      } else {
        manager.setAndAllowWhileIdle(
          AlarmManager.RTC_WAKEUP,
          safeTriggerAt,
          pendingIntent
        )
        false
      }
    } catch (_: SecurityException) {
      manager.setAndAllowWhileIdle(
        AlarmManager.RTC_WAKEUP,
        safeTriggerAt,
        pendingIntent
      )
      false
    }
  }

  override fun cancelAllAlarmsForMedicine(medicineId: Long, baseAlarmId: Int) {
    val manager = alarmManager ?: return

    val dosePi = buildCancelPendingIntent(medicineId, baseAlarmId, isSnooze = false)
    manager.cancel(dosePi)
    dosePi.cancel()

    val snoozePi = buildCancelPendingIntent(medicineId, baseAlarmId + 1, isSnooze = true)
    manager.cancel(snoozePi)
    snoozePi.cancel()
  }

  private fun buildPendingIntent(
    medicineId: Long,
    alarmRequestCode: Int,
    triggerAtMillis: Long,
    isSnooze: Boolean
  ): PendingIntent {
    val type = if (isSnooze) "snooze" else "dose"
    val intent = Intent(context, AlarmReceiver::class.java).apply {
      action = AlarmReceiver.ACTION_ALARM_FIRED
      data = Uri.parse("dosetimer://alarm/$type/$medicineId")
      putExtra(AlarmReceiver.EXTRA_MEDICINE_ID, medicineId)
      putExtra(AlarmReceiver.EXTRA_ALARM_REQUEST_CODE, alarmRequestCode)
      putExtra(AlarmReceiver.EXTRA_TRIGGER_AT_MILLIS, triggerAtMillis)
      putExtra(AlarmReceiver.EXTRA_IS_SNOOZE, isSnooze)
    }
    return PendingIntent.getBroadcast(
      context,
      alarmRequestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
  }

  private fun buildCancelPendingIntent(
    medicineId: Long,
    alarmRequestCode: Int,
    isSnooze: Boolean
  ): PendingIntent {
    val type = if (isSnooze) "snooze" else "dose"
    val intent = Intent(context, AlarmReceiver::class.java).apply {
      action = AlarmReceiver.ACTION_ALARM_FIRED
      data = Uri.parse("dosetimer://alarm/$type/$medicineId")
    }
    return PendingIntent.getBroadcast(
      context,
      alarmRequestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
  }
}
