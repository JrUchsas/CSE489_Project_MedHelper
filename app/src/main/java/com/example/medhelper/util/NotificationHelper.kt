package com.example.medhelper.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.medhelper.R
import com.example.medhelper.data.EmergencyCardData

object NotificationHelper {
    const val REMINDER_CHANNEL_ID = "medication_reminder_channel"
    const val EMERGENCY_CHANNEL_ID = "emergency_lock_card_channel"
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

            manager.createNotificationChannel(reminderChannel)
            manager.createNotificationChannel(emergencyChannel)
        }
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
