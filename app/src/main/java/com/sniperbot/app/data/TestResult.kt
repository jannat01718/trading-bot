package com.sniperbot.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

sealed interface TestResult {
    data object Valid : TestResult
    data class Rejected(val reason: String) : TestResult
}

/** সার্ভারের উত্তর থেকে key ঠিক কিনা ঠিক করে। নেটওয়ার্ক ছাড়াই পরীক্ষা করা যায়। */
object ResponseCheck {
    fun evaluate(service: ApiService, status: Int, body: String): TestResult {
        if (status == 401 || status == 403) return TestResult.Rejected("key গ্রহণ হয়নি (HTTP $status)")
        if (service == ApiService.TELEGRAM && status == 404) return TestResult.Rejected("token ভুল (HTTP 404)")
        if (status == 429) return TestResult.Rejected("rate limit (HTTP 429), একটু পরে আবার চেষ্টা করুন")
        if (status != 200) return TestResult.Rejected("সার্ভার HTTP $status দিয়েছে")

        val json = runCatching { Json.parseToJsonElement(body) as? JsonObject }.getOrNull()
            ?: return TestResult.Rejected("উত্তর পড়া যায়নি")
        val ok = when (service) {
            ApiService.HELIUS -> "result" in json && "error" !in json
            ApiService.JUPITER -> "outAmount" in json
            ApiService.TELEGRAM -> (json["ok"] as? JsonPrimitive)?.content == "true"
            ApiService.PUMPPORTAL -> false
        }
        return if (ok) TestResult.Valid else TestResult.Rejected("প্রত্যাশিত উত্তর আসেনি")
    }
}
