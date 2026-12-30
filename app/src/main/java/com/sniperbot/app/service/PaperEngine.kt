package com.sniperbot.app.service

import android.util.Base64
import com.sniperbot.app.App
import com.sniperbot.app.chain.*
import com.sniperbot.app.data.ApiService
import com.sniperbot.app.data.CreditPolicy
import com.sniperbot.app.data.db.Migration
import com.sniperbot.app.executor.PaperExecutor
import com.sniperbot.app.executor.PaperMath
import com.sniperbot.app.executor.Reserves
import com.sniperbot.app.filter.FilterConfig
import com.sniperbot.app.filter.Rule
import com.sniperbot.app.filter.TokenFilter
import com.sniperbot.app.risk.RiskManager
import com.sniperbot.app.risk.Snapshot
import com.sniperbot.app.scorer.Scorer
import com.sniperbot.app.strategy.TokenFacts
import kotlinx.coroutines.*
import java.math.BigDecimal
import java.math.BigInteger

/** ৬০ সেকেন্ড পর যাচাই → paper কেনা → দাম দেখে exit। আসল টাকা ব্যবহার হয় না। */
class PaperEngine(private val app: App) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val migrations = app.database.migrations()
    private val positions = app.database.positions()
    private val executor = PaperExecutor(positions)
    private val size = BigDecimal("0.05")
    private val watch = DevWatch(app)

    fun start() {
        scope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                guard { migrations.due(now - 5 * 60_000, now - 60_000).forEach { guard { evaluate(it) } } }
                delay(2000)
            }
        }
        scope.launch {
            while (isActive) {
                guard { checkExits(false) }
                delay(5000)
            }
        }
    }

    fun stop() = scope.cancel()

    fun killAll(done: () -> Unit) {
        scope.launch {
            guard { checkExits(true) }
            guard {
                if (positions.open().isNotEmpty()) {
                    Notifications.alert(app, "Kill অসম্পূর্ণ", "কিছু paper পজিশন বন্ধ করা যায়নি।")
                }
            }
            withContext(Dispatchers.Main) { done() }
        }
    }

    private suspend fun guard(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            BotState.lastUnknownMessage.value = "Paper: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    private fun poolOf(row: Migration): Pool? = row.poolDataBase64?.let {
        Pool.decode(AccountData(Programs.PUMP_AMM, Base64.decode(it, Base64.NO_WRAP)))
    }

    private suspend fun evaluate(row: Migration) {
        try {
            val pool = poolOf(row) ?: return note(row, "pool ডেটা নেই")
            val address = row.pool ?: return note(row, "pool ঠিকানা নেই")
            val snap = app.rpc.getAccounts(listOf(address, pool.baseVault, pool.quoteVault, row.mint))
            val current = snap.list[0]?.let(Pool::decode)
            val base = snap.list[1]?.let(TokenAccount::amount)
            val quote = snap.list[2]?.let(TokenAccount::amount)
            val mintAccount = snap.list[3]
            val mint = mintAccount?.let(Mint::decode)
            if (current == null || base == null || quote == null || mint == null) return note(row, "account পড়া যায়নি")
            val price = poolPrice(base, quote, current.virtualQuoteReserves, mint.decimals)
                ?: return note(row, "reserve শূন্য")
            val reserves = Reserves(price.liquiditySol, BigDecimal(base).movePointLeft(mint.decimals))

            val supply = BigDecimal(mint.supply)
            fun percent(raw: BigInteger) = BigDecimal(raw).toDouble() / supply.toDouble() * 100
            val largest = app.rpc.largestAccounts(row.mint).filter { it.first != current.baseVault }
            val owners = app.rpc.getAccounts(largest.map { it.first }).list
            val byOwner = mutableMapOf<String, BigInteger>()
            var complete = true
            largest.zip(owners).forEach { (item, account) ->
                if (account == null || account.data.size < 165) {
                    complete = false
                } else {
                    val owner = Base58.encode(account.data.copyOfRange(32, 64))
                    if (owner != address) byOwner.merge(owner, item.second, BigInteger::add)
                }
            }
            val top10 = byOwner.values.sortedDescending().take(10).fold(BigInteger.ZERO, BigInteger::add)
            val developer = current.developer()
            val start = row.priceSol?.toBigDecimalOrNull()?.toDouble()

            val facts = TokenFacts(
                devBlacklisted = developer?.let(watch::isBlacklisted),
                devPercent = developer?.let { percent(app.rpc.ownerBalance(it, row.mint)) },
                top10Percent = if (complete) percent(top10) else null,
                priceChangePercent = start?.let { (price.solPerToken.toDouble() / it - 1) * 100 },
                liquiditySol = price.liquiditySol,
                priceImpactPercent = PaperMath.buy(size, reserves.sol, reserves.token).impactPercent,
                mintAuthorityActive = mint.mintAuthorityActive,
                freezeAuthorityActive = mint.freezeAuthorityActive,
                dangerousExtension = dangerous(mintAccount),
            )
            val filter = TokenFilter.check(facts, FilterConfig(disabled = setOf(Rule.SOCIAL_REUSE)))
            val score = Scorer.score(facts)
            if (!filter.passed) {
                return note(row, "বাতিল: " + (filter.failed.map { it.label } +
                    filter.unknown.map { "অজানা (${it.label})" }).joinToString())
            }
            if (score.total < Scorer.SHADOW_AT) return note(row, "স্কোর কম: ${score.total}")

            val limit = app.settings.monthlyCredits(ApiService.HELIUS)
            if (!CreditPolicy.allowsAutoBuy(app.credits.used.value, limit)) return note(row, "credit ৯০%: নতুন কেনা বন্ধ")
            // ডেভের token account কেনার আগে ঠিক করা হয়; না পাওয়া গেলে কেনা হয় না
            val devAccounts = developer?.let { app.rpc.tokenAccounts(it, row.mint).take(5) }.orEmpty()
            val devStart = balance(app.rpc.getAccounts(devAccounts).list)
            val now = System.currentTimeMillis()
            var shadow = score.total < Scorer.BUY_AT
            if (shadow && positions.open().count { it.shadow } >= 20) return note(row, "shadow সীমা পূর্ণ")
            if (!shadow) {
                val risk = RiskManager.canBuy(snapshot(), row.mint, 53_000_000, true, now)
                if (risk.blocked.isNotEmpty()) return note(row, risk.blocked.joinToString())
            }
            val bought = executor.buy(row.mint, size, reserves, now, shadow)
            if (bought != null && developer != null) watch.save(row.mint, developer, devAccounts, devStart)
            val kind = if (shadow) "shadow" else "paper"
            note(row, "স্কোর ${score.total}: " + if (bought != null) "$kind কেনা" else "আগেই কেনা")
            if (bought != null && !shadow) Notifications.alert(app, "Paper কেনা", "${row.mint.take(6)}… স্কোর ${score.total}")
        } catch (e: RpcException) {
            note(row, "যাচাই হয়নি: ${e.message}")
        }
    }

    private suspend fun note(row: Migration, text: String) = migrations.update(row.copy(reason = text))

    /** Token-2022 TLV: fee(1), default frozen(6), non-transferable(9), delegate(12), hook(14)। */
    private fun dangerous(account: AccountData): Boolean? {
        if (account.owner == Programs.TOKEN) return false
        val d = account.data
        fun u16(i: Int) = (d[i].toInt() and 0xff) or ((d[i + 1].toInt() and 0xff) shl 8)
        var i = 166
        while (i + 4 <= d.size) {
            val type = u16(i)
            val length = u16(i + 2)
            if (type == 0) break
            if (i + 4 + length > d.size) return null
            if (type in listOf(1, 9, 12, 14)) return true
            if (type == 6 && length >= 1 && d[i + 4].toInt() == 2) return true
            i += 4 + length
        }
        return false
    }

    private fun balance(accounts: List<AccountData?>): BigInteger =
        accounts.fold(BigInteger.ZERO) { sum, a -> sum + (a?.let(TokenAccount::amount) ?: BigInteger.ZERO) }

    private suspend fun snapshot(): Snapshot {
        val all = positions.paper()
        val (open, closed) = all.partition { it.closedAt == null }
        val today = RiskManager.dayStart(System.currentTimeMillis())
        fun lamports(v: BigDecimal) = v.movePointRight(9).toLong()
        fun pnl(p: com.sniperbot.app.data.db.Position) = BigDecimal(p.receivedSol) - BigDecimal(p.costSol)
        val balance = all.fold(BigDecimal.ONE) { sum, p -> sum + pnl(p) }
        val losses = closed.sortedByDescending { it.closedAt }.takeWhile { pnl(it).signum() < 0 }
        return Snapshot(
            lamports(balance), open.map { it.mint }.toSet(), all.map { it.mint }.toSet(),
            all.count { it.openedAt >= today },
            closed.filter { it.closedAt!! >= today }.sumOf { lamports(pnl(it)) },
            0, losses.size, losses.firstOrNull()?.closedAt,
        )
    }

    private suspend fun checkExits(kill: Boolean) {
        for (p in positions.open()) guard {
            val row = migrations.verified(p.mint) ?: return@guard
            val pool = poolOf(row) ?: return@guard
            val address = row.pool ?: return@guard
            val decimals = row.decimals ?: return@guard
            val dev = watch.load(p.mint)
            val snap = app.rpc.getAccounts(
                listOf(address, pool.baseVault, pool.quoteVault) + dev?.accounts.orEmpty(),
            )
            // account বন্ধ হলে তার balance ০ ধরা হয়
            val devSold = dev != null && balance(snap.list.drop(3)) < dev.amount
            val current = snap.list[0]?.let(Pool::decode) ?: return@guard
            val base = snap.list[1]?.let(TokenAccount::amount) ?: return@guard
            val quote = snap.list[2]?.let(TokenAccount::amount) ?: return@guard
            val price = poolPrice(base, quote, current.virtualQuoteReserves, decimals) ?: return@guard
            val reserves = Reserves(price.liquiditySol, BigDecimal(base).movePointLeft(decimals))
            val sell = executor.onPrice(p.mint, reserves, System.currentTimeMillis(), devSold = devSold, kill = kill)
            if (devSold && sell != null && dev != null) watch.blacklist(dev.developer)
            if (sell != null && !p.shadow) {
                Notifications.alert(app, "Paper বিক্রি ${sell.percent}%", "${p.mint.take(6)}… ${sell.reason}")
            }
        }
    }
}
