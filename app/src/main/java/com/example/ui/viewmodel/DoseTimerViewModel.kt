package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DoseRecordWithMedicine
import com.example.data.DoseStatus
import com.example.data.DoseTimerRepository
import com.example.data.GivenUndoToken
import com.example.data.Medicine
import com.example.data.MedicineWithState
import com.example.data.ReminderStatus
import com.example.data.SettingsDataStore
import com.example.data.TimeUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface UiEvent {
  data class ShowGivenSnackbar(val token: GivenUndoToken) : UiEvent
  data class ShowMessage(val message: String) : UiEvent
}

data class AddEditFormState(
  val editingId: Long? = null,
  val name: String = "",
  val nameError: String? = null,
  val selectedPresetFrequency: Int = 4, // 2, 4, 6, or 0 for Custom
  val customDailyTarget: Int = 3,
  val intervalHours: Int = 3,
  val intervalMinutes: Int = 0,
  val intervalError: String? = null,
  val notes: String = "",
  val isActive: Boolean = true,
  val hasInitialReminder: Boolean = false,
  val initialReminderMillis: Long? = null,
  val isSaving: Boolean = false
) {
  val totalIntervalMinutes: Int
    get() = intervalHours * 60 + intervalMinutes

  val effectiveDailyTarget: Int
    get() = if (selectedPresetFrequency in listOf(2, 4, 6)) selectedPresetFrequency else customDailyTarget
}

