package com.sniperbot.app.service

import android.content.Context
import java.math.BigInteger

class DevState(val developer: String, val amount: BigInteger, val accounts: List<String>)

/** রিস্টার্টেও থাকে: কেনার সময় ডেভের balance, আর blacklist। */
class DevWatch(context: Context) {
    private val prefs = context.getSharedPreferences("devwatch", Context.MODE_PRIVATE)

    fun save(mint: String, developer: String, accounts: List<String>, amount: BigInteger) {
        prefs.edit().putString("mint:$mint", "$developer|$amount|${accounts.joinToString(",")}").apply()
    }

    fun load(mint: String): DevState? {
        val parts = prefs.getString("mint:$mint", null)?.split("|") ?: return null
        return DevState(parts[0], parts[1].toBigInteger(), parts[2].split(",").filter { it.isNotEmpty() })
    }

    fun isBlacklisted(developer: String): Boolean = prefs.contains("black:$developer")

    fun blacklist(developer: String) = setBlacklisted(developer, true)

    fun setBlacklisted(developer: String, blocked: Boolean) {
        val edit = prefs.edit()
        if (blocked) edit.putBoolean("black:$developer", true) else edit.remove("black:$developer")
        edit.apply()
    }
}
