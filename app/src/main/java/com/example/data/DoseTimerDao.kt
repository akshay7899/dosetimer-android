package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DoseTimerDao {
  @Query("SELECT * FROM medicines ORDER BY isActive DESC, createdAt ASC")
  fun observeAllMedicines(): Flow<List<Medicine>>

  @Query("SELECT * FROM medicines WHERE id = :medicineId LIMIT 1")
  suspend fun getMedicineById(medicineId: Long): Medicine?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMedicine(medicine: Medicine): Long

  @Update
  suspend fun updateMedicine(medicine: Medicine)

  @Query("DELETE FROM medicines WHERE id = :medicineId")
  suspend fun deleteMedicineById(medicineId: Long)

  @Query("SELECT * FROM dose_records ORDER BY recordedAt DESC")
  fun observeAllDoseRecords(): Flow<List<DoseRecord>>

  @Query("SELECT * FROM dose_records WHERE medicineId = :medicineId AND status = :status ORDER BY recordedAt DESC LIMIT 1")
  suspend fun getLastRecordByStatus(medicineId: Long, status: DoseStatus): DoseRecord?

  @Query("SELECT recordedAt FROM dose_records WHERE medicineId = :medicineId AND status = 'GIVEN' ORDER BY recordedAt DESC")
  suspend fun getGivenTimestampsForMedicine(medicineId: Long): List<Long>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertDoseRecord(record: DoseRecord): Long

  @Query("DELETE FROM dose_records WHERE id = :recordId")
  suspend fun deleteDoseRecordById(recordId: Long)

  @Query("SELECT * FROM pending_alarm_states")
  fun observeAllPendingAlarms(): Flow<List<PendingAlarmState>>

  @Query("SELECT * FROM pending_alarm_states")
  suspend fun getAllPendingAlarmsOnce(): List<PendingAlarmState>

  @Query("SELECT * FROM pending_alarm_states WHERE medicineId = :medicineId LIMIT 1")
  suspend fun getPendingAlarmByMedicineId(medicineId: Long): PendingAlarmState?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPendingAlarm(state: PendingAlarmState)

  @Query("DELETE FROM pending_alarm_states WHERE medicineId = :medicineId")
  suspend fun deletePendingAlarmByMedicineId(medicineId: Long)

  @Transaction
  suspend fun recordDoseAndReplaceAlarm(
    record: DoseRecord,
    newState: PendingAlarmState
  ): Long {
    val recordId = insertDoseRecord(record)
    upsertPendingAlarm(newState)
    return recordId
  }

  @Transaction
  suspend fun recordDoseAndDeleteAlarm(record: DoseRecord): Long {
    val recordId = insertDoseRecord(record)
    deletePendingAlarmByMedicineId(record.medicineId)
    return recordId
  }

  @Transaction
  suspend fun recordDoseAndDisarmAlarm(
    record: DoseRecord,
    nowMillis: Long
  ): Long {
    val recordId = insertDoseRecord(record)
    val existing = getPendingAlarmByMedicineId(record.medicineId)
    if (existing != null) {
      upsertPendingAlarm(
        existing.copy(
          isAlarmArmed = false,
          isSnooze = false,
          snoozeAt = null,
          deliveredAt = nowMillis
        )
      )
    }
    return recordId
  }

  @Transaction
  suspend fun restorePreviousAlarmState(
    recordIdToDelete: Long,
    medicineId: Long,
    previousState: PendingAlarmState?
  ) {
    deleteDoseRecordById(recordIdToDelete)
    if (previousState != null) {
      upsertPendingAlarm(previousState)
    } else {
      deletePendingAlarmByMedicineId(medicineId)
    }
  }
}