class DoseTimerViewModel(
  private val repository: DoseTimerRepository
) : ViewModel() {

  val medicinesWithState: StateFlow<List<MedicineWithState>> = repository.medicinesWithState
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList()
    )

  val doseHistory: StateFlow<List<DoseRecordWithMedicine>> = repository.doseHistory
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList()
    )

  val defaultSnoozeMinutes: StateFlow<Int> = repository.defaultSnoozeMinutes
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = SettingsDataStore.DEFAULT_SNOOZE_MINUTES
    )

  val hasCompletedPermissionSetup: StateFlow<Boolean?> = repository.hasCompletedPermissionSetup
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = null
    )

  private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
  val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

  private val _highlightedMedicineId = MutableStateFlow<Long?>(null)
  val highlightedMedicineId: StateFlow<Long?> = _highlightedMedicineId.asStateFlow()

  private val _formState = MutableStateFlow(AddEditFormState())
  val formState: StateFlow<AddEditFormState> = _formState.asStateFlow()

  private val _historyStatusFilter = MutableStateFlow<DoseStatus?>(null)
  val historyStatusFilter: StateFlow<DoseStatus?> = _historyStatusFilter.asStateFlow()

  private val _historyMedicineFilter = MutableStateFlow<Long?>(null)
  val historyMedicineFilter: StateFlow<Long?> = _historyMedicineFilter.asStateFlow()

  private val _uiEvents = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
  val uiEvents: SharedFlow<UiEvent> = _uiEvents.asSharedFlow()

  init {
    viewModelScope.launch {
      while (isActive) {
        delay(10_000L)
        _nowMillis.value = System.currentTimeMillis()
      }
    }
  }

  fun refreshClock() {
    _nowMillis.value = System.currentTimeMillis()
  }

  fun highlightMedicine(medicineId: Long?) {
    _highlightedMedicineId.value = medicineId
  }

  fun setHistoryStatusFilter(status: DoseStatus?) {
    _historyStatusFilter.value = status
  }

  fun setHistoryMedicineFilter(medicineId: Long?) {
    _historyMedicineFilter.value = medicineId
  }

  fun prepareNewMedicineForm() {
    _formState.value = AddEditFormState()
  }

  fun loadMedicineForEdit(medicineId: Long) {
    viewModelScope.launch {
      val med = repository.getMedicineById(medicineId) ?: return@launch
      val pending = repository.getPendingAlarmByMedicineId(medicineId)
      val preset = when (med.frequencyPerDay) {
        2, 4, 6 -> med.frequencyPerDay
        else -> 0
      }
      _formState.value = AddEditFormState(
        editingId = med.id,
        name = med.name,
        selectedPresetFrequency = preset,
        customDailyTarget = if (preset == 0) med.frequencyPerDay.coerceIn(0, 24) else 3,
        intervalHours = med.intervalMinutes / 60,
        intervalMinutes = med.intervalMinutes % 60,
        notes = med.notes,
        isActive = med.isActive,
        hasInitialReminder = pending?.isExplicitInitialReminder == true && pending.isAlarmArmed,
        initialReminderMillis = if (pending?.isExplicitInitialReminder == true) pending.nextDueAt else null
      )
    }
  }

  fun updateFormName(value: String) {
    _formState.value = _formState.value.copy(name = value, nameError = null)
  }

  fun updateFormPresetFrequency(freq: Int) {
    val suggested = TimeUtils.suggestedIntervalMinutes(freq)
    _formState.value = if (suggested != null) {
      _formState.value.copy(
        selectedPresetFrequency = freq,
        intervalHours = suggested / 60,
        intervalMinutes = suggested % 60,
        intervalError = null
      )
    } else {
      _formState.value.copy(
        selectedPresetFrequency = 0,
        intervalError = null
      )
    }
  }

  fun updateFormCustomDailyTarget(count: Int) {
    _formState.value = _formState.value.copy(customDailyTarget = count.coerceIn(0, 24))
  }

  fun updateFormIntervalHours(hours: Int) {
    val clamped = hours.coerceIn(0, 72)
    _formState.value = _formState.value.copy(intervalHours = clamped, intervalError = null)
  }

  fun updateFormIntervalMinutes(minutes: Int) {
    val clamped = minutes.coerceIn(0, 59)
    _formState.value = _formState.value.copy(intervalMinutes = clamped, intervalError = null)
  }

  fun updateFormNotes(value: String) {
    _formState.value = _formState.value.copy(notes = value)
  }

  fun updateFormActive(isActive: Boolean) {
    _formState.value = _formState.value.copy(isActive = isActive)
  }

  fun updateFormInitialReminder(millis: Long?) {
    _formState.value = _formState.value.copy(
      hasInitialReminder = millis != null,
      initialReminderMillis = millis
    )
  }

  fun saveForm(onSaved: () -> Unit) {
    val current = _formState.value
    val trimmedName = current.name.trim()
    if (trimmedName.isEmpty()) {
      _formState.value = current.copy(nameError = "Please enter a medicine or eye-drop name.")
      return
    }
    if (current.totalIntervalMinutes <= 0) {
      _formState.value = current.copy(intervalError = "Interval must be at least 1 minute.")
      return
    }

    _formState.value = current.copy(isSaving = true)
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val initialAt = if (current.isActive && current.hasInitialReminder) {
        current.initialReminderMillis?.takeIf { it > now }
      } else {
        null
      }

      if (current.editingId == null) {
        repository.addMedicine(
          name = trimmedName,
          frequencyPerDay = current.effectiveDailyTarget,
          intervalMinutes = current.totalIntervalMinutes,
          notes = current.notes,
          isActive = current.isActive,
          initialReminderAtMillis = initialAt,
          nowMillis = now
        )
        _uiEvents.emit(UiEvent.ShowMessage("Added $trimmedName"))
      } else {
        val existing = repository.getMedicineById(current.editingId)
        if (existing != null) {
          repository.updateMedicine(
            medicine = existing.copy(
              name = trimmedName,
              frequencyPerDay = current.effectiveDailyTarget,
              intervalMinutes = current.totalIntervalMinutes,
              notes = current.notes,
              isActive = current.isActive
            ),
            initialReminderAtMillis = initialAt,
            updateInitialReminder = current.hasInitialReminder && initialAt != null,
            nowMillis = now
          )
          _uiEvents.emit(UiEvent.ShowMessage("Saved $trimmedName"))
        }
      }
      _formState.value = AddEditFormState()
      _nowMillis.value = System.currentTimeMillis()
      onSaved()
    }
  }

  fun markGiven(medicineId: Long) {
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val token = repository.markGiven(medicineId, now)
      _nowMillis.value = now
      _highlightedMedicineId.value = null
      if (token != null) {
        _uiEvents.emit(UiEvent.ShowGivenSnackbar(token))
      }
    }
  }

  fun undoGiven(token: GivenUndoToken) {
    viewModelScope.launch {
      repository.undoGiven(token, System.currentTimeMillis())
      _nowMillis.value = System.currentTimeMillis()
      _uiEvents.emit(UiEvent.ShowMessage("Undid ${token.medicineName} dose"))
    }
  }

  fun snoozeMedicine(medicineId: Long, minutes: Int? = null) {
    viewModelScope.launch {
      val snoozeMins = minutes ?: defaultSnoozeMinutes.value
      val snoozeAt = repository.snoozeMedicine(medicineId, snoozeMins, System.currentTimeMillis())
      _nowMillis.value = System.currentTimeMillis()
      if (snoozeAt != null) {
        _uiEvents.emit(
          UiEvent.ShowMessage("Snoozed until ${TimeUtils.formatTime(snoozeAt)} (dose not marked given)")
        )
      }
    }
  }

  fun setInitialReminderTime(medicineId: Long, triggerAtMillis: Long) {
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      if (triggerAtMillis <= now) {
        _uiEvents.emit(UiEvent.ShowMessage("Choose a future reminder time."))
        return@launch
      }
      repository.setInitialReminderTime(medicineId, triggerAtMillis, now)
      _nowMillis.value = now
      _uiEvents.emit(UiEvent.ShowMessage("One-time reminder set for ${TimeUtils.formatTime(triggerAtMillis)}"))
    }
  }

  fun markSkipped(medicineId: Long, medicineName: String) {
    viewModelScope.launch {
      repository.markNonGiven(medicineId, DoseStatus.SKIPPED, System.currentTimeMillis())
      _nowMillis.value = System.currentTimeMillis()
      _uiEvents.emit(UiEvent.ShowMessage("Marked $medicineName as skipped"))
    }
  }

  fun markMissed(medicineId: Long, medicineName: String) {
    viewModelScope.launch {
      repository.markNonGiven(medicineId, DoseStatus.MISSED, System.currentTimeMillis())
      _nowMillis.value = System.currentTimeMillis()
      _uiEvents.emit(UiEvent.ShowMessage("Marked $medicineName as missed"))
    }
  }

  fun toggleActive(medicineId: Long, isActive: Boolean, medicineName: String) {
    viewModelScope.launch {
      repository.toggleActive(medicineId, isActive, System.currentTimeMillis())
      _nowMillis.value = System.currentTimeMillis()
      val msg = if (isActive) "Resumed $medicineName" else "Paused $medicineName & canceled pending alarm"
      _uiEvents.emit(UiEvent.ShowMessage(msg))
    }
  }

  fun deleteMedicine(medicineId: Long, medicineName: String, onDeleted: () -> Unit = {}) {
    viewModelScope.launch {
      repository.deleteMedicine(medicineId)
      _nowMillis.value = System.currentTimeMillis()
      _uiEvents.emit(UiEvent.ShowMessage("Deleted $medicineName"))
      onDeleted()
    }
  }

  fun deleteDoseRecord(recordId: Long) {
    viewModelScope.launch {
      repository.deleteDoseRecord(recordId)
      _uiEvents.emit(UiEvent.ShowMessage("Removed history entry"))
    }
  }

  fun updateDefaultSnoozeMinutes(minutes: Int) {
    viewModelScope.launch {
      repository.setDefaultSnoozeMinutes(minutes)
    }
  }

  fun markPermissionSetupCompleted() {
    viewModelScope.launch {
      repository.setPermissionSetupCompleted(true)
    }
  }

  fun countByStatus(list: List<MedicineWithState>, now: Long): Triple<Int, Int, Int> {
    var dueOrOverdue = 0
    var upcoming = 0
    var active = 0
    for (item in list) {
      if (item.medicine.isActive) active++
      when (item.deriveStatus(now)) {
        ReminderStatus.OVERDUE, ReminderStatus.DUE -> dueOrOverdue++
        ReminderStatus.UPCOMING, ReminderStatus.SNOOZED -> upcoming++
        else -> Unit
      }
    }
    return Triple(dueOrOverdue, upcoming, active)
  }

  class Factory(private val repository: DoseTimerRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(DoseTimerViewModel::class.java)) {
        return DoseTimerViewModel(repository) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
