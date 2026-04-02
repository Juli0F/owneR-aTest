package com.photoia.cleaner.client.device

import android.os.Build
import java.net.NetworkInterface

object DeviceInfoCollector {

    fun collect(): Map<String, String> {

        return mapOf(
            "manufacturer" to Build.MANUFACTURER,
            "model" to Build.MODEL,
            "android_version" to Build.VERSION.RELEASE,
            "sdk" to Build.VERSION.SDK_INT.toString(),
            "local_ip" to getLocalIp()
        )

    }

    /**
     * Get the device's LAN IP address (WiFi or ethernet).
     * Used by the server to locate the device on local network.
     */
    private fun getLocalIp(): String {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "unknown"
            for (intf in interfaces) {
                // Prefer wlan0 (WiFi), also accept eth0
                val name = intf.name ?: continue
                if (!name.startsWith("wlan") && !name.startsWith("eth")) continue

                val addresses = intf.inetAddresses
                for (addr in addresses) {
                    if (addr.isLoopbackAddress) continue
                    val ip = addr.hostAddress ?: continue
                    // Skip IPv6 link-local
                    if (ip.contains(":")) continue
                    return ip
                }
            }
        } catch (e: Exception) {
            // ignore
        }
        return "unknown"
    }

}