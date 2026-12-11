package com.example.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppLanguage
import com.example.data.ScheduleDateUtils
import com.example.data.ScheduleEvent
import java.util.Calendar

object ReminderScheduler {
    private const val TAG = "ReminderScheduler"
    const val CHANNEL_ID = "schedule_reminders"
    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_START_TIME = "extra_start_time"
    const val EXTRA_REMIND_MIN = "extra_remind_min"
    const val EXTRA_DAY_OF_WEEK = "extra_day_of_week"
    const val EXTRA_WEEK_ISO = "extra_week_iso"
    const val EXTRA_IS_REPEATING = "extra_is_repeating"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Schedule Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Offline timetable reminders for your classes and tasks"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0L, 200L, 120L, 200L)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun scheduleEvent(context: Context, event: ScheduleEvent) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelEvent(context, event.id)
        if (event.remindMinutes < 0) return

        val triggerAtMillis = computeNextTriggerMillis(event) ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_EVENT_ID, event.id)
            putExtra(EXTRA_TITLE, event.title)
            putExtra(EXTRA_START_TIME, event.startTime)
            putExtra(EXTRA_REMIND_MIN, event.remindMinutes)
            putExtra(EXTRA_DAY_OF_WEEK, event.dayOfWeek)
            putExtra(EXTRA_WEEK_ISO, event.weekStartIso)
            putExtra(EXTRA_IS_REPEATING, event.weekStartIso == null)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeFor(event.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Falling back to inexact alarm for ${event.id}", e)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    fun cancelEvent(context: Context, eventId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeFor(eventId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun rescheduleAll(context: Context, events: List<ScheduleEvent>) {
        ensureChannel(context)
        events.forEach { scheduleEvent(context, it) }
    }

    fun computeNextTriggerMillis(event: ScheduleEvent, nowMillis: Long = System.currentTimeMillis()): Long? {
        val mins = ScheduleDateUtils.parseTimeMinutes(event.startTime) ?: return null
        val hour = mins / 60
        val minute = mins % 60
        val targetDayOfWeek = event.dayOfWeek.coerceIn(0, 6) + 1 // Calendar.SUNDAY..SATURDAY

        val trigger = Calendar.getInstance()
        val weekIso = event.weekStartIso
        if (!weekIso.isNullOrBlank()) {
            val weekStart = ScheduleDateUtils.parseIsoDate(weekIso) ?: return null
            trigger.timeInMillis = weekStart.timeInMillis
            trigger.add(Calendar.DAY_OF_YEAR, event.dayOfWeek.coerceIn(0, 6))
            trigger.set(Calendar.HOUR_OF_DAY, hour)
            trigger.set(Calendar.MINUTE, minute)
            trigger.set(Calendar.SECOND, 0)
            trigger.set(Calendar.MILLISECOND, 0)
            trigger.add(Calendar.MINUTE, -event.remindMinutes)
            return if (trigger.timeInMillis > nowMillis) trigger.timeInMillis else null
        } else {
            trigger.timeInMillis = nowMillis
            trigger.set(Calendar.HOUR_OF_DAY, hour)
            trigger.set(Calendar.MINUTE, minute)
            trigger.set(Calendar.SECOND, 0)
            trigger.set(Calendar.MILLISECOND, 0)
            val currentDow = trigger.get(Calendar.DAY_OF_WEEK)
            var diffDays = targetDayOfWeek - currentDow
            if (diffDays < 0) diffDays += 7
            trigger.add(Calendar.DAY_OF_YEAR, diffDays)
            trigger.add(Calendar.MINUTE, -event.remindMinutes)
            if (trigger.timeInMillis <= nowMillis) {
                trigger.add(Calendar.DAY_OF_YEAR, 7)
            }
            return trigger.timeInMillis
        }
    }

    fun showScheduleNotification(
        context: Context,
        notificationId: Int,
        title: String,
        startTime: String,
        remindMinutes: Int,
        language: AppLanguage
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val isEn = language == AppLanguage.EN
        val heading = when {
            remindMinutes > 0 -> if (isEn) "Starts in $remindMinutes min" else "$remindMinutes मिनेटमा सुरु"
            else -> if (isEn) "Starting now" else "अहिले सुरु हुँदैछ"
        }
        val body = "$title • $startTime"

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setContentTitle(heading)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (se: SecurityException) {
            Log.w(TAG, "Notification permission missing when posting reminder", se)
        }
    }

    fun showTestNotification(context: Context, language: AppLanguage) {
        val now = Calendar.getInstance()
        val time = ScheduleDateUtils.formatTime(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
        val title = if (language == AppLanguage.EN) "Schedule reminders active" else "सेड्युल रिमाइन्डर सक्रिय छ"
        showScheduleNotification(
            context = context,
            notificationId = 999001,
            title = title,
            startTime = time,
            remindMinutes = 10,
            language = language
        )
    }

    private fun requestCodeFor(eventId: String): Int = eventId.hashCode()
}
