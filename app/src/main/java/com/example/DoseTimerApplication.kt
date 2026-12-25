package com.example

import android.app.Application
import com.example.alarm.AlarmRingingService
import com.example.alarm.AndroidOneTimeAlarmScheduler
import com.example.alarm.NotificationHelper
import com.example.data.DoseTimerDatabase
import com.example.data.DoseTimerRepository
import com.example.data.SettingsDataStore

class DoseTimerApplication : Application() {
  val database: DoseTimerDatabase by lazy { DoseTimerDatabase.getInstance(this) }
  val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(this) }
  val alarmScheduler: AndroidOneTimeAlarmScheduler by lazy { AndroidOneTimeAlarmScheduler(this) }
  val repository: DoseTimerRepository by lazy {
    DoseTimerRepository(
      dao = database.doseTimerDao(),
      alarmScheduler = alarmScheduler,
      settingsDataStore = settingsDataStore,
      cancelNotification = { notificationId ->
        NotificationHelper.cancelNotification(this, notificationId)
      },
      stopRingingAlarm = { medicineId ->
        AlarmRingingService.stopAlarm(this, medicineId)
      }
    )
  }

  override fun onCreate() {
    super.onCreate()
    NotificationHelper.createNotificationChannel(this)
  }
}
