package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AlarmOn
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhonelinkRing
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.DoseTimerStatus

/**
 * First-launch guided permission setup dialog so new users can enable
 * Notifications, Exact Alarms, Full-screen Ringing Alarms, and Battery Optimization
 * right away without hunting through Settings.
 */
@Composable
fun PermissionSetupDialog(
  status: ReliabilityStatus,
  onRequestNotifications: () -> Unit,
  onOpenExactAlarmSettings: () -> Unit,
  onOpenFullScreenIntentSettings: () -> Unit,
  onOpenBatterySettings: () -> Unit,
  onDone: () -> Unit
) {
  val palette = DoseTimerStatus

  val nextMissingAction: Pair<String, () -> Unit>? = when {
    !status.notificationsEnabled -> "Allow Notifications" to onRequestNotifications
    !status.exactAlarmsEnabled -> "Enable Exact Alarms" to onOpenExactAlarmSettings
    !status.fullScreenIntentEnabled -> "Allow Full-Screen Alarm" to onOpenFullScreenIntentSettings
    !status.batteryOptimizationIgnored -> "Open Battery Settings" to onOpenBatterySettings
    else -> null
  }

  Dialog(
    onDismissRequest = onDone,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 24.dp),
      shape = MaterialTheme.shapes.extraLarge,
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      tonalElevation = 6.dp
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(22.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(46.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Outlined.Alarm,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
              )
            }
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Set up ringing alarms",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = "Enable these once so DoseTimer rings reliably on time.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        Spacer(Modifier.height(18.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          PermissionCheckRow(
            icon = Icons.Outlined.NotificationsActive,
            title = "Notifications",
            description = "Required on Android 13+ for dose alerts.",
            granted = status.notificationsEnabled,
            actionLabel = "Allow",
            onClick = onRequestNotifications
          )
          PermissionCheckRow(
            icon = Icons.Outlined.AlarmOn,
            title = "Exact alarms",
            description = "Fires reminders at the exact calculated minute.",
            granted = status.exactAlarmsEnabled,
            actionLabel = "Enable",
            onClick = onOpenExactAlarmSettings
          )
          PermissionCheckRow(
            icon = Icons.Outlined.PhonelinkRing,
            title = "Full-screen ringing alarm",
            description = "Wakes the screen and shows Stop / GIVEN over lock screen.",
            granted = status.fullScreenIntentEnabled,
            actionLabel = "Allow",
            onClick = onOpenFullScreenIntentSettings
          )
          PermissionCheckRow(
            icon = Icons.Outlined.BatteryAlert,
            title = "Battery optimization",
            description = "Set DoseTimer to Unrestricted so alarms aren't delayed.",
            granted = status.batteryOptimizationIgnored,
            actionLabel = "Open",
            onClick = onOpenBatterySettings
          )
        }

        Spacer(Modifier.height(20.dp))

        if (nextMissingAction != null) {
          Button(
            onClick = nextMissingAction.second,
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag("setup_next_permission_button"),
            shape = MaterialTheme.shapes.medium
          ) {
            Text(nextMissingAction.first, style = MaterialTheme.typography.labelLarge)
          }
          Spacer(Modifier.height(6.dp))
          TextButton(
            onClick = onDone,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("setup_skip_button")
          ) {
            Text("Continue for now", color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        } else {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = palette.given.background
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = palette.given.foreground,
                modifier = Modifier.size(20.dp)
              )
              Text(
                text = "All alarm permissions are enabled!",
                style = MaterialTheme.typography.titleSmall,
                color = palette.given.foreground
              )
            }
          }
          Spacer(Modifier.height(12.dp))
          Button(
            onClick = onDone,
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag("setup_done_button"),
            shape = MaterialTheme.shapes.medium
          ) {
            Text("Start using DoseTimer", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }
  }
}

@Composable
private fun PermissionCheckRow(
  icon: ImageVector,
  title: String,
  description: String,
  granted: Boolean,
  actionLabel: String,
  onClick: () -> Unit
) {
  val palette = DoseTimerStatus
  val fg = if (granted) palette.given.foreground else MaterialTheme.colorScheme.primary
  val bg = if (granted) palette.given.background else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = bg,
    border = BorderStroke(
      1.dp,
      if (granted) palette.given.foreground.copy(alpha = 0.25f)
      else MaterialTheme.colorScheme.outlineVariant
    )
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
        imageVector = if (granted) Icons.Outlined.CheckCircle else icon,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.size(22.dp)
      )
      Spacer(Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = if (granted) palette.given.foreground else MaterialTheme.colorScheme.onSurface
        )
        Text(
          text = if (granted) "Enabled" else description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      if (!granted) {
        TextButton(onClick = onClick) {
          Text(actionLabel)
        }
      } else {
        Spacer(Modifier.width(8.dp))
      }
    }
  }
}
