package com.sniperbot.app.executor

import java.math.BigDecimal
import java.math.MathContext

/** অনুমান; পরের অংশে Settings থেকে বদলানো যাবে। */
data class PaperCosts(
    val feeBps: Int = 80,
    val slippageBps: Int = 100,
    val priorityFeeSol: BigDecimal = BigDecimal("0.0005"),
    val rentSol: BigDecimal = BigDecimal("0.00204"),
)

data class PaperBuy(
    val tokens: BigDecimal,
    val entryPrice: BigDecimal,
    val totalCostSol: BigDecimal,
    val impactPercent: Double,
    val breakevenPrice: BigDecimal,
)

object PaperMath {
    private val mc = MathContext.DECIMAL128
    private fun keep(bps: Int) = BigDecimal.ONE - BigDecimal(bps).movePointLeft(4)

    /** বিক্রি থেকে হাতে আসা SOL (fee, slippage, priority fee বাদে)। */
    fun sell(tokens: BigDecimal, reserveSol: BigDecimal, reserveToken: BigDecimal, c: PaperCosts): BigDecimal =
        reserveSol.multiply(tokens).divide(reserveToken + tokens, mc)
            .multiply(keep(c.feeBps) * keep(c.slippageBps), mc) - c.priorityFeeSol

    /** constant product; reserveSol = effective reserve (virtual সহ)। */
    fun buy(sol: BigDecimal, reserveSol: BigDecimal, reserveToken: BigDecimal, c: PaperCosts = PaperCosts()): PaperBuy {
        require(sol.signum() > 0 && reserveSol.signum() > 0 && reserveToken.signum() > 0)
        val input = sol * keep(c.feeBps)
        val denominator = reserveSol + input
        val tokens = reserveToken.multiply(input).divide(denominator, mc).multiply(keep(c.slippageBps), mc)
        val total = sol + c.priorityFeeSol + c.rentSol
        // বিক্রিতে fee ও slippage কাটে, rent ফেরত আসে
        val needed = total - c.rentSol + c.priorityFeeSol
        val breakeven = needed.divide(tokens * keep(c.feeBps) * keep(c.slippageBps), mc)
        return PaperBuy(
            tokens, sol.divide(tokens, mc), total,
            input.divide(denominator, mc).toDouble() * 100, breakeven,
        )
    }
}
