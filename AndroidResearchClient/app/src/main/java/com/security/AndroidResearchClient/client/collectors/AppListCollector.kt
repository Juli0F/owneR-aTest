package com.security.AndroidResearchClient.client.collectors

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import org.json.JSONArray
import org.json.JSONObject

object AppListCollector {

    fun collect(context: Context): String {
        val pm = context.packageManager
        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        val jsonArray = JSONArray()

        for (app in apps) {
            val jsonObj = JSONObject()
            jsonObj.put("package", app.packageName)
            jsonObj.put("name", pm.getApplicationLabel(app).toString())
            jsonObj.put("system", (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0)
            jsonArray.put(jsonObj)
        }

        return jsonArray.toString()
    }
}
