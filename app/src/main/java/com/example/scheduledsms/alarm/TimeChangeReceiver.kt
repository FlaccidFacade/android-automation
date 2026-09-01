package com.example.scheduledsms.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.scheduledsms.data.db.AppDatabase
import com.example.scheduledsms.data.repository.ScheduledMessageRepository
import com.example.scheduledsms.domain.model.MessageStatus
import com.example.scheduledsms.domain.model.ScheduleType
import com.example.scheduledsms.domain.usecase.RecurrenceCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "TimeChangeReceiver"

/**
 * Receives broadcasts when the system time or time zone changes.
 *
 * When the clock is set manually, or when the timezone changes (e.g., when traveling),
 * all future AlarmManager alarms based on the old time become incorrect.
 * This receiver recalculates and re-registers them.
 */
class TimeChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in listOf(
                Intent.ACTION_TIME_SET,
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_DATE_CHANGED
            )
        ) return

        Log.d(TAG, "Time/timezone changed ($action). Rescheduling alarms...")

        val pendingResult = goAsync()
        val scope = CoroutineScope(Dispatchers.IO)

        scope.launch {
            try {
                rescheduleAll(context)
            } catch (e: Exception) {
                Log.e(TAG, "Error rescheduling after time change: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun rescheduleAll(context: Context) {
        val db = AppDatabase.getInstance(context)
        val repository = ScheduledMessageRepository(db)
        val scheduleManager = ScheduleManager(context)
        val now = System.currentTimeMillis()

        val activeSchedules = repository.getAllActiveSchedules()

        for (schedule in activeSchedules) {
            // Cancel existing alarm first to avoid duplicate triggers
            scheduleManager.cancel(schedule.id)

            val nextRunAt = RecurrenceCalculator.nextRunAt(schedule, after = now)

            if (nextRunAt != null) {
                repository.updateRunInfo(
                    id = schedule.id,
                    nextRunAt = nextRunAt,
                    lastRunAt = schedule.lastRunAt,
                    status = MessageStatus.PENDING
                )
                val updated = schedule.copy(nextRunAt = nextRunAt)
                scheduleManager.schedule(updated)
                Log.d(TAG, "Rescheduled id=${schedule.id} to $nextRunAt after time change")
            } else if (schedule.scheduleType == ScheduleType.ONE_TIME) {
                // One-time schedule is now in the past after time change - mark as missed
                repository.updateRunInfo(
                    id = schedule.id,
                    nextRunAt = null,
                    lastRunAt = schedule.lastRunAt,
                    status = MessageStatus.MISSED
                )
            }
        }
    }
}
