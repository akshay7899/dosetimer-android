package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.alarm.NotificationHelper
import com.example.ui.DoseTimerApp
import com.example.ui.theme.DoseTimerTheme
import com.example.ui.viewmodel.DoseTimerViewModel

class MainActivity : ComponentActivity() {
  private var openMedicineId by mutableStateOf<Long?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    extractMedicineId(intent)

    val app = application as DoseTimerApplication

    setContent {
      DoseTimerTheme {
        val doseViewModel: DoseTimerViewModel = viewModel(
          factory = DoseTimerViewModel.Factory(app.repository)
        )
        DoseTimerApp(
          viewModel = doseViewModel,
          openMedicineId = openMedicineId,
          onConsumeOpenMedicineId = { openMedicineId = null }
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    extractMedicineId(intent)
  }

  private fun extractMedicineId(intent: Intent?) {
    val id = intent?.getLongExtra(NotificationHelper.EXTRA_MEDICINE_ID, -1L) ?: -1L
    if (id > 0L) {
      openMedicineId = id
    }
  }
}
