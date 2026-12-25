package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.TimeUtils
import com.example.ui.components.MedicalSafetyFooter
import com.example.ui.components.ReminderTimePickerDialog
import com.example.ui.theme.MonoTimestampStyle
import com.example.ui.viewmodel.AddEditFormState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditMedicineScreen(
  formState: AddEditFormState,
  onNameChange: (String) -> Unit,
  onPresetFrequencyChange: (Int) -> Unit,
  onCustomDailyTargetChange: (Int) -> Unit,
  onIntervalHoursChange: (Int) -> Unit,
  onIntervalMinutesChange: (Int) -> Unit,
  onNotesChange: (String) -> Unit,
  onActiveChange: (Boolean) -> Unit,
  onInitialReminderChange: (Long?) -> Unit,
  onSave: () -> Unit,
  onDelete: () -> Unit,
  onBack: () -> Unit
) {
  var showTimePicker by remember { mutableStateOf(false) }
  var showDeleteDialog by remember { mutableStateOf(false) }
  val isEditing = formState.editingId != null

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = if (isEditing) "Edit Medicine" else "Add Medicine",
            style = MaterialTheme.typography.titleLarge
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("add_edit_back_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
              contentDescription = stringResource(R.string.cd_back)
            )
          }
        },
        actions = {
          if (isEditing) {
            IconButton(
              onClick = { showDeleteDialog = true },
              modifier = Modifier.testTag("edit_delete_button")
            ) {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Delete medicine",
                tint = MaterialTheme.colorScheme.error
              )
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background
        )
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter
    ) {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 640.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        // Name input
        item {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Text("Medicine or eye-drop name", style = MaterialTheme.typography.titleSmall)
              Spacer(Modifier.height(10.dp))
              OutlinedTextField(
                value = formState.name,
                onValueChange = onNameChange,
                placeholder = { Text("e.g., Eye Drop A, Tobramycin") },
                singleLine = true,
                isError = formState.nameError != null,
                supportingText = formState.nameError?.let { msg -> { Text(msg) } },
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("medicine_name_input")
              )
              Spacer(Modifier.height(14.dp))
              Text("Optional notes", style = MaterialTheme.typography.titleSmall)
              Spacer(Modifier.height(8.dp))
              OutlinedTextField(
                value = formState.notes,
                onValueChange = onNotesChange,
                placeholder = { Text("e.g., Left eye • 1 drop, Right eye") },
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("medicine_notes_input")
              )
            }
          }
        }

        // Frequency & editable interval section
        item {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Text("Frequency per day", style = MaterialTheme.typography.titleSmall)
              Spacer(Modifier.height(4.dp))
              Text(
                text = "Presets suggest a starting interval for a 12-hour waking day. Always edit it to match your doctor's exact prescription.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Spacer(Modifier.height(12.dp))

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                val options = listOf(
                  2 to "2x/day (6h)",
                  4 to "4x/day (3h)",
                  6 to "6x/day (2h)",
                  0 to "Custom"
                )
                options.forEach { (freq, label) ->
                  FilterChip(
                    selected = formState.selectedPresetFrequency == freq,
                    onClick = { onPresetFrequencyChange(freq) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("frequency_chip_$freq")
                  )
                }
              }

              if (formState.selectedPresetFrequency == 0) {
                Spacer(Modifier.height(14.dp))
                IntervalStepper(
                  label = "Daily doses target (0 = no target)",
                  value = formState.customDailyTarget,
                  onDecrement = { onCustomDailyTargetChange(formState.customDailyTarget - 1) },
                  onIncrement = { onCustomDailyTargetChange(formState.customDailyTarget + 1) },
                  modifier = Modifier.fillMaxWidth(),
                  testTagPrefix = "custom_daily_target"
                )
              }

              Spacer(Modifier.height(18.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text("Next-dose interval", style = MaterialTheme.typography.titleSmall)
                Surface(
                  shape = MaterialTheme.shapes.small,
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                  Text(
                    text = if (formState.totalIntervalMinutes > 0) {
                      TimeUtils.formatInterval(formState.totalIntervalMinutes)
                    } else {
                      "0m"
                    },
                    style = MonoTimestampStyle,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                  )
                }
              }
              Spacer(Modifier.height(12.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                IntervalStepper(
                  label = "Hours",
                  value = formState.intervalHours,
                  onDecrement = { onIntervalHoursChange(formState.intervalHours - 1) },
                  onIncrement = { onIntervalHoursChange(formState.intervalHours + 1) },
                  modifier = Modifier.weight(1f),
                  testTagPrefix = "interval_hours"
                )
                IntervalStepper(
                  label = "Minutes",
                  value = formState.intervalMinutes,
                  onDecrement = {
                    val next = if (formState.intervalMinutes >= 15) formState.intervalMinutes - 15 else 0
                    onIntervalMinutesChange(next)
                  },
                  onIncrement = {
                    val next = if (formState.intervalMinutes <= 44) formState.intervalMinutes + 15 else 59
                    onIntervalMinutesChange(next)
                  },
                  modifier = Modifier.weight(1f),
                  testTagPrefix = "interval_minutes"
                )
              }

              if (formState.intervalError != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                  text = formState.intervalError,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error
                )
              }

              Spacer(Modifier.height(12.dp))
              Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
              ) {
                Row(
                  modifier = Modifier.padding(10.dp),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.Top
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                      .padding(top = 1.dp)
                      .size(16.dp)
                  )
                  Text(
                    text = "Do not assume prescriptions are evenly spaced or overnight. Every time you tap GIVEN, one single alarm is scheduled from that exact tap time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            }
          }
        }

        // Initial reminder + Active toggle
        item {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                  Text("Active reminders", style = MaterialTheme.typography.titleSmall)
                  Text(
                    text = "When off, any pending alarm for this medicine is canceled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                Switch(
                  checked = formState.isActive,
                  onCheckedChange = onActiveChange,
                  modifier = Modifier.testTag("medicine_active_switch")
                )
              }

              if (formState.isActive) {
                Column {
                  Text("Optional first reminder time", style = MaterialTheme.typography.titleSmall)
                  Spacer(Modifier.height(4.dp))
                  Text(
                    text = "Use this if you are setting up between doses. Otherwise leave blank and tap GIVEN on the first dose.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                  Spacer(Modifier.height(10.dp))
                  if (formState.hasInitialReminder && formState.initialReminderMillis != null) {
                    Surface(
                      shape = MaterialTheme.shapes.medium,
                      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    ) {
                      Row(
                        modifier = Modifier
                          .fillMaxWidth()
                          .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Icon(
                          Icons.Outlined.Schedule,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                          text = TimeUtils.formatDateAndTime(formState.initialReminderMillis),
                          style = MonoTimestampStyle,
                          color = MaterialTheme.colorScheme.onPrimaryContainer,
                          modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showTimePicker = true }) {
                          Text("Change")
                        }
                        IconButton(onClick = { onInitialReminderChange(null) }) {
                          Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Clear first reminder time"
                          )
                        }
                      }
                    }
                  } else {
                    OutlinedButton(
                      onClick = { showTimePicker = true },
                      modifier = Modifier.height(48.dp),
                      shape = MaterialTheme.shapes.medium
                    ) {
                      Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(8.dp))
                      Text("Choose initial reminder time")
                    }
                  }
                }
              }
            }
          }
        }

        // Save CTA
        item {
          Button(
            onClick = onSave,
            enabled = !formState.isSaving,
            modifier = Modifier
              .fillMaxWidth()
              .height(54.dp)
              .testTag("save_medicine_button"),
            shape = MaterialTheme.shapes.medium
          ) {
            Text(
              text = if (isEditing) "Save Changes" else "Save Medicine",
              style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp)
            )
          }
        }

        item {
          MedicalSafetyFooter()
          Spacer(Modifier.height(16.dp))
        }
      }
    }
  }

  if (showTimePicker) {
    ReminderTimePickerDialog(
      title = "Initial one-time reminder",
      onDismiss = { showTimePicker = false },
      onConfirm = { hour, minute ->
        val triggerAt = TimeUtils.computeInitialTimeMillis(hour, minute, System.currentTimeMillis())
        onInitialReminderChange(triggerAt)
        showTimePicker = false
      }
    )
  }

  if (showDeleteDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      title = { Text("Delete ${formState.name.ifBlank { "medicine" }}?") },
      text = {
        Text("This cancels any pending one-time alarm and deletes its dose history.")
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDialog = false }) {
          Text("Cancel")
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            showDeleteDialog = false
            onDelete()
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
private fun IntervalStepper(
  label: String,
  value: Int,
  onDecrement: () -> Unit,
  onIncrement: () -> Unit,
  modifier: Modifier = Modifier,
  testTagPrefix: String
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
  ) {
    Column(
      modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        IconButton(
          onClick = onDecrement,
          modifier = Modifier.testTag("${testTagPrefix}_dec")
        ) {
          Icon(
            imageVector = Icons.Outlined.Remove,
            contentDescription = "Decrease $label"
          )
        }
        Text(
          text = value.toString(),
          style = MonoTimestampStyle.copy(fontSize = 18.sp),
          color = MaterialTheme.colorScheme.onSurface
        )
        IconButton(
          onClick = onIncrement,
          modifier = Modifier.testTag("${testTagPrefix}_inc")
        ) {
          Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = "Increase $label"
          )
        }
      }
    }
  }
}
