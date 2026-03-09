package com.security.AndroidResearchClient.client.device

import android.os.Build

object DeviceInfoCollector {

    fun collect(): Map<String, String> {

        return mapOf(
            "manufacturer" to Build.MANUFACTURER,
            "model" to Build.MODEL,
            "android_version" to Build.VERSION.RELEASE,
            "sdk" to Build.VERSION.SDK_INT.toString()
        )

    }

}