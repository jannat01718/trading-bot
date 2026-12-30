package com.sniperbot.app.chain

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** বার্তায় কখনো URL বা key থাকে না। */
class RpcException(message: String) : Exception(message)

class Accounts(val slot: Long, val list: List<AccountData?>)

class RpcClient(
    private val apiKey: () -> String?,
    private val requestsPerSecond: () -> Int,
    /** প্রতিটি পাঠানো request-এর আগে; false দিলে পাঠানো হয় না। */
    private val spendCredit: () -> Boolean,
) {
    private val client = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).followRedirects(false).build()
    private val limiter = Mutex()
    private var nextSlotAt = 0L

    private suspend fun awaitTurn() = limiter.withLock {
        val wait = nextSlotAt - System.nanoTime()
        if (wait > 0) delay(wait / 1_000_000 + 1)
        nextSlotAt = System.nanoTime() + 1_000_000_000L / requestsPerSecond().coerceAtLeast(1)
    }

    private suspend fun call(method: String, params: JsonElement): JsonElement {
        val key = apiKey() ?: throw RpcException("Helius key নেই")
        val url = "https://mainnet.helius-rpc.com/".toHttpUrl().newBuilder().addQueryParameter("api-key", key).build()
        val body = buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", 1)
            put("method", method)
            put("params", params)
        }.toString()

        repeat(3) { attempt ->
            awaitTurn()
            if (!spendCredit()) throw RpcException("মাসিক credit সীমা শেষ")
            val request = Request.Builder().url(url)
                .post(body.toRequestBody("application/json".toMediaType())).build()
            val response = try {
                withContext(Dispatchers.IO) {
                    client.newCall(request).execute().use { it.code to it.body.string() }
                }
            } catch (e: IOException) {
                if (attempt == 2) throw RpcException("নেটওয়ার্ক সমস্যা (${e.javaClass.simpleName})")
                delay(1000L * (attempt + 1))
                return@repeat
            }
            val (status, text) = response
            if (status == 429) {
                delay(2000L * (attempt + 1))
                return@repeat
            }
            if (status != 200) throw RpcException("RPC HTTP $status")
            val json = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
                ?: throw RpcException("RPC উত্তর পড়া যায়নি")
            json["error"]?.let { error ->
                val code = (error as? JsonObject)?.get("code")?.toString()
                throw RpcException("RPC error $code")
            }
            return json["result"] ?: throw RpcException("RPC উত্তরে result নেই")
        }
        throw RpcException("RPC ব্যস্ত (rate limit)")
    }

    /** এখনো পাওয়া না গেলে null। */
    suspend fun getTransaction(signature: String): JsonObject? {
        val params = buildJsonArray {
            add(signature)
            addJsonObject {
                put("encoding", "json")
                put("commitment", "confirmed")
                put("maxSupportedTransactionVersion", 1)
            }
        }
        val result = call("getTransaction", params)
        return if (result == JsonNull) null else result.jsonObject
    }

    /** সবচেয়ে বড় token account-গুলো: (ঠিকানা, raw পরিমাণ)। */
    suspend fun largestAccounts(mint: String): List<Pair<String, java.math.BigInteger>> {
        val params = buildJsonArray { add(mint); addJsonObject { put("commitment", "confirmed") } }
        return call("getTokenLargestAccounts", params).jsonObject["value"]!!.jsonArray.map {
            val o = it.jsonObject
            o["address"]!!.jsonPrimitive.content to o["amount"]!!.jsonPrimitive.content.toBigInteger()
        }
    }

    suspend fun ownerBalance(owner: String, mint: String): java.math.BigInteger {
        val params = buildJsonArray {
            add(owner)
            addJsonObject { put("mint", mint) }
            addJsonObject { put("encoding", "base64"); put("commitment", "confirmed") }
        }
        return call("getTokenAccountsByOwner", params).jsonObject["value"]!!.jsonArray.sumOf {
            val account = RpcParsing.account(it.jsonObject["account"]!!) { d -> Base64.decode(d, Base64.DEFAULT) }
            account?.let(TokenAccount::amount) ?: throw RpcException("token account পড়া যায়নি")
        }
    }

    /** owner-এর ওই mint-এর token account-গুলোর ঠিকানা। */
    suspend fun tokenAccounts(owner: String, mint: String): List<String> {
        val params = buildJsonArray {
            add(owner)
            addJsonObject { put("mint", mint) }
            addJsonObject { put("encoding", "base64"); put("commitment", "confirmed") }
        }
        return call("getTokenAccountsByOwner", params).jsonObject["value"]!!.jsonArray.map {
            it.jsonObject["pubkey"]!!.jsonPrimitive.content
        }
    }

    suspend fun getAccounts(keys: List<String>): Accounts {
        require(keys.size <= 100)
        val params = buildJsonArray {
            addJsonArray { keys.forEach { add(it) } }
            addJsonObject {
                put("encoding", "base64")
                put("commitment", "confirmed")
            }
        }
        val result = call("getMultipleAccounts", params).jsonObject
        val slot = result["context"]!!.jsonObject["slot"]!!.jsonPrimitive.long
        val list = result["value"]!!.jsonArray.map { element ->
            RpcParsing.account(element) { Base64.decode(it, Base64.DEFAULT) }
        }
        return Accounts(slot, list)
    }
}
