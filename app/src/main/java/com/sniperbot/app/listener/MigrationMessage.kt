package com.sniperbot.app.listener

import com.sniperbot.app.chain.Base58
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class MigrationMessage(val signature: String, val mint: String) {
    companion object {
        /**
         * PumpPortal-এর ডকে migration বার্তার field তালিকা নেই। তাই শুধু signature ও mint নেওয়া হয়,
         * আর বাকি সবকিছু on-chain থেকে যাচাই হয়।
         */
        fun parse(text: String): MigrationMessage? {
            val json = runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return null
            val signature = (json["signature"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
            val mint = (json["mint"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
            if (signature.length !in 64..90 || Base58.publicKey(mint) == null) return null
            return MigrationMessage(signature, mint)
        }
    }
}
