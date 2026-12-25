package com.example.data

import com.example.alarm.OneTimeAlarmScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class FiredAlarmResult(
  val medicine: Medicine,
  val originalDueAtMillis: Long,
  val notificationId: Int,
  val isSnoozeReminder: Boolean,
  val defaultSnoozeMinutes: Int,
  val todayGivenCount: Int = 0,
  val dailyTargetCount: Int = 0
)

data class GivenUndoToken(
  val recordId: Long,
  val medicineId: Long,
  val medicineName: String,
  val previousPendingAlarm: PendingAlarmState?,
  val newNextDueAt: Long?,
  val usedExactAlarm: Boolean,
  val scheduledNextAlarm: Boolean,
  val givenTodayCount: Int,
  val dailyTargetCount: Int
)

/**
 * Single source of truth coordinating Room persistence and the one-time alarm scheduler.
 */
class DoseTimerRepository(
  private val dao: DoseTimerDao,
  private val alarmScheduler: OneTimeAlarmScheduler,
  private val settingsDataStore: SettingsDataStore,
  private val cancelNotification: (Int) -> Unit = {},
  private val stopRingingAlarm: (Long) -> Unit = {}
) {
  val medicinesWithState: Flow<List<MedicineWithState>> = combine(
    dao.observeAllMedicines(),
    dao.observeAllDoseRecords(),
    dao.observeAllPendingAlarms()
  ) { medicines, records, pendingAlarms ->
    val recordsByMed = records.groupBy { it.medicineId }
    val alarmByMed = pendingAlarms.associateBy { it.medicineId }

    medicines.map { medicine ->
      val medRecords = recordsByMed[medicine.id].orEmpty()
      val givenRecords = medRecords.filter { it.status == DoseStatus.GIVEN }
      MedicineWithState(
        medicine = medicine,
        lastGivenRecord = givenRecords.firstOrNull(),
        lastAnyRecord = medRecords.firstOrNull(),
        pendingAlarm = alarmByMed[medicine.id],
        givenTimestamps = givenRecords.map { it.recordedAt }
      )
    }
  }

  val doseHistory: Flow<List<DoseRecordWithMedicine>> = combine(
    dao.observeAllDoseRecords(),
    dao.observeAllMedicines()
  ) { records, medicines ->
    val medMap = medicines.associateBy { it.id }
    records.mapNotNull { record ->
      val med = medMap[record.medicineId] ?: return@mapNotNull null
      DoseRecordWithMedicine(
        record = record,
        medicineName = med.name,
        medicineNotes = med.notes
      )
    }
  }

  val defaultSnoozeMinutes: Flow<Int> = settingsDataStore.defaultSnoozeMinutes
  val hasCompletedPermissionSetup: Flow<Boolean> = settingsDataStore.hasCompletedPermissionSetup

  suspend fun getMedicineById(id: Long): Medicine? = dao.getMedicineById(id)

  suspend fun getPendingAlarmByMedicineId(medicineId: Long): PendingAlarmState? =
    dao.getPendingAlarmByMedicineId(medicineId)

  suspend fun addMedicine(
    name: String,
    frequencyPerDay: Int,
    intervalMinutes: Int,
    notes: String,
    isActive: Boolean,
    initialReminderAtMillis: Long? = null,
    nowMillis: Long = System.currentTimeMillis()
  ): Long {
    val medicineId = dao.insertMedicine(
      Medicine(
        name = name.trim(),
        frequencyPerDay = frequencyPerDay,
        intervalMinutes = intervalMinutes.coerceAtLeast(1),
        notes = notes.trim(),
        isActive = isActive,
        createdAt = nowMillis
      )
    )

    if (isActive && initialReminderAtMillis != null && initialReminderAtMillis > nowMillis) {
      val alarmId = TimeUtils.allocateAlarmId(medicineId)
      val state = PendingAlarmState(
        medicineId = medicineId,
        nextDueAt = initialReminderAtMillis,
        uniqueNotificationOrAlarmId = alarmId,
        isAlarmArmed = true,
        isSnooze = false,
        snoozeAt = null,
        deliveredAt = null,
        isExplicitInitialReminder = true
      )
      dao.upsertPendingAlarm(state)
      alarmScheduler.scheduleOneTimeAlarm(
        medicineId = medicineId,
        triggerAtMillis = initialReminderAtMillis,
        alarmRequestCode = alarmId,
        isSnooze = false
      )
    }

    return medicineId
  }

  suspend fun updateMedicine(
    medicine: Medicine,
    initialReminderAtMillis: Long? = null,
    updateInitialReminder: Boolean = false,
    nowMillis: Long = System.currentTimeMillis()
  ) {
    val cleaned = medicine.copy(
      name = medicine.name.trim(),
      notes = medicine.notes.trim(),
      intervalMinutes = medicine.intervalMinutes.coerceAtLeast(1)
    )
    dao.updateMedicine(cleaned)

    val existingAlarm = dao.getPendingAlarmByMedicineId(cleaned.id)
    val baseAlarmId = existingAlarm?.uniqueNotificationOrAlarmId ?: TimeUtils.allocateAlarmId(cleaned.id)

    if (!cleaned.isActive) {
      alarmScheduler.cancelAllAlarmsForMedicine(cleaned.id, baseAlarmId)
      cancelNotification(baseAlarmId)
      if (existingAlarm != null) {
        dao.upsertPendingAlarm(
          existingAlarm.copy(
            isAlarmArmed = false,
            isSnooze = false,
            snoozeAt = null
          )
        )
      }
      return
    }

    if (updateInitialReminder && initialReminderAtMillis != null && initialReminderAtMillis > nowMillis) {
      alarmScheduler.cancelAllAlarmsForMedicine(cleaned.id, baseAlarmId)
      cancelNotification(baseAlarmId)
      dao.upsertPendingAlarm(
        PendingAlarmState(
          medicineId = cleaned.id,
          nextDueAt = initialReminderAtMillis,
          uniqueNotificationOrAlarmId = baseAlarmId,
          isAlarmArmed = true,
          isSnooze = false,
          snoozeAt = null,
          deliveredAt = null,
          isExplicitInitialReminder = true
        )
      )
      alarmScheduler.scheduleOneTimeAlarm(
        medicineId = cleaned.id,
        triggerAtMillis = initialReminderAtMillis,
        alarmRequestCode = baseAlarmId,
        isSnooze = false
      )
      return
    }

    // If medicine is active and currently has an armed non-explicit dose alarm derived from last GIVEN,
    // recompute that single one-time alarm using the newly edited interval — unless today's target is done.
    if (existingAlarm != null && !existingAlarm.isExplicitInitialReminder && !existingAlarm.isSnooze) {
      val givenTodayCount = dao.getGivenTimestampsForMedicine(cleaned.id)
        .count { TimeUtils.isSameDay(it, nowMillis) }
      val target = cleaned.frequencyPerDay.coerceAtLeast(0)
      if (target > 0 && givenTodayCount >= target) {
        alarmScheduler.cancelAllAlarmsForMedicine(cleaned.id, baseAlarmId)
        cancelNotification(baseAlarmId)
        stopRingingAlarm(cleaned.id)
        dao.deletePendingAlarmByMedicineId(cleaned.id)
        return
      }

      val lastGiven = dao.getLastRecordByStatus(cleaned.id, DoseStatus.GIVEN)
      if (lastGiven != null) {
        val newNextDueAt = TimeUtils.calculateNextDueAt(lastGiven.recordedAt, cleaned.intervalMinutes)
        alarmScheduler.cancelAllAlarmsForMedicine(cleaned.id, baseAlarmId)
        if (newNextDueAt > nowMillis) {
          cancelNotification(baseAlarmId)
          dao.upsertPendingAlarm(
            existingAlarm.copy(
              nextDueAt = newNextDueAt,
              isAlarmArmed = true,
              isSnooze = false,
              snoozeAt = null,
              deliveredAt = null
            )
          )
          alarmScheduler.scheduleOneTimeAlarm(
            medicineId = cleaned.id,
            triggerAtMillis = newNextDueAt,
            alarmRequestCode = baseAlarmId,
            isSnooze = false
          )
        } else {
          dao.upsertPendingAlarm(
            existingAlarm.copy(
              nextDueAt = newNextDueAt,
              isAlarmArmed = false,
              isSnooze = false,
              snoozeAt = null,
              deliveredAt = existingAlarm.deliveredAt ?: nowMillis
            )
          )
        }
      }
    }
  }

  suspend fun toggleActive(medicineId: Long, isActive: Boolean, nowMillis: Long = System.currentTimeMillis()) {
    val medicine = dao.getMedicineById(medicineId) ?: return
    dao.updateMedicine(medicine.copy(isActive = isActive))

    val existingAlarm = dao.getPendingAlarmByMedicineId(medicineId)
    val baseAlarmId = existingAlarm?.uniqueNotificationOrAlarmId ?: TimeUtils.allocateAlarmId(medicineId)

    if (!isActive) {
      alarmScheduler.cancelAllAlarmsForMedicine(medicineId, baseAlarmId)
      cancelNotification(baseAlarmId)
      stopRingingAlarm(medicineId)
      if (existingAlarm != null) {
        dao.upsertPendingAlarm(
          existingAlarm.copy(
            isAlarmArmed = false,
            isSnooze = false,
            snoozeAt = null
          )
        )
      }
    } else if (existingAlarm != null && existingAlarm.nextDueAt > nowMillis && existingAlarm.deliveredAt == null) {
      // Restore previously pending future one-time alarm when resumed
      dao.upsertPendingAlarm(
        existingAlarm.copy(
          isAlarmArmed = true,
          isSnooze = false,
          snoozeAt = null
        )
      )
      alarmScheduler.scheduleOneTimeAlarm(
        medicineId = medicineId,
        triggerAtMillis = existingAlarm.nextDueAt,
        alarmRequestCode = baseAlarmId,
        isSnooze = false
      )
    }
  }

  suspend fun deleteMedicine(medicineId: Long) {
    val existingAlarm = dao.getPendingAlarmByMedicineId(medicineId)
    val baseAlarmId = existingAlarm?.uniqueNotificationOrAlarmId ?: TimeUtils.allocateAlarmId(medicineId)
    alarmScheduler.cancelAllAlarmsForMedicine(medicineId, baseAlarmId)
    cancelNotification(baseAlarmId)
    stopRingingAlarm(medicineId)
    dao.deleteMedicineById(medicineId)
  }

  /**
   * CORE PRD ACTION: User taps GIVEN.
   * 1. Records exact tap timestamp as GIVEN.
   * 2. Cancels/replaces any prior pending or snooze alarm for this medicine.
   * 3. Computes nextDueAt = tapTimestamp + configured interval.
   * 4. Schedules exactly ONE single, one-time alarm.
   */
  suspend fun markGiven(
    medicineId: Long,
    tapTimestampMillis: Long = System.currentTimeMillis()
  ): GivenUndoToken? {
    val medicine = dao.getMedicineById(medicineId) ?: return null
    val previousState = dao.getPendingAlarmByMedicineId(medicineId)
    val baseAlarmId = previousState?.uniqueNotificationOrAlarmId ?: TimeUtils.allocateAlarmId(medicineId)

    // Cancel any existing dose/snooze alarm, stop ringing, and dismiss notification for this medicine only
    alarmScheduler.cancelAllAlarmsForMedicine(medicineId, baseAlarmId)
    cancelNotification(baseAlarmId)
    stopRingingAlarm(medicineId)

    val givenTodayBefore = dao.getGivenTimestampsForMedicine(medicineId)
      .count { TimeUtils.isSameDay(it, tapTimestampMillis) }
    val givenTodayAfter = givenTodayBefore + 1
    val dailyTarget = medicine.frequencyPerDay.coerceAtLeast(0)
    val isFinalDoseOfDay = dailyTarget > 0 && givenTodayAfter >= dailyTarget

    val record = DoseRecord(
      medicineId = medicineId,
      status = DoseStatus.GIVEN,
      recordedAt = tapTimestampMillis
    )

    if (isFinalDoseOfDay) {
      val recordId = dao.recordDoseAndDeleteAlarm(record)
      return GivenUndoToken(
        recordId = recordId,
        medicineId = medicineId,
        medicineName = medicine.name,
        previousPendingAlarm = previousState,
        newNextDueAt = null,
        usedExactAlarm = false,
        scheduledNextAlarm = false,
        givenTodayCount = givenTodayAfter,
        dailyTargetCount = dailyTarget
      )
    }

    val nextDueAt = TimeUtils.calculateNextDueAt(tapTimestampMillis, medicine.intervalMinutes)
    val newState = PendingAlarmState(
      medicineId = medicineId,
      nextDueAt = nextDueAt,
      uniqueNotificationOrAlarmId = baseAlarmId,
      isAlarmArmed = true,
      isSnooze = false,
      snoozeAt = null,
      deliveredAt = null,
      isExplicitInitialReminder = false
    )

    val recordId = dao.recordDoseAndReplaceAlarm(
      record = record,
      newState = newState
    )

    val usedExact = alarmScheduler.scheduleOneTimeAlarm(
      medicineId = medicineId,
      triggerAtMillis = nextDueAt,
      alarmRequestCode = baseAlarmId,
      isSnooze = false
    )

    return GivenUndoToken(
      recordId = recordId,
      medicineId = medicineId,
      medicineName = medicine.name,
      previousPendingAlarm = previousState,
      newNextDueAt = nextDueAt,
      usedExactAlarm = usedExact,
      scheduledNextAlarm = true,
      givenTodayCount = givenTodayAfter,
      dailyTargetCount = dailyTarget
    )
  }

  suspend fun undoGiven(token: GivenUndoToken, nowMillis: Long = System.currentTimeMillis()) {
    val baseAlarmId = token.previousPendingAlarm?.uniqueNotificationOrAlarmId
      ?: TimeUtils.allocateAlarmId(token.medicineId)

    alarmScheduler.cancelAllAlarmsForMedicine(token.medicineId, baseAlarmId)
    cancelNotification(baseAlarmId)

    dao.restorePreviousAlarmState(
      recordIdToDelete = token.recordId,
      medicineId = token.medicineId,
      previousState = token.previousPendingAlarm
    )

    val prev = token.previousPendingAlarm
    if (prev != null && prev.isAlarmArmed && prev.activeTriggerAt > nowMillis) {
      alarmScheduler.scheduleOneTimeAlarm(
        medicineId = token.medicineId,
        triggerAtMillis = prev.activeTriggerAt,
        alarmRequestCode = if (prev.isSnooze) prev.snoozeAlarmId else prev.uniqueNotificationOrAlarmId,
        isSnooze = prev.isSnooze
      )
    }
  }

  /**
   * Explicitly sets an initial one-time reminder (for setting up between doses or after skipping).
   */
  suspend fun setInitialReminderTime(
    medicineId: Long,
    triggerAtMillis: Long,
    nowMillis: Long = System.currentTimeMillis()
  ): Boolean {
    val medicine = dao.getMedicineById(medicineId) ?: return false
    if (!medicine.isActive || triggerAtMillis <= nowMillis) return false

    val existing = dao.getPendingAlarmByMedicineId(medicineId)
    val baseAlarmId = existing?.uniqueNotificationOrAlarmId ?: TimeUtils.allocateAlarmId(medicineId)

    alarmScheduler.cancelAllAlarmsForMedicine(medicineId, baseAlarmId)
    cancelNotification(baseAlarmId)

    val state = PendingAlarmState(
      medicineId = medicineId,
      nextDueAt = triggerAtMillis,
      uniqueNotificationOrAlarmId = baseAlarmId,
      isAlarmArmed = true,
      isSnooze = false,
      snoozeAt = null,
      deliveredAt = null,
      isExplicitInitialReminder = true
    )
    dao.upsertPendingAlarm(state)

    return alarmScheduler.scheduleOneTimeAlarm(
      medicineId = medicineId,
      triggerAtMillis = triggerAtMillis,
      alarmRequestCode = baseAlarmId,
      isSnooze = false
    )
  }

  /**
   * Creates a separate one-time snooze alarm. NEVER marks the dose as GIVEN.
   */
  suspend fun snoozeMedicine(
    medicineId: Long,
    snoozeMinutes: Int,
    nowMillis: Long = System.currentTimeMillis()
  ): Long? {
    val medicine = dao.getMedicineById(medicineId) ?: return null
    if (!medicine.isActive) return null

    val existing = dao.getPendingAlarmByMedicineId(medicineId)
    val baseAlarmId = existing?.uniqueNotificationOrAlarmId ?: TimeUtils.allocateAlarmId(medicineId)
    val originalDueAt = existing?.nextDueAt ?: nowMillis
    val snoozeAt = TimeUtils.calculateNextDueAt(nowMillis, snoozeMinutes.coerceAtLeast(1))

    alarmScheduler.cancelAllAlarmsForMedicine(medicineId, baseAlarmId)
    cancelNotification(baseAlarmId)
    stopRingingAlarm(medicineId)

    val snoozeState = PendingAlarmState(
      medicineId = medicineId,
      nextDueAt = originalDueAt,
      uniqueNotificationOrAlarmId = baseAlarmId,
      isAlarmArmed = true,
      isSnooze = true,
      snoozeAt = snoozeAt,
      deliveredAt = null,
      isExplicitInitialReminder = existing?.isExplicitInitialReminder ?: false
    )
    dao.upsertPendingAlarm(snoozeState)

    alarmScheduler.scheduleOneTimeAlarm(
      medicineId = medicineId,
      triggerAtMillis = snoozeAt,
      alarmRequestCode = snoozeState.snoozeAlarmId,
      isSnooze = true
    )
    return snoozeAt
  }

  /** Logs a dose as SKIPPED or MISSED without doubling or scheduling a repeating alarm. */
  suspend fun markNonGiven(
    medicineId: Long,
    status: DoseStatus,
    nowMillis: Long = System.currentTimeMillis()
  ): Long? {
    require(status == DoseStatus.SKIPPED || status == DoseStatus.MISSED)
    val existing = dao.getPendingAlarmByMedicineId(medicineId)
    val baseAlarmId = existing?.uniqueNotificationOrAlarmId ?: TimeUtils.allocateAlarmId(medicineId)

    alarmScheduler.cancelAllAlarmsForMedicine(medicineId, baseAlarmId)
    cancelNotification(baseAlarmId)
    stopRingingAlarm(medicineId)

    return dao.recordDoseAndDisarmAlarm(
      record = DoseRecord(
        medicineId = medicineId,
        status = status,
        recordedAt = nowMillis
      ),
      nowMillis = nowMillis
    )
  }

  suspend fun deleteDoseRecord(recordId: Long) {
    dao.deleteDoseRecordById(recordId)
  }

  /**
   * Called by AlarmReceiver when a one-time alarm fires.
   * Marks delivered, NEVER records GIVEN, NEVER schedules another alarm.
   */
  suspend fun handleAlarmFired(
    medicineId: Long,
    expectedTriggerAt: Long,
    isSnooze: Boolean,
    firedAtMillis: Long = System.currentTimeMillis()
  ): FiredAlarmResult? {
    val medicine = dao.getMedicineById(medicineId) ?: return null
    if (!medicine.isActive) return null

    val state = dao.getPendingAlarmByMedicineId(medicineId) ?: return null
    if (!state.isAlarmArmed) return null

    // Ignore stale broadcasts superseded by a newer alarm
    if (isSnooze != state.isSnooze) return null
    if (expectedTriggerAt > 0L && kotlin.math.abs(state.activeTriggerAt - expectedTriggerAt) > 10_000L) {
      return null
    }

    // Mark delivered — NEVER schedule another alarm, NEVER insert a GIVEN record
    dao.upsertPendingAlarm(
      state.copy(
        isAlarmArmed = false,
        isSnooze = false,
        snoozeAt = null,
        deliveredAt = firedAtMillis
      )
    )

    val defaultSnooze = settingsDataStore.getDefaultSnoozeMinutesOnce()
    val todayGiven = dao.getGivenTimestampsForMedicine(medicineId)
      .count { TimeUtils.isSameDay(it, firedAtMillis) }
    return FiredAlarmResult(
      medicine = medicine,
      originalDueAtMillis = state.nextDueAt,
      notificationId = state.uniqueNotificationOrAlarmId,
      isSnoozeReminder = isSnooze,
      defaultSnoozeMinutes = defaultSnooze,
      todayGivenCount = todayGiven,
      dailyTargetCount = medicine.frequencyPerDay.coerceAtLeast(0)
    )
  }

  /**
   * Called on BOOT_COMPLETED, MY_PACKAGE_REPLACED, TIME_SET, TIMEZONE_CHANGED.
   * Restores all undelivered future one-time alarms. Any undelivered alarm whose
   * trigger time already passed while the device was off is marked delivered and
   * returned so one overdue notification can be shown.
   */
  suspend fun restorePendingAlarms(nowMillis: Long = System.currentTimeMillis()): List<FiredAlarmResult> {
    val allStates = dao.getAllPendingAlarmsOnce()
    val defaultSnooze = settingsDataStore.getDefaultSnoozeMinutesOnce()
    val overdueNotifications = mutableListOf<FiredAlarmResult>()

    for (state in allStates) {
      val medicine = dao.getMedicineById(state.medicineId) ?: continue
      if (!medicine.isActive || !state.isAlarmArmed) continue

      val triggerAt = state.activeTriggerAt
      if (triggerAt > nowMillis) {
        alarmScheduler.scheduleOneTimeAlarm(
          medicineId = medicine.id,
          triggerAtMillis = triggerAt,
          alarmRequestCode = if (state.isSnooze) state.snoozeAlarmId else state.uniqueNotificationOrAlarmId,
          isSnooze = state.isSnooze
        )
      } else {
        // Missed while powered off: disarm & notify once (no auto-repeat, no GIVEN record)
        dao.upsertPendingAlarm(
          state.copy(
            isAlarmArmed = false,
            isSnooze = false,
            snoozeAt = null,
            deliveredAt = nowMillis
          )
        )
        overdueNotifications.add(
          FiredAlarmResult(
            medicine = medicine,
            originalDueAtMillis = state.nextDueAt,
            notificationId = state.uniqueNotificationOrAlarmId,
            isSnoozeReminder = state.isSnooze,
            defaultSnoozeMinutes = defaultSnooze
          )
        )
      }
    }

    return overdueNotifications
  }

  suspend fun setDefaultSnoozeMinutes(minutes: Int) {
    settingsDataStore.setDefaultSnoozeMinutes(minutes)
  }

  suspend fun setPermissionSetupCompleted(completed: Boolean) {
    settingsDataStore.setPermissionSetupCompleted(completed)
  }
}
