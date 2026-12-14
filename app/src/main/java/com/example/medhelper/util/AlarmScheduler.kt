package com.example.medhelper.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.medhelper.data.local.Medication
import java.util.Calendar

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleAlarm(medication: Medication) {
        if (medication.id <= 0) return

        // Clear any prior alarms for this medication before re-scheduling slots
        cancelAlarm(medication.id)

        val entries = parseScheduleEntries(medication.schedule)
        entries.forEachIndexed { slotIndex, (triggerAtMillis, intervalMillis) ->
            val requestCode = slotRequestCode(medication.id, slotIndex)
            val intent = Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_ALARM_TRIGGER
                putExtra("MEDICATION_ID", medication.id)
                putExtra("MEDICATION_SLOT", slotIndex)
                putExtra("MEDICATION_NAME", medication.name)
                putExtra("MEDICATION_DOSAGE", medication.dosage)
                data = Uri.parse("medhelper://medication/${medication.id}/$slotIndex")
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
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

        // Legacy single-slot PendingIntent cleanup
        val legacyIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_ALARM_TRIGGER
            data = Uri.parse("medhelper://medication/$medicationId")
        }
        PendingIntent.getBroadcast(
            context,
            medicationId,
            legacyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        ).let { alarmManager.cancel(it) }

        // Multi-timestamp slot PendingIntent cleanup (up to 4 slots per med)
        for (slotIndex in 0..3) {
            val slotIntent = Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_ALARM_TRIGGER
                data = Uri.parse("medhelper://medication/$medicationId/$slotIndex")
            }
            PendingIntent.getBroadcast(
                context,
                slotRequestCode(medicationId, slotIndex),
                slotIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            ).let { alarmManager.cancel(it) }
        }

        val snoozeIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_ALARM_TRIGGER
            data = Uri.parse("medhelper://snooze/$medicationId")
        }
        PendingIntent.getBroadcast(
            context,
            8000 + medicationId,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        ).let { alarmManager.cancel(it) }
    }

    private fun slotRequestCode(medicationId: Int, slotIndex: Int): Int =
        medicationId * 10 + slotIndex

    private fun parseScheduleEntries(schedule: String): List<Pair<Long, Long>> {
        val normalized = schedule.trim().lowercase()
        val now = Calendar.getInstance()
        val times = ScheduleHelper.extractAllTimes(schedule)
        val dosesPerDay = ScheduleHelper.targetDosesPerDay(normalized)

        // When multiple explicit timestamps are provided, schedule each daily repeating alarm
        if (times.size >= 2) {
            val interval = if (normalized.contains("weekly")) AlarmManager.INTERVAL_DAY * 7L else AlarmManager.INTERVAL_DAY
            return times.map { (hour24, minute) ->
                val cal = Calendar.getInstance().apply {
                    timeInMillis = System.currentTimeMillis()
                    set(Calendar.HOUR_OF_DAY, hour24)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    if (before(now)) add(Calendar.DAY_OF_MONTH, 1)
                }
                cal.timeInMillis to interval
            }
        }

        val intervalMillis = when {
            normalized.contains("weekly") -> AlarmManager.INTERVAL_DAY * 7L
            dosesPerDay >= 3 -> 8L * AlarmManager.INTERVAL_HOUR
            dosesPerDay == 2 -> AlarmManager.INTERVAL_HALF_DAY
            else -> AlarmManager.INTERVAL_DAY
        }

        val (hour24, minute) = times.firstOrNull() ?: (8 to 0)
        val cal = Calendar.getInstance().apply {
            timeInMillis = System.currentTimeMillis()
            set(Calendar.HOUR_OF_DAY, hour24)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_MONTH, 1)
        }
        return listOf(cal.timeInMillis to intervalMillis)
    }
}
