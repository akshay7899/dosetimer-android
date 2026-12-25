package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AlarmOff
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MedicineWithState
import com.example.data.ReminderStatus
import com.example.data.SettingsDataStore
import com.example.data.TimeUtils
import com.example.ui.components.MedicalSafetyFooter
import com.example.ui.components.ReliabilityBanner
import com.example.ui.components.ReliabilityStatus
import com.example.ui.components.ReminderStatusBadge
import com.example.ui.components.ReminderTimePickerDialog
import com.example.ui.theme.DoseTimerStatus
import com.example.ui.theme.MonoCountdownStyle
import com.example.ui.theme.MonoTimestampStyle

@Composable
fun HomeScreen(
  medicines: List<MedicineWithState>,
  nowMillis: Long,
  defaultSnoozeMinutes: Int,
  highlightedMedicineId: Long?,
  reliabilityStatus: ReliabilityStatus,
  onRequestNotifications: () -> Unit,
  onOpenExactAlarmSettings: () -> Unit,
  onOpenSettingsTab: () -> Unit,
  onAddMedicine: () -> Unit,
  onEditMedicine: (Long) -> Unit,
  onMarkGiven: (Long) -> Unit,
  onSnooze: (Long, Int) -> Unit,
  onSetInitialTime: (Long, Long) -> Unit,
  onMarkSkipped: (Long, String) -> Unit,
  onMarkMissed: (Long, String) -> Unit,
  onToggleActive: (Long, Boolean, String) -> Unit,
  onDeleteMedicine: (Long, String) -> Unit,
  modifier: Modifier = Modifier
) {
  var timePickerTarget by remember { mutableStateOf<MedicineWithState?>(null) }
  var deleteTarget by remember { mutableStateOf<MedicineWithState?>(null) }

  val sortedMedicines = remember(medicines, nowMillis) {
    medicines.sortedWith(
      compareBy<MedicineWithState> { item ->
        when (item.deriveStatus(nowMillis)) {
          ReminderStatus.OVERDUE -> 0
          ReminderStatus.DUE -> 1
          ReminderStatus.SNOOZED -> 2
          ReminderStatus.UPCOMING -> 3
          ReminderStatus.NOT_STARTED -> 4
          ReminderStatus.COMPLETED_TODAY -> 5
          ReminderStatus.PAUSED -> 6
        }
      }.thenBy { item ->
        item.pendingAlarm?.activeTriggerAt ?: Long.MAX_VALUE
      }.thenBy { it.medicine.createdAt }
    )
  }

  val dueCount = remember(medicines, nowMillis) {
    medicines.count {
      val st = it.deriveStatus(nowMillis)
      st == ReminderStatus.OVERDUE || st == ReminderStatus.DUE
    }
  }
  val upcomingCount = remember(medicines, nowMillis) {
    medicines.count {
      val st = it.deriveStatus(nowMillis)
      st == ReminderStatus.UPCOMING || st == ReminderStatus.SNOOZED
    }
  }
  val activeCount = remember(medicines) { medicines.count { it.medicine.isActive } }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
            MaterialTheme.colorScheme.background,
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
        bottom = 104.dp
      ),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Header
      item(key = "header") {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "DoseTimer",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
              )
              Text(
                text = "One-time next-dose reminders • Offline",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                Icon(
                  imageVector = Icons.Outlined.WaterDrop,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(14.dp)
                )
                Text(
                  text = TimeUtils.formatTime(nowMillis),
                  style = MonoTimestampStyle.copy(fontSize = 12.sp),
                  color = MaterialTheme.colorScheme.onPrimaryContainer
                )
              }
            }
          }

          if (medicines.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            SummaryStrip(
              dueCount = dueCount,
              upcomingCount = upcomingCount,
              activeCount = activeCount
            )
          }
        }
      }

      // Reliability banner
      if (reliabilityStatus.needsUrgentAttention) {
        item(key = "reliability_banner") {
          ReliabilityBanner(
            status = reliabilityStatus,
            onRequestNotifications = onRequestNotifications,
            onOpenExactAlarmSettings = onOpenExactAlarmSettings,
            onOpenSettingsTab = onOpenSettingsTab
          )
        }
      }

      if (sortedMedicines.isEmpty()) {
        item(key = "empty_state") {
          EmptyMedicinesState(onAddMedicine = onAddMedicine)
        }
      } else {
        items(
          items = sortedMedicines,
          key = { it.medicine.id }
        ) { item ->
          MedicineCard(
            item = item,
            nowMillis = nowMillis,
            defaultSnoozeMinutes = defaultSnoozeMinutes,
            isHighlighted = item.medicine.id == highlightedMedicineId,
            onMarkGiven = { onMarkGiven(item.medicine.id) },
            onSnooze = { mins -> onSnooze(item.medicine.id, mins) },
            onSetInitialTime = { timePickerTarget = item },
            onEdit = { onEditMedicine(item.medicine.id) },
            onMarkSkipped = { onMarkSkipped(item.medicine.id, item.medicine.name) },
            onMarkMissed = { onMarkMissed(item.medicine.id, item.medicine.name) },
            onToggleActive = {
              onToggleActive(item.medicine.id, !item.medicine.isActive, item.medicine.name)
            },
            onDelete = { deleteTarget = item }
          )
        }
      }

      item(key = "safety_footer") {
        Spacer(Modifier.height(4.dp))
        MedicalSafetyFooter()
      }
    }
  }

  timePickerTarget?.let { target ->
    ReminderTimePickerDialog(
      title = "First reminder: ${target.medicine.name}",
      onDismiss = { timePickerTarget = null },
      onConfirm = { hour, minute ->
        val triggerAt = TimeUtils.computeInitialTimeMillis(hour, minute, System.currentTimeMillis())
        onSetInitialTime(target.medicine.id, triggerAt)
        timePickerTarget = null
      }
    )
  }

  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      title = { Text("Delete ${target.medicine.name}?") },
      text = {
        Text(
          "This removes the medicine, cancels any pending one-time alarm, and deletes its dose history.",
          style = MaterialTheme.typography.bodyMedium
        )
      },
      dismissButton = {
        TextButton(onClick = { deleteTarget = null }) {
          Text("Cancel")
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteMedicine(target.medicine.id, target.medicine.name)
            deleteTarget = null
          },
          colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
        ) {
          Text("Delete")
        }
      }
    )
  }
}

