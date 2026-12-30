package com.sniperbot.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.YearMonth
import java.time.ZoneOffset

/**
 * Helius credit-এর আনুমানিক হিসাব (UTC ক্যালেন্ডার মাস ধরে)।
 * আসল billing cycle ভিন্ন হতে পারে; সঠিক সংখ্যা Helius dashboard-এ।
 */
class CreditMeter(
    context: Context,
    private val limit: () -> Long,
    private val onLevel: (Int) -> Unit,
) {
    private val prefs = context.getSharedPreferences("credits", Context.MODE_PRIVATE)
    val used = MutableStateFlow(current())

    private fun month() = YearMonth.now(ZoneOffset.UTC).toString()
    private fun current(): Long = if (prefs.getString("month", null) == month()) prefs.getLong("used", 0) else 0

    /** সীমা শেষ হলে false; নাহলে credit গুনে true। */
    @Synchronized
    fun spend(credits: Long = 1): Boolean {
        val before = current()
        if (!CreditPolicy.canSpend(before, limit())) return false
        val after = before + credits
        val sameMonth = prefs.getString("month", null) == month()
        val notified = if (sameMonth) prefs.getInt("notified", 0) else 0
        val level = CreditPolicy.level(after, limit())
        prefs.edit()
            .putString("month", month())
            .putLong("used", after)
            .putInt("notified", maxOf(level, notified))
            .apply()
        used.value = after
        if (level > notified) onLevel(level)
        return true
    }
}
