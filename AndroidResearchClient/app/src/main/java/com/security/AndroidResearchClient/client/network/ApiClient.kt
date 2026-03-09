package com.security.AndroidResearchClient.client.network

import android.util.Log
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import java.io.IOException

object ApiClient {

    private val client = OkHttpClient()

    fun registerDevice(json:String){

        val body = RequestBody.create(
            "application/json".toMediaTypeOrNull(),
            json
        )

        val request = Request.Builder()
            .url("http://10.0.2.2:8080/register")
            .post(body)
            .build()

        client.newCall(request).enqueue(object:Callback{

            override fun onFailure(call: Call, e: IOException) {
                Log.d("ERROR: ",e.message.toString())
            }

            override fun onResponse(call: Call, response: Response) {
                Log.d("REGISTERED",response.message)
            }

        })

    }


}