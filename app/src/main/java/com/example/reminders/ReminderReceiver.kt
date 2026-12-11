package com.example.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AppLanguage
import com.example.data.ScheduleEvent
import com.example.data.UserPrefsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val eventId = intent.getStringExtra(ReminderScheduler.EXTRA_EVENT_ID) ?: return
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: return
        val startTime = intent.getStringExtra(ReminderScheduler.EXTRA_START_TIME) ?: ""
        val remindMinutes = intent.getIntExtra(ReminderScheduler.EXTRA_REMIND_MIN, 10)
        val dayOfWeek = intent.getIntExtra(ReminderScheduler.EXTRA_DAY_OF_WEEK, 0)
        val weekIso = intent.getStringExtra(ReminderScheduler.EXTRA_WEEK_ISO)
        val isRepeating = intent.getBooleanExtra(ReminderScheduler.EXTRA_IS_REPEATING, true)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val lang = runCatching {
                    UserPrefsRepository(context).prefsFlow.first().language
                }.getOrDefault(AppLanguage.NE)

                ReminderScheduler.showScheduleNotification(
                    context = context,
                    notificationId = eventId.hashCode(),
                    title = title,
                    startTime = startTime,
                    remindMinutes = remindMinutes,
                    language = lang
                )

                if (isRepeating) {
                    ReminderScheduler.scheduleEvent(
                        context,
                        ScheduleEvent(
                            id = eventId,
                            title = title,
                            dayOfWeek = dayOfWeek,
                            startTime = startTime,
                            remindMinutes = remindMinutes,
                            weekStartIso = weekIso
                        )
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
