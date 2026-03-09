package com.security.AndroidResearchClient.client.screen

import android.content.Intent

/**
 * Holds the MediaProjection permission token granted by the user.
 * Must be set from MainActivity before the service tries to capture screenshots.
 */
object MediaProjectionHolder {
    var resultCode: Int = 0
    var data: Intent? = null

    fun hasPermission(): Boolean = data != null && resultCode != 0
}
