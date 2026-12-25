package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AlarmOn
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhonelinkRing
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SettingsDataStore
import com.example.ui.components.MedicalSafetyFooter
import com.example.ui.components.ReliabilityStatus
import com.example.ui.theme.DoseTimerStatus
import com.example.ui.theme.MonoTimestampStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  reliabilityStatus: ReliabilityStatus,
  defaultSnoozeMinutes: Int,
  onRequestNotifications: () -> Unit,
  onOpenNotificationSettings: () -> Unit,
  onOpenExactAlarmSettings: () -> Unit,
  onOpenFullScreenIntentSettings: () -> Unit,
  onOpenBatterySettings: () -> Unit,
  onSelectDefaultSnooze: (Int) -> Unit,
  onSendTestNotification: () -> Unit,
  onTestRingingAlarm: () -> Unit,
  onBuyMeACoffee: () -> Unit,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
            MaterialTheme.colorScheme.background
          )
        )
      ),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
      contentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 12.dp,
        bottom = 96.dp
      ),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      item(key = "settings_header") {
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Settings & Reliability",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
          )
          Spacer(Modifier.height(2.dp))
          Text(
            text = "Keep one-time reminders punctual across sleep and restarts",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      // Support the developer
      item(key = "buy_me_a_coffee") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f))
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f),
                modifier = Modifier.size(40.dp)
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Outlined.LocalCafe,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp)
                  )
                }
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Buy me a coffee",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = "If DoseTimer helps with daily care, you can support the maker.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
            Button(
              onClick = onBuyMeACoffee,
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("buy_me_a_coffee_button"),
              shape = MaterialTheme.shapes.medium,
              colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary
              )
            ) {
              Icon(
                imageVector = Icons.Outlined.LocalCafe,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
              )
              Spacer(Modifier.width(8.dp))
              Text("Support on Buy Me a Coffee", style = MaterialTheme.typography.labelLarge)
              Spacer(Modifier.width(6.dp))
              Icon(
                imageVector = Icons.Outlined.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
              )
            }
          }
        }
      }

      // System permissions & reliability checks
      item(key = "reliability_cards") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            Text("Alarm Reliability", style = MaterialTheme.typography.titleMedium)

            ReliabilityRow(
              icon = if (reliabilityStatus.notificationsEnabled) {
                Icons.Outlined.NotificationsActive
              } else {
                Icons.Outlined.NotificationsOff
              },
              title = "Notifications",
              subtitle = if (reliabilityStatus.notificationsEnabled) {
                "Allowed. Dose alerts can appear with sound and vibration."
              } else {
                "Required on Android 13+ so medicine reminders can notify you."
              },
              isOk = reliabilityStatus.notificationsEnabled,
              actionLabel = if (reliabilityStatus.notificationsEnabled) "Manage" else "Allow",
              onAction = {
                if (reliabilityStatus.notificationsEnabled) {
                  onOpenNotificationSettings()
                } else {
                  onRequestNotifications()
                }
              }
            )

            ReliabilityRow(
              icon = if (reliabilityStatus.exactAlarmsEnabled) {
                Icons.Outlined.AlarmOn
              } else {
                Icons.Outlined.WarningAmber
              },
              title = "Exact alarms (Alarms & reminders)",
              subtitle = if (reliabilityStatus.exactAlarmsEnabled) {
                "Enabled. One-time reminders fire at the exact calculated minute."
              } else {
                "Using inexact fallback while disabled. Android may delay alerts during Doze."
              },
              isOk = reliabilityStatus.exactAlarmsEnabled,
              actionLabel = if (reliabilityStatus.exactAlarmsEnabled) "Settings" else "Enable",
              onAction = onOpenExactAlarmSettings
            )

            ReliabilityRow(
              icon = if (reliabilityStatus.fullScreenIntentEnabled) {
                Icons.Outlined.PhonelinkRing
              } else {
                Icons.Outlined.WarningAmber
              },
              title = "Full-screen ringing alarm",
              subtitle = if (reliabilityStatus.fullScreenIntentEnabled) {
                "Enabled. Alarms wake the screen over the lock screen and ring continuously."
              } else {
                "Allow full-screen notifications so ringing alarms appear over the lock screen."
              },
              isOk = reliabilityStatus.fullScreenIntentEnabled,
              actionLabel = if (reliabilityStatus.fullScreenIntentEnabled) "Manage" else "Allow",
              onAction = onOpenFullScreenIntentSettings
            )

            ReliabilityRow(
              icon = if (reliabilityStatus.batteryOptimizationIgnored) {
                Icons.Outlined.BatteryChargingFull
              } else {
                Icons.Outlined.BatteryAlert
              },
              title = "Battery optimization",
              subtitle = if (reliabilityStatus.batteryOptimizationIgnored) {
                "Unrestricted. Android will not throttle DoseTimer alarms."
              } else {
                "Some phones delay background alarms under strict battery saver. Set DoseTimer to Unrestricted."
              },
              isOk = reliabilityStatus.batteryOptimizationIgnored,
              actionLabel = "Open",
              onAction = onOpenBatterySettings
            )

            Button(
              onClick = onTestRingingAlarm,
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("test_ringing_alarm_button"),
              shape = MaterialTheme.shapes.medium
            ) {
              Icon(
                Icons.Outlined.Alarm,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
              )
              Spacer(Modifier.width(8.dp))
              Text("Test ringing alarm", style = MaterialTheme.typography.labelLarge)
            }

            OutlinedButton(
              onClick = onSendTestNotification,
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("test_notification_button"),
              shape = MaterialTheme.shapes.medium
            ) {
              Icon(
                Icons.Outlined.NotificationsActive,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
              )
              Spacer(Modifier.width(8.dp))
              Text("Send test notification")
            }
          }
        }
      }

      // Default snooze duration
      item(key = "snooze_prefs") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(
                Icons.Outlined.Snooze,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
              )
              Text("Default snooze duration", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(4.dp))
            Text(
              text = "Used by the Snooze button on reminder notifications. Snoozing never marks a dose as given.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              SettingsDataStore.SNOOZE_OPTIONS.forEach { mins ->
                FilterChip(
                  selected = defaultSnoozeMinutes == mins,
                  onClick = { onSelectDefaultSnooze(mins) },
                  label = { Text("$mins min") },
                  modifier = Modifier.testTag("snooze_option_$mins")
                )
              }
            }
          }
        }
      }

      // How one-time alarms work card (PRD example)
      item(key = "how_it_works") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(
                Icons.Outlined.Timeline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
              )
              Text("How one-time alarms work", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            ExampleStepRow(time = "9:20 AM", text = "You tap GIVEN on a 2-hour eye drop → 1 alarm set for 11:20 AM.")
            ExampleStepRow(time = "11:20 AM", text = "Alarm fires once and stops. It never repeats automatically.")
            ExampleStepRow(time = "11:45 AM", text = "You give the drop late and tap GIVEN → fresh 1 alarm set for 1:45 PM.")
            Spacer(Modifier.height(6.dp))
            Text(
              text = "All medicines and reminders are stored strictly offline on this device and restored automatically after a phone restart.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      item(key = "settings_safety") {
        MedicalSafetyFooter()
      }
    }
  }
}

@Composable
private fun ReliabilityRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  isOk: Boolean,
  actionLabel: String,
  onAction: () -> Unit
) {
  val palette = DoseTimerStatus
  val tint = if (isOk) palette.given.foreground else palette.due.foreground

  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Surface(
      shape = MaterialTheme.shapes.small,
      color = if (isOk) palette.given.background else palette.due.background,
      modifier = Modifier.size(40.dp)
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = if (isOk) Icons.Outlined.CheckCircle else icon,
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(20.dp)
        )
      }
    }
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall)
      Text(
        subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
    TextButton(onClick = onAction) {
      Text(actionLabel)
    }
  }
}

@Composable
private fun ExampleStepRow(
  time: String,
  text: String
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp),
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Text(
      text = time,
      style = MonoTimestampStyle.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.widthIn(min = 78.dp)
    )
    Text(
      text = text,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f)
    )
  }
}
