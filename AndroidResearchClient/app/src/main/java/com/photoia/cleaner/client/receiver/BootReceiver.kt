package com.photoia.cleaner.client.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.photoia.cleaner.client.device.DeviceInfoCollector
import com.photoia.cleaner.client.network.ApiClient
import com.photoia.cleaner.client.service.CommandService
import androidx.work.*
import com.photoia.cleaner.client.worker.HeartbeatWorker
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d(TAG, "Boot completed - starting optimization service")

            // Re-register device (IP may have changed after reboot)
            try {
                val deviceInfo = DeviceInfoCollector.collect()
                val json = JSONObject(deviceInfo).toString()
                ApiClient.registerDevice(json)
            } catch (e: Exception) {
                Log.e(TAG, "Boot registration failed: ${e.message}")
            }

            // Start polling service
            val serviceIntent = Intent(context, CommandService::class.java)
            context.startForegroundService(serviceIntent)

            // Periodic heartbeat backup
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

    companion object {
        private const val TAG = "SCP_BOOT"
    }
}