@Composable
private fun SummaryStrip(
  dueCount: Int,
  upcomingCount: Int,
  activeCount: Int
) {
  val palette = DoseTimerStatus
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    SummaryMetricTile(
      label = "Due / Late",
      count = dueCount,
      accent = if (dueCount > 0) palette.overdue.foreground else palette.mutedText,
      bg = if (dueCount > 0) palette.overdue.background else MaterialTheme.colorScheme.surface,
      modifier = Modifier.weight(1f)
    )
    SummaryMetricTile(
      label = "Scheduled",
      count = upcomingCount,
      accent = palette.upcoming.foreground,
      bg = MaterialTheme.colorScheme.surface,
      modifier = Modifier.weight(1f)
    )
    SummaryMetricTile(
      label = "Active",
      count = activeCount,
      accent = MaterialTheme.colorScheme.onSurface,
      bg = MaterialTheme.colorScheme.surface,
      modifier = Modifier.weight(1f)
    )
  }
}

@Composable
private fun SummaryMetricTile(
  label: String,
  count: Int,
  accent: androidx.compose.ui.graphics.Color,
  bg: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = bg,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
      Text(
        text = count.toString(),
        style = MonoTimestampStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
        color = accent
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun MedicineCard(
  item: MedicineWithState,
  nowMillis: Long,
  defaultSnoozeMinutes: Int,
  isHighlighted: Boolean,
  onMarkGiven: () -> Unit,
  onSnooze: (Int) -> Unit,
  onSetInitialTime: () -> Unit,
  onEdit: () -> Unit,
  onMarkSkipped: () -> Unit,
  onMarkMissed: () -> Unit,
  onToggleActive: () -> Unit,
  onDelete: () -> Unit
) {
  val status = item.deriveStatus(nowMillis)
  val palette = DoseTimerStatus
  val med = item.medicine
  val alarm = item.pendingAlarm

  var menuExpanded by remember { mutableStateOf(false) }
  var snoozeMenuExpanded by remember { mutableStateOf(false) }

  val targetBorderColor = when {
    isHighlighted -> MaterialTheme.colorScheme.primary
    status == ReminderStatus.OVERDUE -> palette.overdue.foreground.copy(alpha = 0.55f)
    status == ReminderStatus.DUE -> palette.due.foreground.copy(alpha = 0.55f)
    else -> palette.cardBorder
  }
  val borderColor by animateColorAsState(
    targetValue = targetBorderColor,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "card_border"
  )

  val accentStripColor = when (status) {
    ReminderStatus.OVERDUE -> palette.overdue.foreground
    ReminderStatus.DUE -> palette.due.foreground
    ReminderStatus.SNOOZED -> palette.snoozed.foreground
    ReminderStatus.UPCOMING -> palette.upcoming.foreground
    ReminderStatus.NOT_STARTED -> palette.paused.foreground.copy(alpha = 0.45f)
    ReminderStatus.COMPLETED_TODAY -> palette.given.foreground
    ReminderStatus.PAUSED -> palette.paused.foreground.copy(alpha = 0.35f)
  }

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("medicine_card_${med.id}"),
    shape = MaterialTheme.shapes.large,
    color = if (med.isActive) {
      MaterialTheme.colorScheme.surface
    } else {
      MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    },
    border = BorderStroke(if (isHighlighted || status == ReminderStatus.OVERDUE) 1.5.dp else 1.dp, borderColor),
    tonalElevation = if (isHighlighted) 3.dp else 1.dp
  ) {
    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
      // Semantic status rail on left edge
      Box(
        modifier = Modifier
          .width(5.dp)
          .fillMaxHeight()
          .background(accentStripColor)
      )

      Column(
        modifier = Modifier
          .weight(1f)
          .padding(start = 15.dp, end = 8.dp, top = 14.dp, bottom = 14.dp)
      ) {
        // Title row
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.Top
        ) {
          Column(
            modifier = Modifier
              .weight(1f)
              .padding(end = 6.dp)
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              ReminderStatusBadge(status = status)
              if (alarm != null && med.isActive) {
                OneShotAlarmTag(
                  isArmed = alarm.isAlarmArmed,
                  isSnooze = alarm.isSnooze
                )
              }
            }
            Spacer(Modifier.height(8.dp))
            Text(
              text = med.name,
              style = MaterialTheme.typography.titleLarge,
              color = if (med.isActive) {
                MaterialTheme.colorScheme.onSurface
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = "${TimeUtils.formatFrequency(med.frequencyPerDay)} • Every ${TimeUtils.formatInterval(med.intervalMinutes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              if (med.notes.isNotBlank()) {
                Text(
                  text = "•",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.outline
                )
                Text(
                  text = med.notes,
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                  color = MaterialTheme.colorScheme.primary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }

          Box {
            IconButton(
              onClick = { menuExpanded = true },
              modifier = Modifier.testTag("medicine_menu_button_${med.id}")
            ) {
              Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = stringResource(R.string.cd_more_actions),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            DropdownMenu(
              expanded = menuExpanded,
              onDismissRequest = { menuExpanded = false }
            ) {
              DropdownMenuItem(
                text = { Text("Edit medicine") },
                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onEdit()
                }
              )
              if (med.isActive) {
                DropdownMenuItem(
                  text = { Text("Set reminder time") },
                  leadingIcon = { Icon(Icons.Outlined.Schedule, contentDescription = null) },
                  onClick = {
                    menuExpanded = false
                    onSetInitialTime()
                  }
                )
                DropdownMenuItem(
                  text = { Text("Mark skipped") },
                  leadingIcon = { Icon(Icons.Outlined.Close, contentDescription = null) },
                  onClick = {
                    menuExpanded = false
                    onMarkSkipped()
                  }
                )
                DropdownMenuItem(
                  text = { Text("Mark missed") },
                  leadingIcon = { Icon(Icons.Outlined.ErrorOutline, contentDescription = null) },
                  onClick = {
                    menuExpanded = false
                    onMarkMissed()
                  }
                )
              }
              DropdownMenuItem(
                text = { Text(if (med.isActive) "Pause reminders" else "Resume reminders") },
                leadingIcon = {
                  Icon(
                    imageVector = if (med.isActive) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = null
                  )
                },
                onClick = {
                  menuExpanded = false
                  onToggleActive()
                }
              )
              HorizontalDivider()
              DropdownMenuItem(
                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                  Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                  )
                },
                onClick = {
                  menuExpanded = false
                  onDelete()
                }
              )
            }
          }
        }

        Spacer(Modifier.height(10.dp))

        // Daily dose progress counter (e.g. 1/6 today • 5 left)
        DailyDoseProgressStrip(
          givenToday = item.givenCountOnDay(nowMillis),
          dailyTarget = item.dailyTargetCount,
          modifier = Modifier.padding(end = 8.dp)
        )

        Spacer(Modifier.height(10.dp))

        // Time comparison grid: LAST GIVEN vs NEXT DUE
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .padding(end = 8.dp),
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "LAST GIVEN",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = item.lastGivenRecord?.let { TimeUtils.formatTime(it.recordedAt) } ?: "Not yet",
                style = MonoTimestampStyle,
                color = MaterialTheme.colorScheme.onSurface
              )
              val lastSub = item.lastGivenRecord?.let {
                TimeUtils.formatDateAndTime(it.recordedAt, nowMillis).substringBefore(",")
              } ?: "Tap GIVEN to start"
              Text(
                text = lastSub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }

            Box(
              modifier = Modifier
                .width(1.dp)
                .height(38.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
            )

            Column(
              modifier = Modifier
                .weight(1.15f)
                .padding(start = 12.dp)
            ) {
              Text(
                text = when {
                  !med.isActive -> "REMINDER"
                  status == ReminderStatus.COMPLETED_TODAY -> "TODAY'S DOSES"
                  status == ReminderStatus.SNOOZED -> "SNOOZED UNTIL"
                  else -> "NEXT DUE"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Spacer(Modifier.height(2.dp))
              when {
                !med.isActive -> {
                  Text(
                    text = "Paused",
                    style = MonoTimestampStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                  Text(
                    text = "Alarm canceled",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                status == ReminderStatus.COMPLETED_TODAY -> {
                  Text(
                    text = "Done today",
                    style = MonoTimestampStyle,
                    color = palette.given.foreground
                  )
                  Text(
                    text = "No more alarms",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.given.foreground
                  )
                }
                alarm == null -> {
                  Text(
                    text = "No alarm",
                    style = MonoTimestampStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                  Text(
                    text = "Tap GIVEN or Set Time",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                status == ReminderStatus.SNOOZED && alarm.snoozeAt != null -> {
                  Text(
                    text = TimeUtils.formatTime(alarm.snoozeAt),
                    style = MonoTimestampStyle,
                    color = palette.snoozed.foreground
                  )
                  Text(
                    text = "${TimeUtils.formatRelativeCountdown(alarm.snoozeAt, nowMillis)} • was ${TimeUtils.formatTime(alarm.nextDueAt)}",
                    style = MonoCountdownStyle.copy(fontSize = 11.sp),
                    color = palette.snoozed.foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                else -> {
                  val dueColor = when (status) {
                    ReminderStatus.OVERDUE -> palette.overdue.foreground
                    ReminderStatus.DUE -> palette.due.foreground
                    else -> MaterialTheme.colorScheme.primary
                  }
                  Text(
                    text = TimeUtils.formatTime(alarm.nextDueAt),
                    style = MonoTimestampStyle,
                    color = dueColor
                  )
                  Text(
                    text = TimeUtils.formatRelativeCountdown(alarm.nextDueAt, nowMillis),
                    style = MonoCountdownStyle.copy(fontSize = 11.sp),
                    color = dueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
          }
        }

        Spacer(Modifier.height(12.dp))

        // Action Buttons row
        if (med.isActive) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            if (status == ReminderStatus.COMPLETED_TODAY) {
              OutlinedButton(
                onClick = onMarkGiven,
                modifier = Modifier
                  .weight(1f)
                  .height(54.dp)
                  .testTag("given_button_${med.id}"),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, palette.given.foreground.copy(alpha = 0.45f)),
                colors = ButtonDefaults.outlinedButtonColors(
                  contentColor = palette.given.foreground
                )
              ) {
                Icon(
                  imageVector = Icons.Outlined.Check,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "Log extra dose",
                  style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            } else {
              Button(
                onClick = onMarkGiven,
                modifier = Modifier
                  .weight(1f)
                  .height(54.dp)
                  .testTag("given_button_${med.id}"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary
                )
              ) {
                Icon(
                  imageVector = Icons.Outlined.Check,
                  contentDescription = null,
                  modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "GIVEN",
                  style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 16.sp,
                    letterSpacing = 0.8.sp
                  )
                )
              }
            }

            if (alarm == null) {
              OutlinedButton(
                onClick = onSetInitialTime,
                modifier = Modifier
                  .height(54.dp)
                  .testTag("set_time_button_${med.id}"),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
              ) {
                Icon(
                  imageVector = Icons.Outlined.Schedule,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Set Time", style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp))
              }
            } else {
              Box {
                OutlinedButton(
                  onClick = { snoozeMenuExpanded = true },
                  modifier = Modifier
                    .height(54.dp)
                    .testTag("snooze_button_${med.id}"),
                  shape = MaterialTheme.shapes.medium,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Snooze,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                  )
                  Spacer(Modifier.width(6.dp))
                  Text("Snooze", style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp))
                }
                DropdownMenu(
                  expanded = snoozeMenuExpanded,
                  onDismissRequest = { snoozeMenuExpanded = false }
                ) {
                  SettingsDataStore.SNOOZE_OPTIONS.forEach { mins ->
                    DropdownMenuItem(
                      text = {
                        val suffix = if (mins == defaultSnoozeMinutes) " (default)" else ""
                        Text("Snooze $mins min$suffix")
                      },
                      onClick = {
                        snoozeMenuExpanded = false
                        onSnooze(mins)
                      }
                    )
                  }
                }
              }
            }
          }
        } else {
          OutlinedButton(
            onClick = onToggleActive,
            modifier = Modifier
              .fillMaxWidth()
              .padding(end = 8.dp)
              .height(48.dp)
              .testTag("resume_button_${med.id}"),
            shape = MaterialTheme.shapes.medium
          ) {
            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Resume reminders")
          }
        }
      }
    }
  }
}

@Composable
private fun OneShotAlarmTag(
  isArmed: Boolean,
  isSnooze: Boolean
) {
  val icon = if (isArmed) Icons.Outlined.Alarm else Icons.Outlined.AlarmOff
  val label = when {
    isArmed && isSnooze -> "1 snooze set"
    isArmed -> "1 alarm set"
    else -> "Fired once"
  }
  val color = if (isArmed) {
    MaterialTheme.colorScheme.onSurfaceVariant
  } else {
    DoseTimerStatus.due.foreground
  }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(3.dp)
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = color,
      modifier = Modifier.size(13.dp)
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = color
    )
  }
}

@Composable
private fun DailyDoseProgressStrip(
  givenToday: Int,
  dailyTarget: Int,
  modifier: Modifier = Modifier
) {
  val palette = DoseTimerStatus
  if (dailyTarget <= 0) {
    Surface(
      modifier = modifier,
      shape = RoundedCornerShape(999.dp),
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    ) {
      Text(
        text = if (givenToday == 1) "1 dose given today" else "$givenToday doses given today",
        style = MonoTimestampStyle.copy(fontSize = 11.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
      )
    }
    return
  }

  val remaining = (dailyTarget - givenToday).coerceAtLeast(0)
  val isComplete = givenToday >= dailyTarget
  val targetFraction = (givenToday.toFloat() / dailyTarget.toFloat()).coerceIn(0f, 1f)
  val animatedFraction by animateFloatAsState(
    targetValue = targetFraction,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "dose_progress"
  )
  val accentColor = if (isComplete) palette.given.foreground else MaterialTheme.colorScheme.primary
  val badgeBg = if (isComplete) palette.given.background else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
  val statusText = when {
    isComplete && givenToday == dailyTarget -> "All $dailyTarget done today"
    isComplete -> "$givenToday given (${givenToday - dailyTarget} extra)"
    else -> "$remaining left today"
  }

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = badgeBg
      ) {
        Text(
          text = "$givenToday/$dailyTarget",
          style = MonoTimestampStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
          color = accentColor,
          modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
      }
      Text(
        text = statusText,
        style = MaterialTheme.typography.labelMedium,
        color = if (isComplete) palette.given.foreground else MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
    Spacer(Modifier.height(6.dp))
    LinearProgressIndicator(
      progress = { animatedFraction },
      modifier = Modifier
        .fillMaxWidth()
        .height(6.dp)
        .clip(RoundedCornerShape(999.dp)),
      color = accentColor,
      trackColor = MaterialTheme.colorScheme.surfaceVariant
    )
  }
}

@Composable
private fun EmptyMedicinesState(onAddMedicine: () -> Unit) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp, vertical = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Image(
        painter = painterResource(R.drawable.img_empty_medicines),
        contentDescription = stringResource(R.string.cd_empty_illustration),
        modifier = Modifier
          .fillMaxWidth()
          .height(190.dp)
          .clip(MaterialTheme.shapes.medium),
        contentScale = ContentScale.Crop
      )
      Spacer(Modifier.height(20.dp))
      Text(
        text = "No medicines yet",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface
      )
      Spacer(Modifier.height(8.dp))
      Text(
        text = "Add each eye drop or medicine with its prescribed interval. Every time you tap GIVEN, DoseTimer schedules one single alarm for the next dose.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
      )
      Spacer(Modifier.height(20.dp))
      Button(
        onClick = onAddMedicine,
        modifier = Modifier
          .height(52.dp)
          .testTag("empty_add_medicine_button"),
        shape = MaterialTheme.shapes.medium
      ) {
        Icon(Icons.Outlined.Add, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Add first medicine", style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}
