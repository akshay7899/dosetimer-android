package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dosetimer_settings")

class SettingsDataStore(private val context: Context) {
  companion object {
    private val KEY_DEFAULT_SNOOZE_MINUTES = intPreferencesKey("default_snooze_minutes")
    private val KEY_PERMISSION_SETUP_DONE = booleanPreferencesKey("permission_setup_done")
    const val DEFAULT_SNOOZE_MINUTES = 10
    val SNOOZE_OPTIONS = listOf(5, 10, 15, 30)
  }

  val defaultSnoozeMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
    prefs[KEY_DEFAULT_SNOOZE_MINUTES] ?: DEFAULT_SNOOZE_MINUTES
  }

  val hasCompletedPermissionSetup: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[KEY_PERMISSION_SETUP_DONE] ?: false
  }

  suspend fun getDefaultSnoozeMinutesOnce(): Int {
    return defaultSnoozeMinutes.first()
  }

  suspend fun setDefaultSnoozeMinutes(minutes: Int) {
    context.dataStore.edit { prefs ->
      prefs[KEY_DEFAULT_SNOOZE_MINUTES] = minutes.coerceIn(1, 120)
    }
  }

  suspend fun setPermissionSetupCompleted(completed: Boolean) {
    context.dataStore.edit { prefs ->
      prefs[KEY_PERMISSION_SETUP_DONE] = completed
    }
  }
}
