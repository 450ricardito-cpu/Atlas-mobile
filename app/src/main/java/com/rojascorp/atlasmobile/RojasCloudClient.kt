package com.rojascorp.atlasmobile

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

object RojasCloudClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun uploadMessagesBackup(baseUrl: String, messages: List<WaMessageRecord>): Boolean {
        if (baseUrl.isBlank()) return false
        return try {
            val arr = JSONArray()
            for (m in messages) {
                arr.put(
                    JSONObject().apply {
                        put("source_app", "ATLAS Mobile Android")
                        put("user_email", "android@rojascorp.com")
                        put("category", "WhatsApp Grupos Backup")
                        put("title", "${m.groupName} · ${m.sender}")
                        put("content", m.text)
                        put("outcome", "Respaldado 6m")
                    }
                )
            }
            val body = arr.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder().url("${baseUrl.trimEnd('/')}/api/mobile-backup").post(body).build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    fun uploadFileBackup(baseUrl: String, file: File, mediaType: String, groupHint: String): Boolean {
        if (baseUrl.isBlank() || !file.exists()) return false
        return try {
            val multi = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("category", "Backup Celular ($mediaType)")
                .addFormDataPart("tags", groupHint)
                .addFormDataPart("file", file.name, file.asRequestBody("application/octet-stream".toMediaType()))
                .build()
            val req = Request.Builder().url("${baseUrl.trimEnd('/')}/api/mobile-file").post(multi).build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }
}
