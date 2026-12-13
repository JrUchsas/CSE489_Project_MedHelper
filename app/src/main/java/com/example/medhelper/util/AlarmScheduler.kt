package com.example.medhelper.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.medhelper.data.local.Medication
import java.util.Calendar
import java.util.regex.Pattern

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleAlarm(medication: Medication) {
        if (medication.id <= 0) return

        val (triggerAtMillis, intervalMillis) = parseSchedule(medication.schedule)

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_ALARM_TRIGGER
            putExtra("MEDICATION_ID", medication.id)
            putExtra("MEDICATION_NAME", medication.name)
            putExtra("MEDICATION_DOSAGE", medication.dosage)
            data = Uri.parse("medhelper://medication/${medication.id}")
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            medication.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.setRepeating(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            intervalMillis,
            pendingIntent
        )
    }

    fun snoozeAlarm(medicationId: Int, name: String, dosage: String, delayMinutes: Int = 10) {
        if (medicationId <= 0) return
        val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_ALARM_TRIGGER
            putExtra("MEDICATION_ID", medicationId)
            putExtra("MEDICATION_NAME", name)
            putExtra("MEDICATION_DOSAGE", dosage)
            data = Uri.parse("medhelper://snooze/$medicationId")
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            8000 + medicationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    fun cancelAlarm(medicationId: Int) {
        if (medicationId <= 0) return
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_ALARM_TRIGGER
            data = Uri.parse("medhelper://medication/$medicationId")
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            medicationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)

        val snoozeIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_ALARM_TRIGGER
            data = Uri.parse("medhelper://snooze/$medicationId")
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            8000 + medicationId,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(snoozePending)
    }

    private fun parseSchedule(schedule: String): Pair<Long, Long> {
        val normalized = schedule.trim().lowercase()
        val now = Calendar.getInstance()

        val intervalMillis = when {
            normalized.contains("every 8 hour") -> 8L * AlarmManager.INTERVAL_HOUR
            normalized.contains("twice") -> AlarmManager.INTERVAL_HALF_DAY
            normalized.contains("weekly") -> AlarmManager.INTERVAL_DAY * 7L
            else -> AlarmManager.INTERVAL_DAY
        }

        val timeMatcher = Pattern.compile("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").matcher(normalized)
        val calendar = Calendar.getInstance().apply {
            timeInMillis = System.currentTimeMillis()
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (timeMatcher.find()) {
            val rawHour = timeMatcher.group(1)?.toIntOrNull() ?: 8
            val minute = timeMatcher.group(2)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            val amPm = timeMatcher.group(3)

            val hour24 = when (amPm) {
                "am" -> if (rawHour == 12) 0 else rawHour.coerceIn(0, 23)
                "pm" -> if (rawHour == 12) 12 else (rawHour + 12).coerceIn(0, 23)
                else -> rawHour.coerceIn(0, 23)
            }
            calendar.set(Calendar.HOUR_OF_DAY, hour24)
            calendar.set(Calendar.MINUTE, minute)
            if (calendar.before(now)) {
                calendar.add(Calendar.DAY_OF_MONTH, 1)
            }
        } else {
            calendar.set(Calendar.HOUR_OF_DAY, 8)
            calendar.set(Calendar.MINUTE, 0)
            if (calendar.before(now)) {
                calendar.timeInMillis += intervalMillis
            }
        }

        return calendar.timeInMillis to intervalMillis
    }
}
