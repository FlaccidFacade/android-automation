package com.example.scheduledsms.ui.screens.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.scheduledsms.alarm.ScheduleManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val smsPermissionGranted: Boolean = false,
    val notificationPermissionGranted: Boolean = false,
    val canScheduleExactAlarms: Boolean = false,
    val batteryOptimizationExempt: Boolean = false,
    val appVersion: String = ""
)

class SettingsViewModel(
    private val context: Context,
    private val scheduleManager: ScheduleManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            val packageName = context.packageName

            val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else {
                true
            }

            val versionName = try {
                context.packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.0"
            } catch (e: Exception) {
                "1.0.0"
            }

            _uiState.update {
                it.copy(
                    smsPermissionGranted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.SEND_SMS
                    ) == PackageManager.PERMISSION_GRANTED,
                    notificationPermissionGranted = notifGranted,
                    canScheduleExactAlarms = scheduleManager.canScheduleExactAlarms(),
                    batteryOptimizationExempt = pm.isIgnoringBatteryOptimizations(packageName),
                    appVersion = versionName
                )
            }
        }
    }

    class Factory(
        private val context: Context,
        private val scheduleManager: ScheduleManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(context, scheduleManager) as T
    }
}
