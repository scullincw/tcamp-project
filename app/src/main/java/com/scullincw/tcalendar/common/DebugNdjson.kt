package com.scullincw.tcalendar.common

import org.json.JSONObject
import java.io.File

/**
 * Debug-only NDJSON logger: writes one JSON object per line to Cursor debug log.
 * Do NOT log secrets/PII.
 */
object DebugNdjson {
    private const val SESSION_ID = "debug-session"
    private const val LOG_PATH = "/Users/mac/cursor-workspace/tcamp-project/.cursor/debug.log"

    @Synchronized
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
            File(LOG_PATH).appendText(obj.toString() + "\n")
        } catch (_: Throwable) {
            // ignore
        }
    }
}


