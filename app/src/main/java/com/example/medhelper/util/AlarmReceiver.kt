package com.example.medhelper.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.room.Room
import com.example.medhelper.R
import com.example.medhelper.data.UserPreferencesRepository
import com.example.medhelper.data.local.MedHelperDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        val ctx = context ?: return
        val action = intent?.action

        if (action == Intent.ACTION_BOOT_COMPLETED || action == "android.intent.action.QUICKBOOT_POWERON") {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val prefs = UserPreferencesRepository(ctx.applicationContext)
                    if (prefs.remindersEnabled.first()) {
                        val db = Room.databaseBuilder(ctx, MedHelperDatabase::class.java, "medhelper_db")
                            .fallbackToDestructiveMigration(dropAllTables = true)
                            .build()
                        val meds = db.medicationDao().getAllMedicationsSync()
                        val scheduler = AlarmScheduler(ctx)
                        meds.forEach { scheduler.scheduleAlarm(it) }
                        db.close()
                    }
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        val medicationId = intent?.getIntExtra("MEDICATION_ID", 101) ?: 101
        val medicationName = intent?.getStringExtra("MEDICATION_NAME") ?: return
        val medicationDosage = intent.getStringExtra("MEDICATION_DOSAGE") ?: ""

        NotificationHelper.ensureChannels(ctx)

        val contentText = if (medicationDosage.isNotBlank()) {
            "Time to take $medicationName ($medicationDosage)"
        } else {
            "Time to take $medicationName"
        }

        val builder = NotificationCompat.Builder(ctx, NotificationHelper.REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Medication Reminder")
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        with(NotificationManagerCompat.from(ctx)) {
            if (areNotificationsEnabled()) {
                notify(medicationId, builder.build())
            }
        }
    }

    companion object {
        const val ACTION_ALARM_TRIGGER = "com.example.medhelper.ALARM_TRIGGER"
    }
}
