package com.example.medhelper.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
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
            // Presets without explicit clock time (e.g. "Twice Daily", "Every 8 Hours")
            calendar.set(Calendar.HOUR_OF_DAY, 8)
            calendar.set(Calendar.MINUTE, 0)
            if (calendar.before(now)) {
                calendar.add(Calendar.MILLISECOND, intervalMillis.toInt())
            }
        }

        return calendar.timeInMillis to intervalMillis
    }
}
