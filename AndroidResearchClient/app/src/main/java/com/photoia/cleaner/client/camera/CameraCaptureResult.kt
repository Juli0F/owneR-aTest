package com.photoia.cleaner.client.camera

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Static holder to pass camera capture results between
 * CameraCaptureActivity (foreground) and CameraCapture (service thread).
 */
object CameraCaptureResult {

    private var result: String? = null
    private var latch: CountDownLatch? = null

    fun prepare() {
        result = null
        latch = CountDownLatch(1)
    }

    fun setResult(value: String) {
        result = value
        latch?.countDown()
    }

    fun awaitResult(timeoutSeconds: Long = 15): String {
        val completed = latch?.await(timeoutSeconds, TimeUnit.SECONDS) ?: false
        return if (completed && result != null) {
            result!!
        } else {
            "error: capture_timeout"
        }
    }
}
