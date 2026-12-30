package com.sniperbot.app.strategy

import com.sniperbot.app.executor.PaperCosts
import com.sniperbot.app.executor.PaperMath
import com.sniperbot.app.filter.TokenFilter
import com.sniperbot.app.risk.RiskManager
import com.sniperbot.app.risk.Snapshot
import com.sniperbot.app.scorer.Scorer
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class StrategyTest {
    private fun d(v: String) = BigDecimal(v)
    private val start = PositionState(d("100"), d("103"), 0)
    private fun step(s: PositionState, p: String, at: Long = 1000) = ExitStrategy.onPrice(s, d(p), at)

    @Test fun unknownIsNotPass() = assertFalse(TokenFilter.check(TokenFacts()).passed)

    @Test fun score() {
        val s = Scorer.score(TokenFacts(
            top10Percent = 15.0, devPercent = 0.0, priceChangePercent = 0.0, buySellRatio = 2.0,
            liquiditySol = d("85"), hasWebsite = true, hasX = true, hasTelegram = true,
        ))
        assertEquals(85, s.total)
        assertEquals(90, s.maxPossible)
    }

    @Test fun exits() {
        assertEquals(ExitReason.STOP_LOSS, step(start, "75").sell?.reason)
        val armed = step(start, "140").state
        assertEquals(ExitReason.STOP_LOSS, step(armed, "103").sell?.reason)
        val tp = step(start, "200")
        assertEquals(50, tp.sell?.percent)
        assertEquals(ExitReason.TRAILING, step(tp.state, "150").sell?.reason)
        assertEquals(ExitReason.FLAT, step(start, "105", 900_000).sell?.reason)
    }

    @Test fun paperRiskIsLoggedNotBlocked() {
        val s = Snapshot(1_000_000_000, emptySet(), emptySet(), 20, -60_000_000, 0, 0, null)
        val paper = RiskManager.canBuy(s, "m", 50_000_000, true, 0)
        assertTrue(paper.blocked.isEmpty())
        assertEquals(2, paper.wouldBlock.size)
        assertEquals(2, RiskManager.canBuy(s, "m", 50_000_000, false, 0).blocked.size)
    }

    @Test fun paperBuyImpact() {
        val free = PaperCosts(0, 0, BigDecimal.ZERO, BigDecimal.ZERO)
        val b = PaperMath.buy(d("1"), d("100"), d("1000000"), free)
        assertEquals(0.990099, b.impactPercent, 0.000001)
        assertEquals(0.000101, b.entryPrice.toDouble(), 1e-12)
    }
}
