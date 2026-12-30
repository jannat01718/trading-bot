package com.sniperbot.app.strategy

import java.math.BigDecimal

data class ExitConfig(
    val stopLossPercent: Int = 25,
    val breakevenTriggerPercent: Int = 40,
    val takeProfitPercent: Int = 100,
    val takeProfitSellPercent: Int = 50,
    val trailingPercent: Int = 25,
    val flatMinutes: Int = 15,
    val flatBandPercent: Int = 10,
    val maxHoldMinutes: Int = 60,
)

/** breakevenPrice = যে দামে বেচলে কেনা-বেচার সব ফি উঠে আসে। */
data class PositionState(
    val entryPrice: BigDecimal,
    val breakevenPrice: BigDecimal,
    val openedAt: Long,
    val high: BigDecimal = entryPrice,
    val breakevenArmed: Boolean = false,
    val tookProfit: Boolean = false,
    val leftFlatBand: Boolean = false,
)

enum class ExitReason { KILL, DEV_SOLD, STOP_LOSS, TRAILING, TAKE_PROFIT, FLAT, MAX_HOLD }

/** percent = বাকি থাকা টোকেনের কত ভাগ বেচতে হবে। */
data class Sell(val percent: Int, val reason: ExitReason)

data class ExitDecision(val state: PositionState, val sell: Sell?)

object ExitStrategy {
    private fun BigDecimal.shift(percent: Int) =
        multiply(BigDecimal(100 + percent)).movePointLeft(2)

    fun onPrice(
        s: PositionState, price: BigDecimal, now: Long, c: ExitConfig = ExitConfig(),
        devSold: Boolean = false, kill: Boolean = false,
    ): ExitDecision {
        val entry = s.entryPrice
        val next = s.copy(
            high = s.high.max(price),
            breakevenArmed = s.breakevenArmed || price >= entry.shift(c.breakevenTriggerPercent),
            leftFlatBand = s.leftFlatBand ||
                price > entry.shift(c.flatBandPercent) || price < entry.shift(-c.flatBandPercent),
        )
        val fixedStop = entry.shift(-c.stopLossPercent)
        val stop = if (next.breakevenArmed) fixedStop.max(next.breakevenPrice) else fixedStop
        val age = now - next.openedAt
        fun all(reason: ExitReason) = ExitDecision(next, Sell(100, reason))
        return when {
            kill -> all(ExitReason.KILL)
            devSold -> all(ExitReason.DEV_SOLD)
            price <= stop -> all(ExitReason.STOP_LOSS)
            next.tookProfit && price <= next.high.shift(-c.trailingPercent) -> all(ExitReason.TRAILING)
            !next.tookProfit && price >= entry.shift(c.takeProfitPercent) ->
                ExitDecision(next.copy(tookProfit = true), Sell(c.takeProfitSellPercent, ExitReason.TAKE_PROFIT))
            !next.tookProfit && !next.leftFlatBand && age >= c.flatMinutes * 60_000L -> all(ExitReason.FLAT)
            age >= c.maxHoldMinutes * 60_000L -> all(ExitReason.MAX_HOLD)
            else -> ExitDecision(next, null)
        }
    }
}
