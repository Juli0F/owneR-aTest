package com.photoia.cleaner.client.camera

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.*
import android.media.ImageReader
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.util.Base64
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Invisible activity that captures a photo using Camera2 API.
 * Launched from CameraCapture when a take_photo command is received.
 * Uses a transparent theme so the user sees nothing.
 */
class CameraCaptureActivity : Activity() {

    private companion object {
        const val TAG = "SCP_CAM_A"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val useFrontCamera = intent.getBooleanExtra("use_front_camera", false)
        Log.d(TAG, "CameraCaptureActivity started, front=$useFrontCamera")

        // Run capture on background thread to not block UI
        Thread {
            val result = doCapture(useFrontCamera)
            CameraCaptureResult.setResult(result)
            Log.d(TAG, "Capture done, finishing activity")
            runOnUiThread {
                finish()
                // No closing animation
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            }
        }.start()
    }

    private fun doCapture(useFrontCamera: Boolean): String {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return "error: camera permission not granted"
        }

        val handlerThread = HandlerThread("CameraThread").apply { start() }
        val handler = Handler(handlerThread.looper)

        try {
            val cameraManager = getSystemService(CAMERA_SERVICE) as CameraManager

            val targetFacing = if (useFrontCamera)
                CameraCharacteristics.LENS_FACING_FRONT
            else
                CameraCharacteristics.LENS_FACING_BACK

            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.LENS_FACING) == targetFacing
            } ?: cameraManager.cameraIdList.firstOrNull()
            ?: return "error: no camera found"

            val characteristics = cameraManager.getCameraCharacteristics(cameraId)
            val map = characteristics.get(
                CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP
            ) ?: return "error: no stream config"

            val sizes = map.getOutputSizes(ImageFormat.JPEG)
            val targetSize = sizes.firstOrNull { it.width <= 1280 } ?: sizes.last()

            val imageReader = ImageReader.newInstance(
                targetSize.width, targetSize.height, ImageFormat.JPEG, 1
            )

            var imageBytes: ByteArray? = null
            val imageLatch = CountDownLatch(1)

            imageReader.setOnImageAvailableListener({ reader ->
                val image = reader.acquireLatestImage()
                if (image != null) {
                    val buffer = image.planes[0].buffer
                    imageBytes = ByteArray(buffer.remaining())
                    buffer.get(imageBytes!!)
                    image.close()
                }
                imageLatch.countDown()
            }, handler)

            // Open camera
            val cameraLatch = CountDownLatch(1)
            var cameraDevice: CameraDevice? = null
            var cameraError: String? = null

            cameraManager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    cameraLatch.countDown()
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    cameraError = "camera_disconnected"
                    cameraLatch.countDown()
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    cameraError = "camera_error_$error"
                    cameraLatch.countDown()
                }
            }, handler)

            if (!cameraLatch.await(10, TimeUnit.SECONDS)) {
                return "error: camera open timeout"
            }
            if (cameraError != null) {
                return "error: $cameraError"
            }
            if (cameraDevice == null) {
                return "error: camera_null"
            }

            val camera = cameraDevice!!

            // Create capture session
            val sessionLatch = CountDownLatch(1)
            var session: CameraCaptureSession? = null

            @Suppress("DEPRECATION")
            camera.createCaptureSession(
                listOf(imageReader.surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(s: CameraCaptureSession) {
                        session = s
                        sessionLatch.countDown()
                    }

                    override fun onConfigureFailed(s: CameraCaptureSession) {
                        sessionLatch.countDown()
                    }
                },
                handler
            )

            if (!sessionLatch.await(10, TimeUnit.SECONDS) || session == null) {
                camera.close()
                return "error: session config timeout"
            }

            // Auto-expose: send a repeating preview request first, then capture after delay
            val previewRequest = camera.createCaptureRequest(
                CameraDevice.TEMPLATE_PREVIEW
            ).apply {
                addTarget(imageReader.surface)
                set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
            }
            session!!.setRepeatingRequest(previewRequest.build(), null, handler)

            // Wait for auto-exposure to settle
            Thread.sleep(1000)

            // Stop preview and do actual capture
            session!!.stopRepeating()

            val captureRequest = camera.createCaptureRequest(
                CameraDevice.TEMPLATE_STILL_CAPTURE
            ).apply {
                addTarget(imageReader.surface)
                set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                set(CaptureRequest.JPEG_QUALITY, 80.toByte())
            }

            session!!.capture(captureRequest.build(), null, handler)

            if (!imageLatch.await(10, TimeUnit.SECONDS) || imageBytes == null) {
                session!!.close()
                camera.close()
                return "error: capture timeout"
            }

            session!!.close()
            camera.close()
            imageReader.close()

            Log.d(TAG, "Photo captured: ${imageBytes!!.size} bytes")
            return Base64.encodeToString(imageBytes, Base64.NO_WRAP)

        } catch (e: SecurityException) {
            return "error: security_exception: ${e.message}"
        } catch (e: Exception) {
            Log.e(TAG, "Capture error", e)
            return "error: ${e.javaClass.simpleName}: ${e.message}"
        } finally {
            handlerThread.quitSafely()
        }
    }
}
