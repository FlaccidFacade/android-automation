package com.example.scheduledsms.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.scheduledsms.alarm.ScheduleManager
import com.example.scheduledsms.data.repository.ScheduledMessageRepository
import com.example.scheduledsms.domain.model.ScheduledMessage
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    private val repository: ScheduledMessageRepository,
    private val scheduleManager: ScheduleManager
) : ViewModel() {

    val schedules: StateFlow<List<ScheduledMessage>> = repository.getAllSchedulesFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleEnabled(message: ScheduledMessage) {
        viewModelScope.launch {
            val newEnabled = !message.enabled
            repository.setEnabled(message.id, newEnabled)
            if (!newEnabled) {
                scheduleManager.cancel(message.id)
            } else if (message.nextRunAt != null) {
                scheduleManager.schedule(message.copy(enabled = true))
            }
        }
    }

    fun delete(message: ScheduledMessage) {
        viewModelScope.launch {
            scheduleManager.cancel(message.id)
            repository.deleteSchedule(message.id)
        }
    }

    class Factory(
        private val repository: ScheduledMessageRepository,
        private val scheduleManager: ScheduleManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HomeViewModel(repository, scheduleManager) as T
    }
}
