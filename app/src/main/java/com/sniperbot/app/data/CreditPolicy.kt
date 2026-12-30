package com.sniperbot.app.data

/** limit == 0 মানে সীমা নেই। */
object CreditPolicy {
    fun level(used: Long, limit: Long): Int = when {
        limit <= 0 -> 0
        used >= limit -> 100
        used * 100 >= limit * 90 -> 90
        used * 100 >= limit * 80 -> 80
        else -> 0
    }

    fun canSpend(used: Long, limit: Long): Boolean = limit <= 0 || used < limit

    /** ৯০%-এ নতুন স্বয়ংক্রিয় কেনা বন্ধ। */
    fun allowsAutoBuy(used: Long, limit: Long): Boolean = level(used, limit) < 90
}
