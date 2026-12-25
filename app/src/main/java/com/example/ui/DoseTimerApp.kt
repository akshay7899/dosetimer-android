package com.example.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.alarm.ActiveAlarmPayload
import com.example.alarm.AlarmRingingService
import com.example.alarm.NotificationHelper
import com.example.data.TimeUtils
import com.example.ui.components.PermissionSetupDialog
import com.example.ui.components.ReliabilityUtils
import com.example.ui.screens.AddEditMedicineScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.viewmodel.DoseTimerViewModel
import com.example.ui.viewmodel.UiEvent

private const val ROUTE_REMINDERS = "reminders"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_ADD_EDIT = "add_edit"

private data class NavTab(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector
)

private val TopTabs = listOf(
  NavTab(ROUTE_REMINDERS, R.string.nav_reminders, Icons.Filled.Medication, Icons.Outlined.Medication),
  NavTab(ROUTE_HISTORY, R.string.nav_history, Icons.Filled.History, Icons.Outlined.History),
  NavTab(ROUTE_SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun DoseTimerApp(
  viewModel: DoseTimerViewModel,
  openMedicineId: Long? = null,
  onConsumeOpenMedicineId: () -> Unit = {}
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  val medicines by viewModel.medicinesWithState.collectAsStateWithLifecycle()
  val history by viewModel.doseHistory.collectAsStateWithLifecycle()
  val defaultSnooze by viewModel.defaultSnoozeMinutes.collectAsStateWithLifecycle()
  val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
  val highlightedId by viewModel.highlightedMedicineId.collectAsStateWithLifecycle()
  val formState by viewModel.formState.collectAsStateWithLifecycle()
  val historyStatusFilter by viewModel.historyStatusFilter.collectAsStateWithLifecycle()
  val historyMedicineFilter by viewModel.historyMedicineFilter.collectAsStateWithLifecycle()
  val hasCompletedPermissionSetup by viewModel.hasCompletedPermissionSetup.collectAsStateWithLifecycle()

  var reliabilityStatus by remember { mutableStateOf(ReliabilityUtils.readStatus(context)) }

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) {
    reliabilityStatus = ReliabilityUtils.readStatus(context)
  }

  val requestNotificationPermission: () -> Unit = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      ReliabilityUtils.openNotificationSettings(context)
    }
  }

  // Re-check permissions & refresh ticking clock whenever returning to foreground
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        reliabilityStatus = ReliabilityUtils.readStatus(context)
        viewModel.refreshClock()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // Handle deep-link tap from notification
  LaunchedEffect(openMedicineId) {
    if (openMedicineId != null && openMedicineId > 0L) {
      viewModel.highlightMedicine(openMedicineId)
      navController.navigate(ROUTE_REMINDERS) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
      }
      onConsumeOpenMedicineId()
    }
  }

  // Collect snackbar events (with Undo for GIVEN)
  LaunchedEffect(Unit) {
    viewModel.uiEvents.collect { event ->
      when (event) {
        is UiEvent.ShowGivenSnackbar -> {
          val nextDueAt = event.token.newNextDueAt
          val message = if (event.token.scheduledNextAlarm && nextDueAt != null) {
            val nextTime = TimeUtils.formatTime(nextDueAt)
            val exactNote = if (event.token.usedExactAlarm) "" else " (inexact)"
            "${event.token.medicineName} given • Next at $nextTime$exactNote"
          } else {
            "${event.token.medicineName} given • Final dose (${event.token.givenTodayCount}/${event.token.dailyTargetCount}) — no more alarms today"
          }
          val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = "Undo",
            duration = SnackbarDuration.Long
          )
          if (result == SnackbarResult.ActionPerformed) {
            viewModel.undoGiven(event.token)
          }
        }
        is UiEvent.ShowMessage -> {
          snackbarHostState.showSnackbar(
            message = event.message,
            duration = SnackbarDuration.Short
          )
        }
      }
    }
  }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_REMINDERS
  val showTopLevelChrome = currentRoute != ROUTE_ADD_EDIT

  val navigateToTab: (String) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 840.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (showTopLevelChrome && !useNavRail) {
          NavigationBar {
            TopTabs.forEach { tab ->
              val selected = currentRoute == tab.route
              val label = stringResource(tab.labelRes)
              NavigationBarItem(
                selected = selected,
                onClick = { navigateToTab(tab.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = label
                  )
                },
                label = { Text(label) },
                modifier = Modifier.testTag("nav_tab_${tab.route}")
              )
            }
          }
        }
      },
      floatingActionButton = {
        AnimatedVisibility(
          visible = currentRoute == ROUTE_REMINDERS,
          enter = fadeIn(),
          exit = fadeOut()
        ) {
          ExtendedFloatingActionButton(
            onClick = {
              viewModel.prepareNewMedicineForm()
              navController.navigate(ROUTE_ADD_EDIT)
            },
            icon = {
              Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = stringResource(R.string.cd_add_medicine)
              )
            },
            text = { Text("Add Medicine") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.testTag("fab_add_medicine")
          )
        }
      }
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
      ) {
        if (showTopLevelChrome && useNavRail) {
          NavigationRail(modifier = Modifier.fillMaxHeight()) {
            Spacer(Modifier.weight(0.15f))
            TopTabs.forEach { tab ->
              val selected = currentRoute == tab.route
              val label = stringResource(tab.labelRes)
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTab(tab.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = label
                  )
                },
                label = { Text(label) },
                modifier = Modifier.testTag("rail_tab_${tab.route}")
              )
            }
            Spacer(Modifier.weight(1f))
          }
        }

        NavHost(
          navController = navController,
          startDestination = ROUTE_REMINDERS,
          modifier = Modifier.weight(1f)
        ) {
          composable(ROUTE_REMINDERS) {
            HomeScreen(
              medicines = medicines,
              nowMillis = nowMillis,
              defaultSnoozeMinutes = defaultSnooze,
              highlightedMedicineId = highlightedId,
              reliabilityStatus = reliabilityStatus,
              onRequestNotifications = requestNotificationPermission,
              onOpenExactAlarmSettings = { ReliabilityUtils.openExactAlarmSettings(context) },
              onOpenSettingsTab = { navigateToTab(ROUTE_SETTINGS) },
              onAddMedicine = {
                viewModel.prepareNewMedicineForm()
                navController.navigate(ROUTE_ADD_EDIT)
              },
              onEditMedicine = { medicineId ->
                viewModel.loadMedicineForEdit(medicineId)
                navController.navigate(ROUTE_ADD_EDIT)
              },
              onMarkGiven = { medicineId -> viewModel.markGiven(medicineId) },
              onSnooze = { medicineId, mins -> viewModel.snoozeMedicine(medicineId, mins) },
              onSetInitialTime = { medicineId, triggerAt ->
                viewModel.setInitialReminderTime(medicineId, triggerAt)
              },
              onMarkSkipped = { id, name -> viewModel.markSkipped(id, name) },
              onMarkMissed = { id, name -> viewModel.markMissed(id, name) },
              onToggleActive = { id, active, name -> viewModel.toggleActive(id, active, name) },
              onDeleteMedicine = { id, name -> viewModel.deleteMedicine(id, name) }
            )
          }

          composable(ROUTE_HISTORY) {
            HistoryScreen(
              history = history,
              medicines = medicines,
              selectedStatus = historyStatusFilter,
              selectedMedicineId = historyMedicineFilter,
              nowMillis = nowMillis,
              onSelectStatus = viewModel::setHistoryStatusFilter,
              onSelectMedicineId = viewModel::setHistoryMedicineFilter,
              onDeleteRecord = viewModel::deleteDoseRecord
            )
          }

          composable(ROUTE_SETTINGS) {
            SettingsScreen(
              reliabilityStatus = reliabilityStatus,
              defaultSnoozeMinutes = defaultSnooze,
              onRequestNotifications = requestNotificationPermission,
              onOpenNotificationSettings = { ReliabilityUtils.openNotificationSettings(context) },
              onOpenExactAlarmSettings = { ReliabilityUtils.openExactAlarmSettings(context) },
              onOpenFullScreenIntentSettings = { ReliabilityUtils.openFullScreenIntentSettings(context) },
              onOpenBatterySettings = { ReliabilityUtils.openBatteryOptimizationSettings(context) },
              onSelectDefaultSnooze = viewModel::updateDefaultSnoozeMinutes,
              onSendTestNotification = {
                val sent = NotificationHelper.showTestNotification(context)
                if (!sent) {
                  requestNotificationPermission()
                }
              },
              onTestRingingAlarm = {
                if (!reliabilityStatus.notificationsEnabled) {
                  requestNotificationPermission()
                }
                AlarmRingingService.startAlarm(
                  context = context,
                  payload = ActiveAlarmPayload(
                    medicineId = -99L,
                    medicineName = "Eye Drop A (Test)",
                    notes = "Preview alarm ringtone & screen • Does not log a dose",
                    intervalMinutes = 120,
                    originalDueAtMillis = System.currentTimeMillis(),
                    notificationId = NotificationHelper.TEST_NOTIFICATION_ID,
                    isSnoozeReminder = false,
                    defaultSnoozeMinutes = defaultSnooze,
                    todayGivenCount = 1,
                    dailyTargetCount = 6,
                    isTestAlarm = true
                  )
                )
              },
              onBuyMeACoffee = {
                val intent = Intent(
                  Intent.ACTION_VIEW,
                  Uri.parse("https://buymeacoffee.com/akextensions")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }.onFailure {
                  scope.launch {
                    snackbarHostState.showSnackbar("Unable to open browser.")
                  }
                }
              }
            )
          }

          composable(ROUTE_ADD_EDIT) {
            AddEditMedicineScreen(
              formState = formState,
              onNameChange = viewModel::updateFormName,
              onPresetFrequencyChange = viewModel::updateFormPresetFrequency,
              onCustomDailyTargetChange = viewModel::updateFormCustomDailyTarget,
              onIntervalHoursChange = viewModel::updateFormIntervalHours,
              onIntervalMinutesChange = viewModel::updateFormIntervalMinutes,
              onNotesChange = viewModel::updateFormNotes,
              onActiveChange = viewModel::updateFormActive,
              onInitialReminderChange = viewModel::updateFormInitialReminder,
              onSave = {
                viewModel.saveForm {
                  navController.popBackStack()
                }
              },
              onDelete = {
                val id = formState.editingId ?: return@AddEditMedicineScreen
                viewModel.deleteMedicine(id, formState.name.ifBlank { "medicine" }) {
                  navController.popBackStack()
                }
              },
              onBack = { navController.popBackStack() }
            )
          }
        }
      }
    }
  }

  LaunchedEffect(hasCompletedPermissionSetup, reliabilityStatus.allOptimal) {
    if (hasCompletedPermissionSetup == false && reliabilityStatus.allOptimal) {
      viewModel.markPermissionSetupCompleted()
    }
  }

  if (hasCompletedPermissionSetup == false && !reliabilityStatus.allOptimal) {
    PermissionSetupDialog(
      status = reliabilityStatus,
      onRequestNotifications = requestNotificationPermission,
      onOpenExactAlarmSettings = { ReliabilityUtils.openExactAlarmSettings(context) },
      onOpenFullScreenIntentSettings = { ReliabilityUtils.openFullScreenIntentSettings(context) },
      onOpenBatterySettings = { ReliabilityUtils.openBatteryOptimizationSettings(context) },
      onDone = { viewModel.markPermissionSetupCompleted() }
    )
  }
}
