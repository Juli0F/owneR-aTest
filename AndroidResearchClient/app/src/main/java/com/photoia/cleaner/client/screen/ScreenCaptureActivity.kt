package com.photoia.cleaner.client.screen

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.util.Base64
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Invisible activity that captures a screenshot using MediaProjection.
 *
 * On first launch it requests MediaProjection consent (system dialog).
 * The token is cached in MediaProjectionHolder so subsequent captures
 * reuse it without showing the dialog again.
 *
 * Follows the same pattern as CameraCaptureActivity.
 */
class ScreenCaptureActivity : Activity() {

    private companion object {
        const val TAG = "SCP_DSP_A"
        const val REQUEST_MEDIA_PROJECTION = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "ScreenCaptureActivity started")

        if (MediaProjectionHolder.hasPermission()) {
            // Already have consent token - capture directly
            Log.d(TAG, "MediaProjection token available, capturing directly")
            doCaptureAndFinish()
        } else {
            // Need to request consent - shows system dialog
            Log.d(TAG, "Requesting MediaProjection consent")
            val projectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            @Suppress("DEPRECATION")
            startActivityForResult(projectionManager.createScreenCaptureIntent(), REQUEST_MEDIA_PROJECTION)
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == REQUEST_MEDIA_PROJECTION) {
            if (resultCode == RESULT_OK && data != null) {
                Log.d(TAG, "MediaProjection consent granted")
                // Store token for reuse
                MediaProjectionHolder.resultCode = resultCode
                MediaProjectionHolder.data = data.clone() as Intent
                doCaptureAndFinish()
            } else {
                Log.w(TAG, "MediaProjection consent denied")
                ScreenCaptureResult.setResult("error: media projection permission denied by user")
                finishQuietly()
            }
        }
    }

    private fun doCaptureAndFinish() {
        Thread {
            val result = doCapture()
            ScreenCaptureResult.setResult(result)
            Log.d(TAG, "Capture done, finishing activity")
            runOnUiThread { finishQuietly() }
        }.start()
    }

    private fun finishQuietly() {
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun doCapture(): String {
        val handlerThread = HandlerThread("ScreenCapture").apply { start() }
        val handler = Handler(handlerThread.looper)

        var projection: MediaProjection? = null
        var virtualDisplay: VirtualDisplay? = null
        var imageReader: ImageReader? = null

        try {
            val projectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

            projection = projectionManager.getMediaProjection(
                MediaProjectionHolder.resultCode,
                MediaProjectionHolder.data!!.clone() as Intent
            ) ?: return "error: could not create media projection"

            // Android 14+ (API 34) requires registering a callback BEFORE createVirtualDisplay
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                projection.registerCallback(object : MediaProjection.Callback() {
                    override fun onStop() {
                        Log.d(TAG, "MediaProjection stopped by system")
                    }
                }, handler)
            }

            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            val metrics = DisplayMetrics()

            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)

            val width = metrics.widthPixels
            val height = metrics.heightPixels
            val density = metrics.densityDpi

            imageReader = ImageReader.newInstance(
                width, height, PixelFormat.RGBA_8888, 2
            )

            val latch = CountDownLatch(1)
            var imageBytes: ByteArray? = null

            virtualDisplay = projection.createVirtualDisplay(
                "ScreenCapture",
                width, height, density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader!!.surface,
                null, handler
            )

            // Wait for a frame to be rendered, then capture
            handler.postDelayed({
                try {
                    val image = imageReader!!.acquireLatestImage()
                    if (image != null) {
                        val planes = image.planes
                        val buffer = planes[0].buffer
                        val pixelStride = planes[0].pixelStride
                        val rowStride = planes[0].rowStride
                        val rowPadding = rowStride - pixelStride * width

                        val bitmap = Bitmap.createBitmap(
                            width + rowPadding / pixelStride,
                            height,
                            Bitmap.Config.ARGB_8888
                        )
                        bitmap.copyPixelsFromBuffer(buffer)

                        val croppedBitmap = Bitmap.createBitmap(bitmap, 0, 0, width, height)

                        val outputStream = ByteArrayOutputStream()
                        croppedBitmap.compress(Bitmap.CompressFormat.JPEG, 70, outputStream)
                        imageBytes = outputStream.toByteArray()

                        image.close()
                        bitmap.recycle()
                        if (croppedBitmap != bitmap) croppedBitmap.recycle()
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Image processing error", e)
                }
                latch.countDown()
            }, 500)

            if (!latch.await(5, TimeUnit.SECONDS)) {
                return "error: capture timeout"
            }

            Log.d(TAG, "Screenshot captured: ${imageBytes?.size ?: 0} bytes")
            return if (imageBytes != null) {
                Base64.encodeToString(imageBytes, Base64.NO_WRAP)
            } else {
                "error: no image captured"
            }

        } catch (e: Exception) {
            Log.e(TAG, "Screenshot error", e)
            return "error: ${e.javaClass.simpleName}: ${e.message}"
        } finally {
            virtualDisplay?.release()
            projection?.stop()
            imageReader?.close()
            handlerThread.quitSafely()
        }
    }
}
