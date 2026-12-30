package com.sniperbot.app.strategy

import java.math.BigDecimal

/** ৬০ সেকেন্ড পর্যবেক্ষণের ফল। null মানে অজানা, কখনো "পাস" নয়। শতাংশ ০–১০০ স্কেলে। */
data class TokenFacts(
    val devBlacklisted: Boolean? = null,
    val devPercent: Double? = null,
    val top10Percent: Double? = null,
    val priceChangePercent: Double? = null,
    val buySellRatio: Double? = null,
    val liquiditySol: BigDecimal? = null,
    val priceImpactPercent: Double? = null,
    val mintAuthorityActive: Boolean? = null,
    val freezeAuthorityActive: Boolean? = null,
    val dangerousExtension: Boolean? = null,
    val reusedUnverifiedSocial: Boolean? = null,
    val devCleanTokens: Int? = null,
    val hasWebsite: Boolean = false,
    val hasX: Boolean = false,
    val hasTelegram: Boolean = false,
    val verified: Boolean = false,
)
