package com.sniperbot.app.executor

import com.sniperbot.app.data.db.Position
import com.sniperbot.app.data.db.PositionStore
import com.sniperbot.app.strategy.ExitConfig
import com.sniperbot.app.strategy.ExitStrategy
import com.sniperbot.app.strategy.PositionState
import com.sniperbot.app.strategy.Sell
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.math.BigDecimal
import java.math.MathContext

/** reserveSol = effective reserve (virtual সহ); দুটোই decimal ধরা মান। */
data class Reserves(val sol: BigDecimal, val token: BigDecimal) {
    val price: BigDecimal get() = sol.divide(token, MathContext.DECIMAL128)
}

/** ঝুঁকির সীমা আগে RiskManager দিয়ে যাচাই করে তারপর buy ডাকতে হবে। */
class PaperExecutor(
    private val store: PositionStore,
    private val costs: PaperCosts = PaperCosts(),
    private val exit: ExitConfig = ExitConfig(),
) {
    private val lock = Mutex()

    /** একই mint আগে কেনা থাকলে null। */
    suspend fun buy(mint: String, sol: BigDecimal, r: Reserves, now: Long, shadow: Boolean): Position? =
        lock.withLock {
            if (store.countFor(mint) > 0) return@withLock null
            val fill = PaperMath.buy(sol, r.sol, r.token, costs)
            val row = Position(
                mint = mint, shadow = shadow, openedAt = now,
                entryPrice = fill.entryPrice.toPlainString(),
                breakevenPrice = fill.breakevenPrice.toPlainString(),
                tokensLeft = fill.tokens.toPlainString(),
                costSol = fill.totalCostSol.toPlainString(), receivedSol = "0",
                high = fill.entryPrice.toPlainString(),
                breakevenArmed = false, tookProfit = false, leftFlatBand = false,
            )
            row.copy(id = store.insert(row))
        }

    /** এই mint-এর খোলা পজিশনে exit নিয়ম চালায়; বিক্রি হলে ফেরত দেয়। */
    suspend fun onPrice(
        mint: String, r: Reserves, now: Long, devSold: Boolean = false, kill: Boolean = false,
    ): Sell? = lock.withLock {
        val row = store.open().firstOrNull { it.mint == mint } ?: return@withLock null
        val state = PositionState(
            BigDecimal(row.entryPrice), BigDecimal(row.breakevenPrice), row.openedAt,
            BigDecimal(row.high), row.breakevenArmed, row.tookProfit, row.leftFlatBand,
        )
        val (next, sell) = ExitStrategy.onPrice(state, r.price, now, exit, devSold, kill)
        var updated = row.copy(
            high = next.high.toPlainString(), breakevenArmed = next.breakevenArmed,
            tookProfit = next.tookProfit, leftFlatBand = next.leftFlatBand,
        )
        if (sell != null) {
            val left = BigDecimal(row.tokensLeft)
            val amount = left.multiply(BigDecimal(sell.percent)).movePointLeft(2)
            val closed = sell.percent >= 100
            var received = BigDecimal(row.receivedSol) + PaperMath.sell(amount, r.sol, r.token, costs)
            if (closed) received += costs.rentSol
            updated = updated.copy(
                tokensLeft = (left - amount).toPlainString(),
                receivedSol = received.toPlainString(),
                closedAt = if (closed) now else null,
                exitReason = sell.reason.name,
            )
        }
        if (updated != row) store.update(updated)
        sell
    }
}
