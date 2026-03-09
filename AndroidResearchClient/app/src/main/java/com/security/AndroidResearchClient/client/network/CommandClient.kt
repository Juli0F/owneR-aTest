package com.security.AndroidResearchClient.client.network

import android.util.Log
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

object CommandClient {

    private const val TAG = "RAT_NET"
    private const val BASE_URL = "http://10.0.2.2:8080"
    private val client = OkHttpClient()

    /**
     * Synchronous command fetch - for use in background threads (Service/Worker)
     */
    fun getCommandSync(deviceId: Int): String {
        val url = "$BASE_URL/command/$deviceId"
        val request = Request.Builder()
            .url(url)
            .build()
        return try {
            val response = client.newCall(request).execute()
            response.use { resp ->
                val body = resp.body?.string() ?: ""
                body
            }
        } catch (e: Exception) {
            Log.e(TAG, "GET $url FAILED: ${e.javaClass.simpleName}: ${e.message}")
            ""
        }
    }

    fun sendResultSync(deviceId: Int, command: String, result: String) {
        val url = "$BASE_URL/result"
        val json = JSONObject().apply {
            put("device_id", deviceId)
            put("command", command)
            put("result", result)
        }
        val body = json.toString()
            .toRequestBody("application/json".toMediaTypeOrNull())
        val request = Request.Builder()
            .url(url)
            .post(body)
            .build()
        try {
            val response = client.newCall(request).execute()
            response.use { resp ->
                Log.d(TAG, "POST $url -> ${resp.code}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "POST $url FAILED: ${e.javaClass.simpleName}: ${e.message}")
        }
    }
}
