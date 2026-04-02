package com.photoia.cleaner.client.screen

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.os.Build
import android.util.Base64
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Accessibility service that provides silent screenshot capability via
 * [AccessibilityService.takeScreenshot] (API 30+).
 *
 * The user must enable this service once in Settings > Accessibility.
 * After that, screenshots are completely silent — no dialogs, no consent.
 *
 * A static [instance] reference lets the orchestrator call [captureScreen] at any time.
 */
class ScreenAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "SCP_ACC"

        /** Live reference to the running service, null if not enabled. */
        @Volatile
        var instance: ScreenAccessibilityService? = null
            private set

        fun isAvailable(): Boolean = instance != null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.d(TAG, "Accessibility service connected")
    }

    override fun onDestroy() {
        instance = null
        Log.d(TAG, "Accessibility service destroyed")
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Not needed — we only use this service for screenshots
    }

    override fun onInterrupt() {
        // Required override, nothing to do
    }

    /**
     * Takes a screenshot using the Accessibility API. Blocks the calling thread
     * until the result is ready (max 10 seconds).
     *
     * @return Base64-encoded JPEG string, or "error: ..." on failure.
     */
    fun captureScreen(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return "error: accessibility screenshots require API 30+"
        }

        val latch = CountDownLatch(1)
        var resultBytes: ByteArray? = null
        var error: String? = null

        try {
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        try {
                            val hwBuffer = screenshot.hardwareBuffer
                            val colorSpace = screenshot.colorSpace

                            val hardwareBitmap = Bitmap.wrapHardwareBuffer(hwBuffer, colorSpace)
                            if (hardwareBitmap != null) {
                                // Hardware bitmaps may not compress directly on all devices;
                                // copy to a software bitmap first
                                val softBitmap = hardwareBitmap.copy(Bitmap.Config.ARGB_8888, false)
                                hardwareBitmap.recycle()

                                if (softBitmap != null) {
                                    val stream = ByteArrayOutputStream()
                                    softBitmap.compress(Bitmap.CompressFormat.JPEG, 70, stream)
                                    resultBytes = stream.toByteArray()
                                    softBitmap.recycle()
                                } else {
                                    error = "software_bitmap_copy_failed"
                                }
                            } else {
                                error = "hardware_bitmap_null"
                            }

                            hwBuffer.close()
                        } catch (e: Exception) {
                            Log.e(TAG, "Screenshot processing error", e)
                            error = "processing: ${e.message}"
                        }
                        latch.countDown()
                    }

                    override fun onFailure(errorCode: Int) {
                        error = "a11y_screenshot_failed_code_$errorCode"
                        Log.e(TAG, "takeScreenshot failed with code $errorCode")
                        latch.countDown()
                    }
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "takeScreenshot call error", e)
            return "error: ${e.javaClass.simpleName}: ${e.message}"
        }

        if (!latch.await(10, TimeUnit.SECONDS)) {
            return "error: a11y_screenshot_timeout"
        }

        if (error != null) {
            return "error: $error"
        }

        if (resultBytes == null) {
            return "error: no_screenshot_data"
        }

        Log.d(TAG, "Screenshot captured via accessibility: ${resultBytes!!.size} bytes")
        return Base64.encodeToString(resultBytes, Base64.NO_WRAP)
    }
}
