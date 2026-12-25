package com.example.alarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import com.example.AlarmRingingActivity
import com.example.data.SettingsDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveAlarmPayload(
  val medicineId: Long,
  val medicineName: String,
  val notes: String,
  val intervalMinutes: Int,
  val originalDueAtMillis: Long,
  val notificationId: Int,
  val isSnoozeReminder: Boolean,
  val defaultSnoozeMinutes: Int,
  val todayGivenCount: Int,
  val dailyTargetCount: Int,
  val isTestAlarm: Boolean = false
)

/**
 * Foreground service that loops the device's alarm ringtone on USAGE_ALARM,
 * vibrates continuously, holds a WakeLock (with safety timeout), and posts a
 * CATEGORY_ALARM full-screen notification so the phone rings just like a real alarm clock.
 */
class AlarmRingingService : Service() {

  companion object {
    const val ACTION_START_ALARM = "com.example.action.START_RINGING_ALARM"
    const val ACTION_STOP_ALARM = "com.example.action.STOP_RINGING_ALARM"

    const val EXTRA_MEDICINE_ID = "extra_medicine_id"
    const val EXTRA_MEDICINE_NAME = "extra_medicine_name"
    const val EXTRA_NOTES = "extra_notes"
    const val EXTRA_INTERVAL_MINUTES = "extra_interval_minutes"
    const val EXTRA_ORIGINAL_DUE_AT = "extra_original_due_at"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val EXTRA_DEFAULT_SNOOZE_MINUTES = "extra_default_snooze_minutes"
    const val EXTRA_TODAY_GIVEN_COUNT = "extra_today_given_count"
    const val EXTRA_DAILY_TARGET_COUNT = "extra_daily_target_count"
    const val EXTRA_IS_TEST_ALARM = "extra_is_test_alarm"

    private const val FOREGROUND_ALARM_NOTIFICATION_ID = 777001
    private const val AUTO_STOP_TIMEOUT_MS = 10 * 60 * 1000L // 10 minutes safety cap

    private val _activeAlarm = MutableStateFlow<ActiveAlarmPayload?>(null)
    val activeAlarm: StateFlow<ActiveAlarmPayload?> = _activeAlarm.asStateFlow()

    fun startAlarm(context: Context, payload: ActiveAlarmPayload) {
      val intent = Intent(context, AlarmRingingService::class.java).apply {
        action = ACTION_START_ALARM
        putExtra(EXTRA_MEDICINE_ID, payload.medicineId)
        putExtra(EXTRA_MEDICINE_NAME, payload.medicineName)
        putExtra(EXTRA_NOTES, payload.notes)
        putExtra(EXTRA_INTERVAL_MINUTES, payload.intervalMinutes)
        putExtra(EXTRA_ORIGINAL_DUE_AT, payload.originalDueAtMillis)
        putExtra(EXTRA_NOTIFICATION_ID, payload.notificationId)
        putExtra(EXTRA_IS_SNOOZE, payload.isSnoozeReminder)
        putExtra(EXTRA_DEFAULT_SNOOZE_MINUTES, payload.defaultSnoozeMinutes)
        putExtra(EXTRA_TODAY_GIVEN_COUNT, payload.todayGivenCount)
        putExtra(EXTRA_DAILY_TARGET_COUNT, payload.dailyTargetCount)
        putExtra(EXTRA_IS_TEST_ALARM, payload.isTestAlarm)
      }
      ContextCompat.startForegroundService(context, intent)
    }

    fun stopAlarm(context: Context, medicineId: Long? = null) {
      val current = _activeAlarm.value
      if (medicineId != null && current != null && current.medicineId != medicineId) {
        return
      }
      if (current == null) {
        // Still make sure service is not lingering
        return
      }
      val intent = Intent(context, AlarmRingingService::class.java).apply {
        action = ACTION_STOP_ALARM
      }
      runCatching { context.startService(intent) }
    }
  }

