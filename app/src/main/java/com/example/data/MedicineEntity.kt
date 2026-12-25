package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class DoseStatus(val label: String) {
  GIVEN("Given"),
  MISSED("Missed"),
  SKIPPED("Skipped")
}

@Entity(tableName = "medicines")
data class Medicine(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val frequencyPerDay: Int, // 2, 4, 6, or custom count (0 if custom interval only)
  val intervalMinutes: Int,
  val notes: String = "",
  val isActive: Boolean = true,
  val createdAt: Long = System.currentTimeMillis()
)

@Entity(
  tableName = "dose_records",
  foreignKeys = [
    ForeignKey(
      entity = Medicine::class,
      parentColumns = ["id"],
      childColumns = ["medicineId"],
      onDelete = ForeignKey.CASCADE
    )
  ],
  indices = [Index("medicineId"), Index("recordedAt")]
)
data class DoseRecord(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val medicineId: Long,
  val status: DoseStatus,
  val recordedAt: Long
)

@Entity(
  tableName = "pending_alarm_states",
  foreignKeys = [
    ForeignKey(
      entity = Medicine::class,
      parentColumns = ["id"],
      childColumns = ["medicineId"],
      onDelete = ForeignKey.CASCADE
    )
  ]
)
data class PendingAlarmState(
  @PrimaryKey val medicineId: Long,
  val nextDueAt: Long,
  val uniqueNotificationOrAlarmId: Int,
  val isAlarmArmed: Boolean = false,
  val isSnooze: Boolean = false,
  val snoozeAt: Long? = null,
  val deliveredAt: Long? = null,
  val isExplicitInitialReminder: Boolean = false
) {
  /** Active trigger timestamp for whichever single one-time alarm is currently armed. */
  val activeTriggerAt: Long
    get() = if (isSnooze && snoozeAt != null) snoozeAt else nextDueAt

  /** Distinct request code for snooze alarms so dose and snooze never collide. */
  val snoozeAlarmId: Int
    get() = uniqueNotificationOrAlarmId + 1
}

enum class ReminderStatus {
  OVERDUE,
  DUE,
  SNOOZED,
  UPCOMING,
  NOT_STARTED,
  COMPLETED_TODAY,
  PAUSED
}

data class MedicineWithState(
  val medicine: Medicine,
  val lastGivenRecord: DoseRecord?,
  val lastAnyRecord: DoseRecord?,
  val pendingAlarm: PendingAlarmState?,
  val givenTimestamps: List<Long> = emptyList()
) {
  val dailyTargetCount: Int
    get() = medicine.frequencyPerDay.coerceAtLeast(0)

  fun givenCountOnDay(dayMillis: Long): Int =
    givenTimestamps.count { TimeUtils.isSameDay(it, dayMillis) }

  fun remainingCountOnDay(dayMillis: Long): Int =
    if (dailyTargetCount > 0) (dailyTargetCount - givenCountOnDay(dayMillis)).coerceAtLeast(0) else 0

  fun isCompletedForDay(dayMillis: Long): Boolean =
    dailyTargetCount > 0 && givenCountOnDay(dayMillis) >= dailyTargetCount

  fun deriveStatus(nowMillis: Long): ReminderStatus {
    if (!medicine.isActive) return ReminderStatus.PAUSED
    val alarm = pendingAlarm
    if (alarm == null) {
      return if (isCompletedForDay(nowMillis)) ReminderStatus.COMPLETED_TODAY else ReminderStatus.NOT_STARTED
    }

    // If explicitly snoozed and snooze time is still in the future
    if (alarm.isSnooze && alarm.isAlarmArmed && alarm.snoozeAt != null && alarm.snoozeAt > nowMillis) {
      return ReminderStatus.SNOOZED
    }

    val diffMillis = alarm.nextDueAt - nowMillis
    return when {
      diffMillis < -60_000L -> ReminderStatus.OVERDUE
      diffMillis <= 0L -> ReminderStatus.DUE
      else -> ReminderStatus.UPCOMING
    }
  }
}

data class DoseRecordWithMedicine(
  val record: DoseRecord,
  val medicineName: String,
  val medicineNotes: String
)
