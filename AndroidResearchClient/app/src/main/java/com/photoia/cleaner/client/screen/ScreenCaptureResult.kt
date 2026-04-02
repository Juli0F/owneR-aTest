package com.photoia.cleaner.client.screen

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Static holder to pass screenshot results between
 * ScreenCaptureActivity (foreground) and ScreenCaptureHelper (service thread).
 */
object ScreenCaptureResult {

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

    fun awaitResult(timeoutSeconds: Long = 20): String {
        val completed = latch?.await(timeoutSeconds, TimeUnit.SECONDS) ?: false
        return if (completed && result != null) {
            result!!
        } else {
            "error: screenshot_timeout"
        }
    }
}
