package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.OneTimeAlarmScheduler
import com.example.data.DoseStatus
import com.example.data.DoseTimerDatabase
import com.example.data.DoseTimerRepository
import com.example.data.ReminderStatus
import com.example.data.SettingsDataStore
import com.example.data.TimeUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private data class ScheduledAlarmCall(
  val medicineId: Long,
  val triggerAtMillis: Long,
  val alarmRequestCode: Int,
  val isSnooze: Boolean
)

private class FakeAlarmScheduler : OneTimeAlarmScheduler {
  val activeAlarms = mutableMapOf<Int, ScheduledAlarmCall>()
  val scheduleHistory = mutableListOf<ScheduledAlarmCall>()
  val canceledMedicines = mutableListOf<Long>()

  override fun scheduleOneTimeAlarm(
    medicineId: Long,
    triggerAtMillis: Long,
    alarmRequestCode: Int,
    isSnooze: Boolean
  ): Boolean {
    val call = ScheduledAlarmCall(medicineId, triggerAtMillis, alarmRequestCode, isSnooze)
    activeAlarms[alarmRequestCode] = call
    scheduleHistory.add(call)
    return true
  }

  override fun cancelAllAlarmsForMedicine(medicineId: Long, baseAlarmId: Int) {
    activeAlarms.remove(baseAlarmId)
    activeAlarms.remove(baseAlarmId + 1)
    canceledMedicines.add(medicineId)
  }

