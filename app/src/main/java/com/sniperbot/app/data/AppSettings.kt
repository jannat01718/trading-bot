package com.sniperbot.app.data

import android.content.Context

/** গোপন নয় এমন সেটিং। */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var botWanted: Boolean
        get() = prefs.getBoolean("bot_wanted", false)
        set(value) { prefs.edit().putBoolean("bot_wanted", value).commit() }

    fun planId(service: ApiService): String? = service.plan(prefs.getString("plan_${service.name}", null))?.id

    fun monthlyCredits(service: ApiService): Long =
        prefs.getLong("credits_${service.name}", service.plan(planId(service))?.monthlyCredits ?: 0)

    fun requestsPerSecond(service: ApiService): Int =
        prefs.getInt("rps_${service.name}", service.plan(planId(service))?.requestsPerSecond ?: 0)

    fun selectPlan(service: ApiService, plan: Plan) {
        prefs.edit()
            .putString("plan_${service.name}", plan.id)
            .putLong("credits_${service.name}", plan.monthlyCredits)
            .putInt("rps_${service.name}", plan.requestsPerSecond)
            .apply()
    }

    fun setLimits(service: ApiService, monthlyCredits: Long, requestsPerSecond: Int) {
        prefs.edit()
            .putLong("credits_${service.name}", monthlyCredits)
            .putInt("rps_${service.name}", requestsPerSecond)
            .apply()
    }

    var pumpPortalPaidStream: Boolean
        get() = prefs.getBoolean("pumpportal_paid", false)
        set(value) { prefs.edit().putBoolean("pumpportal_paid", value).apply() }
}
