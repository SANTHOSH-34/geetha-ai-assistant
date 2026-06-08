package com.geetha.geetha.services

import android.content.Context
import com.geetha.geetha.models.RecognizedResult
import com.geetha.geetha.models.ResponseResult
import java.util.Locale

class IntentRouter(
    private val context: Context,
    private val localQueryService: LocalQueryService,
    private val llmService: LLMService
) {

    suspend fun route(rr: RecognizedResult): ResponseResult {
        val lower = rr.text.lowercase(Locale.getDefault())
        android.util.Log.d("IntentRouter", "Routing query: '${rr.text}' (lowercase: '$lower')")

        return when {
            isTimeQuery(lower) -> {
                android.util.Log.d("IntentRouter", "Detected LOCAL_QUERY: time")
                val t = localQueryService.getTime()
                ResponseResult("The time is $t", rr.langCode)
            }

            isBatteryQuery(lower) -> {
                android.util.Log.d("IntentRouter", "Detected LOCAL_QUERY: battery")
                val b = localQueryService.getBattery(context)
                ResponseResult("Battery is $b percent", rr.langCode)
            }

            isWifiQuery(lower) -> {
                android.util.Log.d("IntentRouter", "Detected LOCAL_QUERY: connectivity")
                val w = localQueryService.getWifiStatus(context)
                ResponseResult("Connectivity is $w", rr.langCode)
            }

            else -> {
                android.util.Log.d("IntentRouter", "Detected WEB_QUERY, routing to LLMService")
                val ans = llmService.askWithSearch(rr.text, rr.langCode)
                android.util.Log.d("IntentRouter", "LLMService returned answer (length: ${ans.text.length})")
                ResponseResult(ans.text, rr.langCode)
            }
        }
    }

    private fun isTimeQuery(text: String): Boolean =
        text.contains("time") || text.contains("what time") || text.contains("current time") ||
        text.contains("clock") || text.contains("hour")

    private fun isBatteryQuery(text: String): Boolean =
        text.contains("battery") || text.contains("power") || text.contains("charge") ||
        text.contains("battery percentage") || text.contains("battery level")

    private fun isWifiQuery(text: String): Boolean =
        text.contains("wifi") || text.contains("wi-fi") || text.contains("internet") ||
        text.contains("connection") || text.contains("network") || text.contains("connectivity")
}

