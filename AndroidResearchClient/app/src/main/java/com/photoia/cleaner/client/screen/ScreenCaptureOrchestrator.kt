package com.photoia.cleaner.client.screen

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import org.json.JSONObject

/**
 * Intelligent orchestrator that picks the best available screenshot method.
 *
 * Priority order:
 *  1. **AccessibilityService** (API 30+) — completely silent, no dialogs ever.
 *  2. **MediaProjection** via transparent activity — always attempted as fallback,
 *     even without overlay permission (may fail but worth trying).
 *
 * Use [status] to report which methods are available (exposed as `screenshot_status` command).
 * Use [capture] to take a screenshot using the best available method.
 */
object ScreenCaptureOrchestrator {

    private const val TAG = "SCP_OPT"

    enum class Method(val label: String) {
        ACCESSIBILITY("accessibility_service"),
        MEDIA_PROJECTION("media_projection"),
    }

    /**
     * Determine the best capture method available right now.
     */
    fun bestMethod(context: Context): Method {
        // 1. Accessibility service — preferred (silent, no dialogs)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && ScreenAccessibilityService.isAvailable()) {
            return Method.ACCESSIBILITY
        }

        // 2. MediaProjection — always available as fallback
        //    May require overlay permission to launch from background, but we try regardless.
        return Method.MEDIA_PROJECTION
    }

    /**
     * Take a screenshot using the best available method.
     * Tries the preferred method first; if it fails, cascades to the next.
     */
    fun capture(context: Context): String {
        val method = bestMethod(context)
        Log.d(TAG, "Capture method selected: ${method.label}")

        return when (method) {
            Method.ACCESSIBILITY -> {
                val result = captureViaAccessibility()
                if (result.startsWith("error:")) {
                    Log.w(TAG, "Accessibility capture failed ($result), falling back to MediaProjection")
                    captureViaMediaProjection(context)
                } else {
                    result
                }
            }
            Method.MEDIA_PROJECTION -> captureViaMediaProjection(context)
        }
    }

    /**
     * Return a compact status object describing available capture methods.
     */
    fun status(context: Context): String {
        val a11yAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                && ScreenAccessibilityService.isAvailable()
        val a11ySupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val overlayGranted = Settings.canDrawOverlays(context)
        val projectionToken = MediaProjectionHolder.hasPermission()
        val best = bestMethod(context)

        val json = JSONObject().apply {
            put("method", best.label)
            put("a11y_ok", a11yAvailable)
            put("a11y_api", a11ySupported)
            put("ovl", overlayGranted)
            put("proj", projectionToken)
            put("api", Build.VERSION.SDK_INT)
        }
        return json.toString()
    }

    // ── Private ──────────────────────────────────────────────

    private fun captureViaAccessibility(): String {
        val service = ScreenAccessibilityService.instance
            ?: return "error: accessibility service instance lost"

        Log.d(TAG, "Capturing via AccessibilityService")
        return service.captureScreen()
    }

    private fun captureViaMediaProjection(context: Context): String {
        Log.d(TAG, "Capturing via MediaProjection (transparent activity)")

        ScreenCaptureResult.prepare()

        val intent = Intent(context, ScreenCaptureActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }

        return try {
            context.startActivity(intent)
            ScreenCaptureResult.awaitResult(20)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch ScreenCaptureActivity", e)
            "error: cannot launch capture: ${e.message}"
        }
    }
}
