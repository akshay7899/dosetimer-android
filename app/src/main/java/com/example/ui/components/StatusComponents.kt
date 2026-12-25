package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DoseStatus
import com.example.data.ReminderStatus
import com.example.ui.theme.DoseTimerStatus
import java.util.Calendar

@Composable
fun ReminderStatusBadge(
  status: ReminderStatus,
  modifier: Modifier = Modifier
) {
  val palette = DoseTimerStatus
  val (label, icon, tone) = when (status) {
    ReminderStatus.OVERDUE -> Triple("Overdue", Icons.Outlined.ErrorOutline, palette.overdue)
    ReminderStatus.DUE -> Triple("Due Now", Icons.Outlined.Alarm, palette.due)
    ReminderStatus.SNOOZED -> Triple("Snoozed", Icons.Outlined.Snooze, palette.snoozed)
    ReminderStatus.UPCOMING -> Triple("Upcoming", Icons.Outlined.Schedule, palette.upcoming)
    ReminderStatus.NOT_STARTED -> Triple("Ready", Icons.Outlined.CheckCircle, palette.paused)
    ReminderStatus.COMPLETED_TODAY -> Triple("Done today", Icons.Outlined.CheckCircle, palette.given)
    ReminderStatus.PAUSED -> Triple("Paused", Icons.Outlined.PauseCircle, palette.paused)
  }

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(999.dp),
    color = tone.background
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tone.foreground,
        modifier = Modifier.size(14.dp)
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = tone.foreground
      )
    }
  }
}

@Composable
fun DoseRecordStatusBadge(
  status: DoseStatus,
  modifier: Modifier = Modifier
) {
  val palette = DoseTimerStatus
  val (icon, tone) = when (status) {
    DoseStatus.GIVEN -> Icons.Outlined.CheckCircle to palette.given
    DoseStatus.MISSED -> Icons.Outlined.ErrorOutline to palette.overdue
    DoseStatus.SKIPPED -> Icons.Outlined.Close to palette.due
  }

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(999.dp),
    color = tone.background
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tone.foreground,
        modifier = Modifier.size(13.dp)
      )
      Text(
        text = status.label.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = tone.foreground
      )
    }
  }
}

@Composable
fun ReliabilityBanner(
  status: ReliabilityStatus,
  onRequestNotifications: () -> Unit,
  onOpenExactAlarmSettings: () -> Unit,
  onOpenSettingsTab: () -> Unit,
  modifier: Modifier = Modifier
) {
  if (!status.needsUrgentAttention) return
  val tone = DoseTimerStatus.due
  val icon: ImageVector = if (!status.notificationsEnabled) {
    Icons.Rounded.NotificationsOff
  } else {
    Icons.Outlined.WarningAmber
  }
  val title = if (!status.notificationsEnabled) {
    "Notifications are off"
  } else {
    "Exact alarms recommended"
  }
  val body = if (!status.notificationsEnabled) {
    "Allow notifications so one-time medicine reminders can alert you on time."
  } else {
    "Enable Alarms & reminders so dose alerts fire at the exact calculated minute."
  }
  val cta = if (!status.notificationsEnabled) "Allow" else "Enable"

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = tone.background,
    border = BorderStroke(1.dp, tone.foreground.copy(alpha = 0.2f))
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tone.foreground,
        modifier = Modifier.size(22.dp)
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = tone.foreground
        )
        Spacer(Modifier.height(2.dp))
        Text(
          text = body,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
        )
      }
      TextButton(
        onClick = {
          when {
            !status.notificationsEnabled -> onRequestNotifications()
            !status.exactAlarmsEnabled -> onOpenExactAlarmSettings()
            else -> onOpenSettingsTab()
          }
        },
        colors = ButtonDefaults.textButtonColors(contentColor = tone.foreground)
      ) {
        Text(cta, style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@Composable
fun MedicalSafetyFooter(modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Icon(
        imageVector = Icons.Outlined.HealthAndSafety,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
          .padding(top = 1.dp)
          .size(18.dp)
      )
      Text(
        text = stringResource(R.string.medical_safety_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderTimePickerDialog(
  title: String,
  initialHour: Int? = null,
  initialMinute: Int? = null,
  onDismiss: () -> Unit,
  onConfirm: (hour: Int, minute: Int) -> Unit
) {
  val defaultCal = Calendar.getInstance().apply {
    add(Calendar.MINUTE, 30)
  }
  val state = rememberTimePickerState(
    initialHour = initialHour ?: defaultCal.get(Calendar.HOUR_OF_DAY),
    initialMinute = initialMinute ?: defaultCal.get(Calendar.MINUTE),
    is24Hour = false
  )

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(title, style = MaterialTheme.typography.titleLarge)
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Text(
          text = "Schedules one single one-time reminder. It will not repeat automatically.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        TimePicker(state = state)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
    confirmButton = {
      TextButton(onClick = { onConfirm(state.hour, state.minute) }) {
        Text("Set Reminder")
      }
    }
  )
}
