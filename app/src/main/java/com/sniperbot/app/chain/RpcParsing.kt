package com.sniperbot.app.chain

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object RpcParsing {
    /** transaction ব্যর্থ হলে null; নাহলে static ও lookup-table থেকে আসা সব account। */
    fun accountKeys(transaction: JsonObject): List<String>? {
        val meta = transaction["meta"] as? JsonObject ?: return null
        if (meta["err"] != null && meta["err"] != JsonNull) return null
        val message = transaction["transaction"]!!.jsonObject["message"]!!.jsonObject
        val keys = message["accountKeys"]!!.jsonArray.map { it.jsonPrimitive.content }.toMutableList()
        (meta["loadedAddresses"] as? JsonObject)?.let { loaded ->
            listOf("writable", "readonly").forEach { name ->
                (loaded[name] as? JsonArray)?.forEach { keys += it.jsonPrimitive.content }
            }
        }
        return keys.distinct()
    }

    fun account(element: JsonElement, decodeBase64: (String) -> ByteArray): AccountData? {
        val obj = element as? JsonObject ?: return null
        val owner = (obj["owner"] as? JsonPrimitive)?.content ?: return null
        val data = (obj["data"] as? JsonArray)?.firstOrNull() as? JsonPrimitive ?: return null
        return AccountData(owner, decodeBase64(data.content))
    }
}
