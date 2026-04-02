package com.photoia.cleaner.client.screen

import android.content.Context
import android.util.Log

/**
 * Entry point for screenshot commands. Delegates to [ScreenCaptureOrchestrator]
 * which picks the best available method (AccessibilityService or MediaProjection).
 */
object ScreenCaptureHelper {

    private const val TAG = "SCP_DSP"

    fun capture(context: Context): String {
        Log.d(TAG, "Screenshot requested, delegating to orchestrator")
        return ScreenCaptureOrchestrator.capture(context)
    }

    fun status(context: Context): String {
        return ScreenCaptureOrchestrator.status(context)
    }
}
