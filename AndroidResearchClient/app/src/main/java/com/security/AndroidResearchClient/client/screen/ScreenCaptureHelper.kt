package com.security.AndroidResearchClient.client.screen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.util.Base64
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

object ScreenCaptureHelper {

    private const val TAG = "RAT_SCREEN"

    fun capture(context: Context): String {
        if (!MediaProjectionHolder.hasPermission()) {
            return "error: media projection permission not granted"
        }

        val handlerThread = HandlerThread("ScreenCapture").apply { start() }
        val handler = Handler(handlerThread.looper)

        var projection: MediaProjection? = null
        var virtualDisplay: VirtualDisplay? = null
        var imageReader: ImageReader? = null

        try {
            val projectionManager = context.getSystemService(
                Context.MEDIA_PROJECTION_SERVICE
            ) as MediaProjectionManager

            projection = projectionManager.getMediaProjection(
                MediaProjectionHolder.resultCode,
                MediaProjectionHolder.data!!.clone() as android.content.Intent
            ) ?: return "error: could not create media projection"

            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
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
            return "error: ${e.message}"
        } finally {
            virtualDisplay?.release()
            projection?.stop()
            imageReader?.close()
            handlerThread.quitSafely()
        }
    }
}
