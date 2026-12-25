package com.example

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AlarmOff
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.alarm.ActiveAlarmPayload
import com.example.alarm.AlarmRingingService
import com.example.data.SettingsDataStore
import com.example.data.TimeUtils
import com.example.ui.theme.DoseTimerTheme
import com.example.ui.theme.MonoTimestampStyle
import kotlinx.coroutines.launch

/**
 * Full-screen ringing alarm activity displayed over the lock screen when a one-time
 * medicine or eye-drop alarm fires.
 *
 * CRITICAL PRD RULES:
 * - Tapping Stop Alarm silences ringing ONLY (never logs GIVEN, never schedules another alarm).
 * - Tapping Snooze silences ringing and schedules one separate one-time snooze alarm.
 * - Tapping GIVEN silences ringing, logs the exact timestamp, and schedules ONE next alarm.
 */
class AlarmRingingActivity : ComponentActivity() {

  companion object {
    fun createIntent(context: Context, payload: ActiveAlarmPayload): Intent {
      return Intent(context, AlarmRingingActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
          Intent.FLAG_ACTIVITY_SINGLE_TOP or
          Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(AlarmRingingService.EXTRA_MEDICINE_ID, payload.medicineId)
        putExtra(AlarmRingingService.EXTRA_MEDICINE_NAME, payload.medicineName)
        putExtra(AlarmRingingService.EXTRA_NOTES, payload.notes)
        putExtra(AlarmRingingService.EXTRA_INTERVAL_MINUTES, payload.intervalMinutes)
        putExtra(AlarmRingingService.EXTRA_ORIGINAL_DUE_AT, payload.originalDueAtMillis)
        putExtra(AlarmRingingService.EXTRA_NOTIFICATION_ID, payload.notificationId)
        putExtra(AlarmRingingService.EXTRA_IS_SNOOZE, payload.isSnoozeReminder)
        putExtra(AlarmRingingService.EXTRA_DEFAULT_SNOOZE_MINUTES, payload.defaultSnoozeMinutes)
        putExtra(AlarmRingingService.EXTRA_TODAY_GIVEN_COUNT, payload.todayGivenCount)
        putExtra(AlarmRingingService.EXTRA_DAILY_TARGET_COUNT, payload.dailyTargetCount)
        putExtra(AlarmRingingService.EXTRA_IS_TEST_ALARM, payload.isTestAlarm)
      }
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    configureLockScreenWindow()
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val fallbackPayload = extractPayload(intent)
    val app = application as DoseTimerApplication

    setContent {
      DoseTimerTheme(darkTheme = true) {
        val activeFromService by AlarmRingingService.activeAlarm.collectAsStateWithLifecycle()
        val payload = activeFromService ?: fallbackPayload

        if (payload == null) {
          finish()
          return@DoseTimerTheme
        }

        AlarmRingingScreen(
          payload = payload,
          onMarkGiven = {
            AlarmRingingService.stopAlarm(this)
            if (!payload.isTestAlarm && payload.medicineId > 0L) {
              lifecycleScope.launch {
                app.repository.markGiven(payload.medicineId, System.currentTimeMillis())
                finishAndRemoveTask()
              }
            } else {
              finishAndRemoveTask()
            }
          },
          onSnooze = {
            AlarmRingingService.stopAlarm(this)
            if (!payload.isTestAlarm && payload.medicineId > 0L) {
              lifecycleScope.launch {
                app.repository.snoozeMedicine(
                  medicineId = payload.medicineId,
                  snoozeMinutes = payload.defaultSnoozeMinutes,
                  nowMillis = System.currentTimeMillis()
                )
                finishAndRemoveTask()
              }
            } else {
              finishAndRemoveTask()
            }
          },
          onStopAlarmOnly = {
            AlarmRingingService.stopAlarm(this)
            finishAndRemoveTask()
          }
        )
      }
    }
  }

  private fun configureLockScreenWindow() {
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(true)
      setTurnScreenOn(true)
      val keyguard = getSystemService(KeyguardManager::class.java)
      keyguard?.requestDismissKeyguard(this, null)
    } else {
      @Suppress("DEPRECATION")
      window.addFlags(
        WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
          WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
          WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
      )
    }
  }

