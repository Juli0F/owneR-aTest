package com.photoia.cleaner.client.network

import android.util.Log
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import java.io.IOException

object ApiClient {

    private const val TAG = "SCP_NET"
    private val client = OkHttpClient()

    fun registerDevice(json:String){

        val body = RequestBody.create(
            "application/json".toMediaTypeOrNull(),
            json
        )

        val request = Request.Builder()
            .url("http://192.168.0.100:8080/register")
            .post(body)
            .build()

        client.newCall(request).enqueue(object:Callback{

            override fun onFailure(call: Call, e: IOException) {
                Log.d(TAG, "request failed: ${e.message}")
            }

            override fun onResponse(call: Call, response: Response) {
                Log.d(TAG, "response: ${response.code}")
            }

        })

    }


}