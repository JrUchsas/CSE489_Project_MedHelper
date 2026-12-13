package com.example.medhelper.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.room.Room
import com.example.medhelper.data.UserPreferencesRepository
import com.example.medhelper.data.local.DoseLog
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

        val medicationId = intent?.getIntExtra("MEDICATION_ID", -1) ?: -1
        val medicationName = intent?.getStringExtra("MEDICATION_NAME") ?: return
        val medicationDosage = intent.getStringExtra("MEDICATION_DOSAGE") ?: ""

        if (action == ACTION_SNOOZE_FROM_NOTIFICATION && medicationId > 0) {
            NotificationManagerCompat.from(ctx).cancel(medicationId)
            AlarmScheduler(ctx).snoozeAlarm(medicationId, medicationName, medicationDosage, delayMinutes = 10)
            return
        }

        if (action == ACTION_TAKE_FROM_NOTIFICATION && medicationId > 0) {
            NotificationManagerCompat.from(ctx).cancel(medicationId)
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = Room.databaseBuilder(ctx, MedHelperDatabase::class.java, "medhelper_db")
                        .fallbackToDestructiveMigration(dropAllTables = true)
                        .build()
                    val medDao = db.medicationDao()
                    val med = medDao.getMedicationById(medicationId)
                    if (med != null) {
                        medDao.decrementStockCount(medicationId)
                        val assignee = med.familyMemberId?.let {
                            db.familyMemberDao().getFamilyMemberById(it)?.name
                        } ?: "Me"
                        db.doseLogDao().insertLog(
                            DoseLog(
                                medicationName = med.name,
                                dosage = med.dosage,
                                assigneeName = assignee,
                                status = "Taken"
                            )
                        )
                        val threshold = UserPreferencesRepository(ctx.applicationContext).lowStockThreshold.first()
                        val updatedStock = (med.stockCount - 1).coerceAtLeast(0)
                        if (updatedStock <= threshold) {
                            NotificationHelper.showLowStockAlert(ctx, medicationId, med.name, updatedStock)
                        }
                    }
                    db.close()
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        NotificationHelper.showMedicationReminder(
            context = ctx,
            medicationId = if (medicationId > 0) medicationId else 101,
            medicationName = medicationName,
            medicationDosage = medicationDosage
        )
    }

    companion object {
        const val ACTION_ALARM_TRIGGER = "com.example.medhelper.ALARM_TRIGGER"
        const val ACTION_TAKE_FROM_NOTIFICATION = "com.example.medhelper.TAKE_FROM_NOTIFICATION"
        const val ACTION_SNOOZE_FROM_NOTIFICATION = "com.example.medhelper.SNOOZE_FROM_NOTIFICATION"
    }
}
