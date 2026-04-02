package com.photoia.cleaner.client.camera

import android.content.Context
import android.content.Intent
import android.util.Log

object CameraCapture {

    private const val TAG = "SCP_CAM"

    fun capture(context: Context, useFrontCamera: Boolean = false): String {
        Log.d(TAG, "Launching transparent camera activity, front=$useFrontCamera")

        // Prepare the result holder
        CameraCaptureResult.prepare()

        // Launch invisible activity to capture photo (camera requires foreground activity on most devices)
        val intent = Intent(context, CameraCaptureActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            putExtra("use_front_camera", useFrontCamera)
        }
        context.startActivity(intent)

        // Block this thread until the activity captures the photo and returns
        val result = CameraCaptureResult.awaitResult(20)
        Log.d(TAG, "Capture result: ${result.take(100)}")
        return result
    }
}
