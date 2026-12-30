package com.sniperbot.app.scorer

import com.sniperbot.app.strategy.TokenFacts
import kotlin.math.roundToInt

data class Score(val total: Int, val maxPossible: Int, val missing: List<String>)

object Scorer {
    const val BUY_AT = 70
    const val SHADOW_AT = 50

    fun score(f: TokenFacts): Score {
        var total = 0.0
        var max = 100
        val missing = mutableListOf<String>()
        fun part(name: String, weight: Int, value: Double?, zeroAt: Double, fullAt: Double) {
            if (value == null) {
                missing += name
                max -= weight
            } else {
                total += weight * ((value - zeroAt) / (fullAt - zeroAt)).coerceIn(0.0, 1.0)
            }
        }
        part("হোল্ডার বণ্টন", 30, f.top10Percent, 30.0, 15.0)
        part("ডেভের অংশ", 15, f.devPercent, 5.0, 0.0)
        // অন্তত ২টি rug-হীন টোকেন না থাকলে এই নম্বর পাওয়া সম্ভব নয়
        part("ডেভ ইতিহাস", 10, f.devCleanTokens?.takeIf { it >= 2 }?.toDouble(), 0.0, 2.0)
        part("৬০ সেকেন্ডের দাম", 15, f.priceChangePercent, -30.0, 0.0)
        part("buy/sell অনুপাত", 10, f.buySellRatio, 1.0, 2.0)
        part("liquidity", 10, f.liquiditySol?.toDouble(), 40.0, 85.0)
        if (f.hasWebsite) total += 2
        if (f.hasX) total += 2
        if (f.hasTelegram) total += 1
        if (f.verified) total += 5
        return Score(total.roundToInt(), max, missing)
    }
}
