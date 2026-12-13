package com.example.medhelper.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.medhelper.MainActivity
import com.example.medhelper.R
import com.example.medhelper.data.EmergencyCardData

object NotificationHelper {
    const val REMINDER_CHANNEL_ID = "medication_reminder_channel"
    const val EMERGENCY_CHANNEL_ID = "emergency_lock_card_channel"
    const val LOW_STOCK_CHANNEL_ID = "low_stock_alert_channel"
    private const val EMERGENCY_NOTIFICATION_ID = 9001

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val reminderChannel = NotificationChannel(
                REMINDER_CHANNEL_ID,
                "Medication Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for scheduled medication alarms"
            }

            val emergencyChannel = NotificationChannel(
                EMERGENCY_CHANNEL_ID,
                "Emergency Medical Card",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Lock-screen accessible emergency medical info"
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }

            val lowStockChannel = NotificationChannel(
                LOW_STOCK_CHANNEL_ID,
                "Low Stock & Refill Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts when remaining medication stock is low"
            }

            manager.createNotificationChannel(reminderChannel)
            manager.createNotificationChannel(emergencyChannel)
            manager.createNotificationChannel(lowStockChannel)
        }
    }

    fun showMedicationReminder(
        context: Context,
        medicationId: Int,
        medicationName: String,
        medicationDosage: String
    ) {
        ensureChannels(context)
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            medicationId * 10 + 1,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val takeIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_TAKE_FROM_NOTIFICATION
            putExtra("MEDICATION_ID", medicationId)
            putExtra("MEDICATION_NAME", medicationName)
            putExtra("MEDICATION_DOSAGE", medicationDosage)
        }
        val takePendingIntent = PendingIntent.getBroadcast(
            context,
            medicationId * 10 + 2,
            takeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_SNOOZE_FROM_NOTIFICATION
            putExtra("MEDICATION_ID", medicationId)
            putExtra("MEDICATION_NAME", medicationName)
            putExtra("MEDICATION_DOSAGE", medicationDosage)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            medicationId * 10 + 3,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (medicationDosage.isNotBlank()) {
            "Time to take $medicationName ($medicationDosage)"
        } else {
            "Time to take $medicationName"
        }

        val builder = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Medication Reminder")
            .setContentText(contentText)
            .setContentIntent(openPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .addAction(0, "Mark Taken", takePendingIntent)
            .addAction(0, "Snooze 10m", snoozePendingIntent)

        manager.notify(medicationId, builder.build())
    }

    fun showLowStockAlert(context: Context, medicationId: Int, medicationName: String, remainingCount: Int) {
        ensureChannels(context)
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            5000 + medicationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = if (remainingCount <= 0) {
            "$medicationName is out of stock. Time to refill."
        } else {
            "Only $remainingCount pill${if (remainingCount == 1) "" else "s"} of $medicationName remaining."
        }

        val builder = NotificationCompat.Builder(context, LOW_STOCK_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Low Stock Alert")
            .setContentText(text)
            .setContentIntent(openPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)

        manager.notify(5000 + medicationId, builder.build())
    }

    fun updateEmergencyNotification(context: Context, data: EmergencyCardData) {
        ensureChannels(context)
        val manager = NotificationManagerCompat.from(context)

        val hasContent = data.bloodGroup.isNotBlank() ||
            data.conditions.isNotBlank() ||
            data.allergies.isNotBlank() ||
            data.contactName.isNotBlank() ||
            data.contactPhone.isNotBlank()

        if (!data.lockScreenEnabled || !hasContent) {
            manager.cancel(EMERGENCY_NOTIFICATION_ID)
            return
        }

        if (!manager.areNotificationsEnabled()) return

        val summaryParts = buildList {
            if (data.bloodGroup.isNotBlank()) add("Blood: ${data.bloodGroup}")
            if (data.allergies.isNotBlank()) add("Allergies: ${data.allergies}")
            if (data.conditions.isNotBlank()) add("Conditions: ${data.conditions}")
            if (data.contactName.isNotBlank() || data.contactPhone.isNotBlank()) {
                add("ICE: ${data.contactName} ${data.contactPhone}".trim())
            }
        }
        val body = summaryParts.joinToString(" • ")

        val builder = NotificationCompat.Builder(context, EMERGENCY_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Emergency Medical ID")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        manager.notify(EMERGENCY_NOTIFICATION_ID, builder.build())
    }

    fun showTestReminder(context: Context): Boolean {
        ensureChannels(context)
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false

        val builder = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Med Help Test Reminder")
            .setContentText("Medication reminder notifications are working properly.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        manager.notify(9002, builder.build())
        return true
    }
}
