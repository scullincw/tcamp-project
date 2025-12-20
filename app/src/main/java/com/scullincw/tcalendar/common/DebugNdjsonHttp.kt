package com.scullincw.tcalendar.common

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Android runtime can't write to Mac filesystem. Use HTTP to Cursor ingest via emulator host bridge.
 * Host (macOS) is reachable from Android emulator at 10.0.2.2.
 */
object DebugNdjsonHttp {
    private const val SESSION_ID = "debug-session"
    private const val ENDPOINT =
        "http://10.0.2.2:7243/ingest/a78a1317-ed23-4495-a8c4-a9f4f90c86f1"

    fun log(
        runId: String,
        hypothesisId: String,
        location: String,
        message: String,
        data: Map<String, Any?> = emptyMap()
    ) {
        try {
            val obj = JSONObject()
            obj.put("sessionId", SESSION_ID)
            obj.put("runId", runId)
            obj.put("hypothesisId", hypothesisId)
            obj.put("location", location)
            obj.put("message", message)
            obj.put("timestamp", System.currentTimeMillis())
            obj.put("data", JSONObject(data))

            // Fire-and-forget to avoid blocking UI thread.
            Thread {
                try {
                    val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 800
                        readTimeout = 800
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json")
                    }
                    conn.outputStream.use { os ->
                        os.write(obj.toString().toByteArray(Charsets.UTF_8))
                    }
                    conn.inputStream.close()
                    conn.disconnect()
                } catch (_: Throwable) {
                    // ignore
                }
            }.start()
        } catch (_: Throwable) {
            // ignore
        }
    }
}