  private fun extractPayload(intent: Intent?): ActiveAlarmPayload? {
    val name = intent?.getStringExtra(AlarmRingingService.EXTRA_MEDICINE_NAME) ?: return null
    return ActiveAlarmPayload(
      medicineId = intent.getLongExtra(AlarmRingingService.EXTRA_MEDICINE_ID, -1L),
      medicineName = name,
      notes = intent.getStringExtra(AlarmRingingService.EXTRA_NOTES).orEmpty(),
      intervalMinutes = intent.getIntExtra(AlarmRingingService.EXTRA_INTERVAL_MINUTES, 120),
      originalDueAtMillis = intent.getLongExtra(
        AlarmRingingService.EXTRA_ORIGINAL_DUE_AT,
        System.currentTimeMillis()
      ),
      notificationId = intent.getIntExtra(AlarmRingingService.EXTRA_NOTIFICATION_ID, 0),
      isSnoozeReminder = intent.getBooleanExtra(AlarmRingingService.EXTRA_IS_SNOOZE, false),
      defaultSnoozeMinutes = intent.getIntExtra(
        AlarmRingingService.EXTRA_DEFAULT_SNOOZE_MINUTES,
        SettingsDataStore.DEFAULT_SNOOZE_MINUTES
      ),
      todayGivenCount = intent.getIntExtra(AlarmRingingService.EXTRA_TODAY_GIVEN_COUNT, 0),
      dailyTargetCount = intent.getIntExtra(AlarmRingingService.EXTRA_DAILY_TARGET_COUNT, 0),
      isTestAlarm = intent.getBooleanExtra(AlarmRingingService.EXTRA_IS_TEST_ALARM, false)
    )
  }
}

@Composable
private fun AlarmRingingScreen(
  payload: ActiveAlarmPayload,
  onMarkGiven: () -> Unit,
  onSnooze: () -> Unit,
  onStopAlarmOnly: () -> Unit
) {
  val infiniteTransition = rememberInfiniteTransition(label = "alarm_pulse")
  val pulseScale by infiniteTransition.animateFloat(
    initialValue = 0.92f,
    targetValue = 1.12f,
    animationSpec = infiniteRepeatable(
      animation = tween(750, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "pulse_scale"
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background
          )
        )
      )
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .padding(horizontal = 24.dp, vertical = 28.dp),
    contentAlignment = Alignment.Center
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 460.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Top label
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
          Text(
            text = when {
              payload.isTestAlarm -> "TEST ALARM"
              payload.isSnoozeReminder -> "SNOOZED ALARM"
              else -> "TIME FOR DOSE"
            },
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
          )
        }
        Spacer(Modifier.height(14.dp))
        Text(
          text = TimeUtils.formatTime(payload.originalDueAtMillis),
          style = MonoTimestampStyle.copy(fontSize = 36.sp, fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onBackground
        )
      }

      // Center pulsing icon + medicine info
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
          Box(
            modifier = Modifier
              .size(136.dp)
              .scale(pulseScale)
              .background(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                shape = CircleShape
              )
          )
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(92.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Outlined.Alarm,
                contentDescription = "Alarm ringing",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(46.dp)
              )
            }
          }
        }

        Spacer(Modifier.height(28.dp))
        Text(
          text = payload.medicineName,
          style = MaterialTheme.typography.displaySmall,
          color = MaterialTheme.colorScheme.onBackground,
          textAlign = TextAlign.Center
        )
        if (payload.notes.isNotBlank()) {
          Spacer(Modifier.height(8.dp))
          Text(
            text = payload.notes,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
          )
        }
        Spacer(Modifier.height(12.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
          ) {
            Text(
              text = "Every ${TimeUtils.formatInterval(payload.intervalMinutes)}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
          }
          if (!payload.isTestAlarm && payload.dailyTargetCount > 0) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            ) {
              Text(
                text = "${payload.todayGivenCount}/${payload.dailyTargetCount} today",
                style = MonoTimestampStyle.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
              )
            }
          }
        }
      }

      // Action buttons
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        if (!payload.isTestAlarm) {
          Button(
            onClick = onMarkGiven,
            modifier = Modifier
              .fillMaxWidth()
              .height(64.dp)
              .testTag("alarm_given_button"),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary
            )
          ) {
            Icon(
              imageVector = Icons.Outlined.Check,
              contentDescription = null,
              modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
              text = "GIVEN",
              style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.2.sp)
            )
          }

          OutlinedButton(
            onClick = onSnooze,
            modifier = Modifier
              .fillMaxWidth()
              .height(54.dp)
              .testTag("alarm_snooze_button"),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
          ) {
            Icon(
              imageVector = Icons.Outlined.Snooze,
              contentDescription = null,
              modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "Snooze ${payload.defaultSnoozeMinutes} min",
              style = MaterialTheme.typography.labelLarge
            )
          }
        }

        TextButton(
          onClick = onStopAlarmOnly,
          modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("alarm_stop_button")
        ) {
          Icon(
            imageVector = Icons.Outlined.AlarmOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = if (payload.isTestAlarm) "Stop test alarm" else "Stop alarm (don't mark given)",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }
  }
}