  private var mediaPlayer: MediaPlayer? = null
  private var vibrator: Vibrator? = null
  private var wakeLock: PowerManager.WakeLock? = null
  private var audioFocusRequest: AudioFocusRequest? = null
  private val handler = Handler(Looper.getMainLooper())
  private val autoStopRunnable = Runnable {
    stopAlarmAndSelf()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP_ALARM -> {
        stopAlarmAndSelf()
        return START_NOT_STICKY
      }
      ACTION_START_ALARM -> {
        val payload = extractPayload(intent) ?: run {
          stopAlarmAndSelf()
          return START_NOT_STICKY
        }
        _activeAlarm.value = payload

        val notification = NotificationHelper.buildRingingAlarmNotification(
          context = this,
          payload = payload
        )
        startForeground(FOREGROUND_ALARM_NOTIFICATION_ID, notification)

        acquireWakeLock()
        startRingtone()
        startVibration()

        // Launch full-screen ringing activity directly if allowed
        launchRingingActivity(payload)

        handler.removeCallbacks(autoStopRunnable)
        handler.postDelayed(autoStopRunnable, AUTO_STOP_TIMEOUT_MS)
      }
    }
    return START_NOT_STICKY
  }

  private fun extractPayload(intent: Intent): ActiveAlarmPayload? {
    val medicineName = intent.getStringExtra(EXTRA_MEDICINE_NAME) ?: return null
    return ActiveAlarmPayload(
      medicineId = intent.getLongExtra(EXTRA_MEDICINE_ID, -1L),
      medicineName = medicineName,
      notes = intent.getStringExtra(EXTRA_NOTES).orEmpty(),
      intervalMinutes = intent.getIntExtra(EXTRA_INTERVAL_MINUTES, 120),
      originalDueAtMillis = intent.getLongExtra(EXTRA_ORIGINAL_DUE_AT, System.currentTimeMillis()),
      notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, FOREGROUND_ALARM_NOTIFICATION_ID),
      isSnoozeReminder = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false),
      defaultSnoozeMinutes = intent.getIntExtra(
        EXTRA_DEFAULT_SNOOZE_MINUTES,
        SettingsDataStore.DEFAULT_SNOOZE_MINUTES
      ),
      todayGivenCount = intent.getIntExtra(EXTRA_TODAY_GIVEN_COUNT, 0),
      dailyTargetCount = intent.getIntExtra(EXTRA_DAILY_TARGET_COUNT, 0),
      isTestAlarm = intent.getBooleanExtra(EXTRA_IS_TEST_ALARM, false)
    )
  }

  private fun launchRingingActivity(payload: ActiveAlarmPayload) {
    runCatching {
      val activityIntent = AlarmRingingActivity.createIntent(this, payload)
      startActivity(activityIntent)
    }
  }

  private fun acquireWakeLock() {
    runCatching {
      if (wakeLock == null) {
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm?.newWakeLock(
          PowerManager.PARTIAL_WAKE_LOCK,
          "dosetimer:alarm_ringing_wakelock"
        )?.apply {
          setReferenceCounted(false)
        }
      }
      wakeLock?.acquire(AUTO_STOP_TIMEOUT_MS + 10_000L)
    }
  }

  private fun startRingtone() {
    stopRingtone()
    requestAlarmAudioFocus()

    val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
      ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
      ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

    val audioAttributes = AudioAttributes.Builder()
      .setUsage(AudioAttributes.USAGE_ALARM)
      .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
      .build()

    runCatching {
      mediaPlayer = MediaPlayer().apply {
        setAudioAttributes(audioAttributes)
        setDataSource(this@AlarmRingingService, alarmUri)
        isLooping = true
        setVolume(1.0f, 1.0f)
        prepare()
        start()
      }
    }.onFailure {
      // Fallback to default notification sound if alarm URI fails on a specific ROM
      runCatching {
        val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        mediaPlayer = MediaPlayer().apply {
          setAudioAttributes(audioAttributes)
          setDataSource(this@AlarmRingingService, fallbackUri)
          isLooping = true
          prepare()
          start()
        }
      }
    }
  }

  private fun requestAlarmAudioFocus() {
    runCatching {
      val audioManager = getSystemService(AudioManager::class.java) ?: return
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val attrs = AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_ALARM)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
          .setAudioAttributes(attrs)
          .build()
        audioFocusRequest = req
        audioManager.requestAudioFocus(req)
      }
    }
  }

  private fun abandonAlarmAudioFocus() {
    runCatching {
      val audioManager = getSystemService(AudioManager::class.java) ?: return
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        audioFocusRequest = null
      }
    }
  }

  private fun startVibration() {
    stopVibration()
    runCatching {
      vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        getSystemService(VibratorManager::class.java)?.defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
      }
      val pattern = longArrayOf(0, 700, 350, 700, 600)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
      } else {
        @Suppress("DEPRECATION")
        vibrator?.vibrate(pattern, 0)
      }
    }
  }

  private fun stopRingtone() {
    runCatching {
      mediaPlayer?.let {
        if (it.isPlaying) it.stop()
        it.reset()
        it.release()
      }
    }
    mediaPlayer = null
    abandonAlarmAudioFocus()
  }

  private fun stopVibration() {
    runCatching { vibrator?.cancel() }
    vibrator = null
  }

  private fun releaseWakeLock() {
    runCatching {
      if (wakeLock?.isHeld == true) {
        wakeLock?.release()
      }
    }
    wakeLock = null
  }

  private fun stopAlarmAndSelf() {
    handler.removeCallbacks(autoStopRunnable)
    stopRingtone()
    stopVibration()
    releaseWakeLock()
    _activeAlarm.value = null
    stopForeground(STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  override fun onDestroy() {
    handler.removeCallbacks(autoStopRunnable)
    stopRingtone()
    stopVibration()
    releaseWakeLock()
    _activeAlarm.value = null
    super.onDestroy()
  }
}