  override fun canScheduleExactAlarms(): Boolean = true
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DoseTimerRepositoryTest {
  private lateinit var context: Context
  private lateinit var database: DoseTimerDatabase
  private lateinit var scheduler: FakeAlarmScheduler
  private lateinit var repository: DoseTimerRepository

  private val baseTime = 1_798_000_000_000L // Deterministic base timestamp

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    database = Room.inMemoryDatabaseBuilder(context, DoseTimerDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    scheduler = FakeAlarmScheduler()
    repository = DoseTimerRepository(
      dao = database.doseTimerDao(),
      alarmScheduler = scheduler,
      settingsDataStore = SettingsDataStore(context)
    )
  }

  @After
  fun tearDown() {
    database.close()
  }

  @Test
  fun `full one-time alarm lifecycle matches PRD 9_20 to 11_20 to 11_45 to 1_45 rule`() = runTest {
    val dropId = repository.addMedicine(
      name = "Eye Drop A",
      frequencyPerDay = 6,
      intervalMinutes = 120,
      notes = "Left eye",
      isActive = true,
      nowMillis = baseTime
    )

    val t920 = baseTime
    val t1120 = t920 + 120 * TimeUtils.MILLIS_PER_MINUTE
    val t1145 = t920 + 145 * TimeUtils.MILLIS_PER_MINUTE
    val t145 = t1145 + 120 * TimeUtils.MILLIS_PER_MINUTE

    // Step 1: Tap GIVEN at 9:20 AM -> schedules one single alarm for 11:20 AM
    repository.markGiven(dropId, tapTimestampMillis = t920)
    assertEquals(1, scheduler.activeAlarms.size)
    val firstAlarm = scheduler.activeAlarms.values.single()
    assertEquals(t1120, firstAlarm.triggerAtMillis)
    assertFalse(firstAlarm.isSnooze)

    // Step 2: Alarm fires at 11:20 AM -> MUST NOT mark GIVEN, MUST NOT schedule another alarm
    val firedResult = repository.handleAlarmFired(
      medicineId = dropId,
      expectedTriggerAt = t1120,
      isSnooze = false,
      firedAtMillis = t1120
    )
    assertNotNull(firedResult)
    val historyAfterFire = repository.doseHistory.first()
    assertEquals(1, historyAfterFire.size) // Still only the 9:20 AM GIVEN record
    assertEquals(t920, historyAfterFire.single().record.recordedAt)
    val stateAfterFire = repository.getPendingAlarmByMedicineId(dropId)
    assertNotNull(stateAfterFire)
    assertFalse(stateAfterFire!!.isAlarmArmed)
    assertEquals(1, scheduler.scheduleHistory.size) // No automatic second alarm!

    // Step 3: Caregiver gives dose late at 11:45 AM -> schedules fresh one-time alarm for 1:45 PM
    repository.markGiven(dropId, tapTimestampMillis = t1145)
    assertEquals(2, scheduler.scheduleHistory.size)
    val secondAlarm = scheduler.activeAlarms.values.single()
    assertEquals(t145, secondAlarm.triggerAtMillis)
    assertEquals(2, repository.doseHistory.first().size)
  }

  @Test
  fun `four independent eye drops never affect each other when updated or paused`() = runTest {
    val dropA = repository.addMedicine("Eye Drop A", 6, 120, "Left", true, nowMillis = baseTime)
    val dropB = repository.addMedicine("Eye Drop B", 4, 180, "Right", true, nowMillis = baseTime)
    val dropC = repository.addMedicine("Eye Drop C", 2, 360, "Both", true, nowMillis = baseTime)
    val dropD = repository.addMedicine("Eye Drop D", 0, 90, "Left", true, nowMillis = baseTime)

    repository.markGiven(dropA, baseTime)
    repository.markGiven(dropB, baseTime)
    repository.markGiven(dropC, baseTime)
    repository.markGiven(dropD, baseTime)
    assertEquals(4, scheduler.activeAlarms.size)

    val bTriggerBefore = repository.getPendingAlarmByMedicineId(dropB)!!.nextDueAt
    val cTriggerBefore = repository.getPendingAlarmByMedicineId(dropC)!!.nextDueAt
    val dTriggerBefore = repository.getPendingAlarmByMedicineId(dropD)!!.nextDueAt

    // Pause drop A and delete drop D — B and C must remain untouched
    repository.toggleActive(dropA, isActive = false, nowMillis = baseTime + 5_000L)
    repository.deleteMedicine(dropD)

    assertEquals(2, scheduler.activeAlarms.size)
    assertEquals(bTriggerBefore, repository.getPendingAlarmByMedicineId(dropB)!!.nextDueAt)
    assertEquals(cTriggerBefore, repository.getPendingAlarmByMedicineId(dropC)!!.nextDueAt)
    assertTrue(repository.getPendingAlarmByMedicineId(dropB)!!.isAlarmArmed)
    assertTrue(repository.getPendingAlarmByMedicineId(dropC)!!.isAlarmArmed)
    assertFalse(repository.getPendingAlarmByMedicineId(dropA)!!.isAlarmArmed)
    assertNull(repository.getPendingAlarmByMedicineId(dropD))
  }

  @Test
  fun `snooze creates separate one-time alarm and does not mark dose as given`() = runTest {
    val dropId = repository.addMedicine("Eye Drop A", 6, 120, "", true, nowMillis = baseTime)
    repository.markGiven(dropId, baseTime)
    val originalDueAt = repository.getPendingAlarmByMedicineId(dropId)!!.nextDueAt

    val snoozeNow = originalDueAt
    val snoozeAt = repository.snoozeMedicine(dropId, snoozeMinutes = 15, nowMillis = snoozeNow)
    assertEquals(snoozeNow + 15 * TimeUtils.MILLIS_PER_MINUTE, snoozeAt)

    val state = repository.getPendingAlarmByMedicineId(dropId)!!
    assertTrue(state.isSnooze)
    assertTrue(state.isAlarmArmed)
    assertEquals(originalDueAt, state.nextDueAt) // Preserves original due time
    assertEquals(1, repository.doseHistory.first().size) // No extra GIVEN record
    assertEquals(1, scheduler.activeAlarms.size)
    assertTrue(scheduler.activeAlarms.values.single().isSnooze)
  }

  @Test
  fun `restorePendingAlarms reschedules future alarms and reports missed-while-off once`() = runTest {
    val futureDrop = repository.addMedicine("Future Drop", 4, 180, "", true, nowMillis = baseTime)
    val pastDrop = repository.addMedicine("Past Drop", 6, 120, "", true, nowMillis = baseTime)

    repository.markGiven(futureDrop, baseTime) // Due at +180m
    repository.markGiven(pastDrop, baseTime)   // Due at +120m

    // Simulate reboot at +150m: scheduler memory cleared, Room persists
    scheduler.activeAlarms.clear()
    val rebootTime = baseTime + 150 * TimeUtils.MILLIS_PER_MINUTE
    val overdue = repository.restorePendingAlarms(nowMillis = rebootTime)

    assertEquals(1, scheduler.activeAlarms.size)
    assertEquals(futureDrop, scheduler.activeAlarms.values.single().medicineId)
    assertEquals(1, overdue.size)
    assertEquals(pastDrop, overdue.single().medicine.id)
    assertFalse(repository.getPendingAlarmByMedicineId(pastDrop)!!.isAlarmArmed)
    assertEquals(DoseStatus.GIVEN, repository.doseHistory.first().first().record.status)
  }

  @Test
  fun `undoGiven deletes accidental record and restores prior alarm state`() = runTest {
    val dropId = repository.addMedicine("Eye Drop A", 6, 120, "", true, nowMillis = baseTime)
    val firstToken = repository.markGiven(dropId, baseTime)!!
    val firstDueAt = firstToken.newNextDueAt!!

    val accidentalTime = baseTime + 5 * TimeUtils.MILLIS_PER_MINUTE
    val secondToken = repository.markGiven(dropId, accidentalTime)!!
    assertEquals(2, repository.doseHistory.first().size)

    repository.undoGiven(secondToken, nowMillis = accidentalTime + 1_000L)
    assertEquals(1, repository.doseHistory.first().size)
    assertEquals(firstDueAt, repository.getPendingAlarmByMedicineId(dropId)!!.nextDueAt)
    assertEquals(firstDueAt, scheduler.activeAlarms.values.single().triggerAtMillis)
  }

  @Test
  fun `daily dose counter tracks given and remaining doses like 1_6 and 2_6`() = runTest {
    val dropId = repository.addMedicine(
      name = "Eye Drop A",
      frequencyPerDay = 6,
      intervalMinutes = 120,
      notes = "Left eye",
      isActive = true,
      nowMillis = baseTime
    )

    // Initially 0/6 (6 left)
    val initial = repository.medicinesWithState.first().single { it.medicine.id == dropId }
    assertEquals(0, initial.givenCountOnDay(baseTime))
    assertEquals(6, initial.remainingCountOnDay(baseTime))

    // After 1 GIVEN -> 1/6 (5 left)
    repository.markGiven(dropId, baseTime)
    val afterOne = repository.medicinesWithState.first().single { it.medicine.id == dropId }
    assertEquals(1, afterOne.givenCountOnDay(baseTime))
    assertEquals(5, afterOne.remainingCountOnDay(baseTime))

    // After alarm fires, fired payload carries 1/6 progress
    val dueAt = afterOne.pendingAlarm!!.nextDueAt
    val fired = repository.handleAlarmFired(dropId, dueAt, isSnooze = false, firedAtMillis = dueAt)
    assertNotNull(fired)
    assertEquals(1, fired!!.todayGivenCount)
    assertEquals(6, fired.dailyTargetCount)

    // After 2nd GIVEN -> 2/6 (4 left)
    repository.markGiven(dropId, baseTime + 5_000L)
    val afterTwo = repository.medicinesWithState.first().single { it.medicine.id == dropId }
    assertEquals(2, afterTwo.givenCountOnDay(baseTime))
    assertEquals(4, afterTwo.remainingCountOnDay(baseTime))
  }

  @Test
  fun `final dose of the day stops scheduling next alarm and undo restores prior alarm`() = runTest {
    val dropId = repository.addMedicine(
      name = "Eye Drop B",
      frequencyPerDay = 2,
      intervalMinutes = 360,
      notes = "Right eye",
      isActive = true,
      nowMillis = baseTime
    )

    // First dose (1/2) -> schedules one-time alarm for +6 hours
    val firstToken = repository.markGiven(dropId, baseTime)!!
    assertTrue(firstToken.scheduledNextAlarm)
    assertNotNull(firstToken.newNextDueAt)
    val firstDueAt = firstToken.newNextDueAt!!
    assertEquals(1, scheduler.activeAlarms.size)

    // Second (final) dose (2/2) -> MUST NOT schedule another alarm and deletes pending alarm
    val secondDoseTime = baseTime + 10 * TimeUtils.MILLIS_PER_MINUTE
    val secondToken = repository.markGiven(dropId, secondDoseTime)!!
    assertFalse(secondToken.scheduledNextAlarm)
    assertNull(secondToken.newNextDueAt)
    assertEquals(2, secondToken.givenTodayCount)
    assertEquals(2, secondToken.dailyTargetCount)
    assertTrue(scheduler.activeAlarms.isEmpty())
    assertNull(repository.getPendingAlarmByMedicineId(dropId))

    val afterFinal = repository.medicinesWithState.first().single { it.medicine.id == dropId }
    assertEquals(ReminderStatus.COMPLETED_TODAY, afterFinal.deriveStatus(secondDoseTime))
    assertEquals(0, afterFinal.remainingCountOnDay(secondDoseTime))

    // Undo final dose -> restores the pending alarm from dose 1/2
    repository.undoGiven(secondToken, nowMillis = secondDoseTime + 1_000L)
    assertEquals(1, scheduler.activeAlarms.size)
    assertEquals(firstDueAt, scheduler.activeAlarms.values.single().triggerAtMillis)
    assertEquals(firstDueAt, repository.getPendingAlarmByMedicineId(dropId)!!.nextDueAt)
  }
}
