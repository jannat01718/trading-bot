package com.sniperbot.app.filter

import com.sniperbot.app.strategy.TokenFacts

enum class Rule(val label: String) {
    BLACKLIST("ডেভ blacklist-এ"), DEV_SHARE("ডেভের ভাগ বেশি"), TOP10("শীর্ষ ১০-এর ভাগ বেশি"),
    PRICE_DROP("দাম বেশি পড়েছে"), SOCIAL_REUSE("অন্যের সোশ্যাল লিংক"), MINT_AUTH("mint authority চালু"),
    FREEZE_AUTH("freeze authority চালু"), EXTENSION("ঝুঁকির Token-2022 extension"),
    LIQUIDITY("liquidity কম"), IMPACT("price impact বেশি"),
}

data class FilterConfig(
    val maxDevPercent: Double = 5.0,
    val maxTop10Percent: Double = 30.0,
    val maxDropPercent: Double = 30.0,
    val minLiquiditySol: Double = 40.0,
    val maxImpactPercent: Double = 5.0,
    val disabled: Set<Rule> = emptySet(),
    val rejectUnknown: Boolean = true,
)

data class FilterResult(val failed: List<Rule>, val unknown: List<Rule>, val passed: Boolean)

object TokenFilter {
    fun check(f: TokenFacts, c: FilterConfig = FilterConfig()): FilterResult {
        // true = বাতিল, null = অজানা
        val results: Map<Rule, Boolean?> = mapOf(
            Rule.BLACKLIST to f.devBlacklisted,
            Rule.DEV_SHARE to f.devPercent?.let { it > c.maxDevPercent },
            Rule.TOP10 to f.top10Percent?.let { it > c.maxTop10Percent },
            Rule.PRICE_DROP to f.priceChangePercent?.let { it < -c.maxDropPercent },
            Rule.SOCIAL_REUSE to f.reusedUnverifiedSocial,
            Rule.MINT_AUTH to f.mintAuthorityActive,
            Rule.FREEZE_AUTH to f.freezeAuthorityActive,
            Rule.EXTENSION to f.dangerousExtension,
            Rule.LIQUIDITY to f.liquiditySol?.let { it.toDouble() < c.minLiquiditySol },
            Rule.IMPACT to f.priceImpactPercent?.let { it > c.maxImpactPercent },
        ).filterKeys { it !in c.disabled }
        val failed = results.filterValues { it == true }.keys.toList()
        val unknown = results.filterValues { it == null }.keys.toList()
        return FilterResult(failed, unknown, failed.isEmpty() && (unknown.isEmpty() || !c.rejectUnknown))
    }
}
