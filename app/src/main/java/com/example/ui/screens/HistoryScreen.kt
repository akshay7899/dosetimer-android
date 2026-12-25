package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DoseRecordWithMedicine
import com.example.data.DoseStatus
import com.example.data.MedicineWithState
import com.example.data.TimeUtils
import com.example.ui.components.DoseRecordStatusBadge
import com.example.ui.theme.MonoTimestampStyle

@Composable
fun HistoryScreen(
  history: List<DoseRecordWithMedicine>,
  medicines: List<MedicineWithState>,
  selectedStatus: DoseStatus?,
  selectedMedicineId: Long?,
  nowMillis: Long,
  onSelectStatus: (DoseStatus?) -> Unit,
  onSelectMedicineId: (Long?) -> Unit,
  onDeleteRecord: (Long) -> Unit,
  modifier: Modifier = Modifier
) {
  var deleteTarget by remember { mutableStateOf<DoseRecordWithMedicine?>(null) }

  val filtered = remember(history, selectedStatus, selectedMedicineId) {
    history.filter { entry ->
      (selectedStatus == null || entry.record.status == selectedStatus) &&
        (selectedMedicineId == null || entry.record.medicineId == selectedMedicineId)
    }
  }

  val grouped = remember(filtered, nowMillis) {
    filtered.groupBy { TimeUtils.formatDayHeading(it.record.recordedAt, nowMillis) }
  }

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
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      item(key = "history_header") {
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Dose History",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
          )
          Spacer(Modifier.height(2.dp))
          Text(
            text = "Exact recorded timestamps for Given, Missed, and Skipped",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      item(key = "history_note") {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Outlined.Info,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp)
            )
            Text(
              text = "Opening or dismissing a notification never counts as a dose being given.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      // Status filter chips
      item(key = "status_filters") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item {
            FilterChip(
              selected = selectedStatus == null,
              onClick = { onSelectStatus(null) },
              label = { Text("All") }
            )
          }
          items(DoseStatus.entries) { status ->
            FilterChip(
              selected = selectedStatus == status,
              onClick = { onSelectStatus(if (selectedStatus == status) null else status) },
              label = { Text(status.label) }
            )
          }
        }
      }

      // Medicine filter chips (when 2+ medicines exist)
      if (medicines.size >= 2) {
        item(key = "medicine_filters") {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
              FilterChip(
                selected = selectedMedicineId == null,
                onClick = { onSelectMedicineId(null) },
                label = { Text("All medicines") }
              )
            }
            items(medicines, key = { it.medicine.id }) { item ->
              FilterChip(
                selected = selectedMedicineId == item.medicine.id,
                onClick = {
                  onSelectMedicineId(
                    if (selectedMedicineId == item.medicine.id) null else item.medicine.id
                  )
                },
                label = { Text(item.medicine.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
              )
            }
          }
        }
      }

      if (grouped.isEmpty()) {
        item(key = "empty_history") {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 36.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Icon(
                imageVector = Icons.Outlined.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(44.dp)
              )
              Spacer(Modifier.height(12.dp))
              Text(
                text = "No entries recorded yet",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text = "Tap GIVEN on a medicine card to log the exact dose timestamp and schedule the next one-time alarm.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
              )
            }
          }
        }
      } else {
        grouped.forEach { (dayLabel, entries) ->
          item(key = "day_$dayLabel") {
            Text(
              text = dayLabel.uppercase(),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(top = 6.dp, start = 4.dp)
            )
          }
          items(entries, key = { it.record.id }) { entry ->
            HistoryEntryRow(
              entry = entry,
              onDelete = { deleteTarget = entry }
            )
          }
        }
      }
    }
  }

  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      title = { Text("Delete history entry?") },
      text = {
        Text(
          "Remove the ${target.record.status.label} entry for ${target.medicineName} at ${TimeUtils.formatTime(target.record.recordedAt)}? This does not change pending alarms."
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
            onDeleteRecord(target.record.id)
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
private fun HistoryEntryRow(
  entry: DoseRecordWithMedicine,
  onDelete: () -> Unit
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            text = entry.medicineName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
          )
          DoseRecordStatusBadge(status = entry.record.status)
        }
        Spacer(Modifier.height(4.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            text = TimeUtils.formatTime(entry.record.recordedAt),
            style = MonoTimestampStyle,
            color = MaterialTheme.colorScheme.primary
          )
          if (entry.medicineNotes.isNotBlank()) {
            Text(
              text = "• ${entry.medicineNotes}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
      IconButton(onClick = onDelete) {
        Icon(
          imageVector = Icons.Outlined.DeleteOutline,
          contentDescription = "Delete entry",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp)
        )
      }
    }
  }
}
