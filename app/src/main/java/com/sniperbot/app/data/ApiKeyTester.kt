package com.sniperbot.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiKeyTester {
    private val client = OkHttpClient.Builder()
        .callTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    /** key কখনো log বা error বার্তায় যায় না। */
    suspend fun test(service: ApiService, key: String): TestResult = withContext(Dispatchers.IO) {
        val request = when (service) {
            ApiService.HELIUS -> Request.Builder()
                .url(
                    "https://mainnet.helius-rpc.com/".toHttpUrl().newBuilder()
                        .addQueryParameter("api-key", key).build(),
                )
                .post(
                    """{"jsonrpc":"2.0","id":1,"method":"getSlot"}"""
                        .toRequestBody("application/json".toMediaType()),
                )
                .build()

            ApiService.JUPITER -> Request.Builder()
                .url(
                    "https://api.jup.ag/swap/v2/order?inputMint=So11111111111111111111111111111111111111112" +
                        "&outputMint=EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v&amount=1000000",
                )
                .header("x-api-key", key)
                .build()

            ApiService.TELEGRAM -> Request.Builder()
                .url("https://api.telegram.org/bot$key/getMe")
                .build()

            ApiService.PUMPPORTAL -> return@withContext TestResult.Rejected("এই key পরীক্ষা করা যায় না")
        }
        try {
            client.newCall(request).execute().use { response ->
                ResponseCheck.evaluate(service, response.code, response.body.string())
            }
        } catch (e: IOException) {
            TestResult.Rejected("সংযোগ হয়নি (${e.javaClass.simpleName})")
        }
    }
}
