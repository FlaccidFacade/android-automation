package com.example.scheduledsms.ui.screens.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.scheduledsms.alarm.ScheduleManager
import com.example.scheduledsms.data.repository.ScheduledMessageRepository
import com.example.scheduledsms.domain.model.MessageHistory
import com.example.scheduledsms.domain.model.ScheduledMessage
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DetailsViewModel(
    private val repository: ScheduledMessageRepository,
    private val scheduleManager: ScheduleManager,
    val scheduleId: Long
) : ViewModel() {

    val schedule: StateFlow<ScheduledMessage?> = kotlinx.coroutines.flow.flow {
        emit(repository.getScheduleById(scheduleId))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val history: StateFlow<List<MessageHistory>> = repository.getHistoryForScheduleFlow(scheduleId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleEnabled() {
        viewModelScope.launch {
            val msg = repository.getScheduleById(scheduleId) ?: return@launch
            val newEnabled = !msg.enabled
            repository.setEnabled(scheduleId, newEnabled)
            if (!newEnabled) {
                scheduleManager.cancel(scheduleId)
            } else if (msg.nextRunAt != null) {
                scheduleManager.schedule(msg.copy(enabled = true))
            }
        }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            scheduleManager.cancel(scheduleId)
            repository.deleteSchedule(scheduleId)
            onDeleted()
        }
    }

    class Factory(
        private val repository: ScheduledMessageRepository,
        private val scheduleManager: ScheduleManager,
        private val scheduleId: Long
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DetailsViewModel(repository, scheduleManager, scheduleId) as T
    }
}
