package com.sniperbot.app.risk

import java.time.Instant
import java.time.ZoneId

/** সব টাকা lamport-এ। */
data class RiskConfig(
    val maxPositions: Int = 3,
    val dailyLossLimit: Long = 50_000_000,
    val realDailyTrades: Int = 10,
    val lossStreak: Int = 3,
    val pauseMillis: Long = 3_600_000,
    val reserveBase: Long = 20_000_000,
    val reservePerPosition: Long = 5_000_000,
)

data class Snapshot(
    val balance: Long,
    val openMints: Set<String>,
    val boughtMints: Set<String>,
    val tradesToday: Int,
    val realizedToday: Long,
    val openUnrealized: Long,
    val consecutiveLosses: Int,
    val lastLossAt: Long?,
)

/** blocked খালি হলে কেনা যাবে। wouldBlock = Paper-এ শুধু রিপোর্টের জন্য। */
data class RiskResult(val blocked: List<String>, val wouldBlock: List<String>)

object RiskManager {
    private val dhaka = ZoneId.of("Asia/Dhaka")

    fun dayStart(now: Long): Long = Instant.ofEpochMilli(now).atZone(dhaka)
        .toLocalDate().atStartOfDay(dhaka).toInstant().toEpochMilli()

    fun canBuy(
        s: Snapshot, mint: String, cost: Long, paper: Boolean, now: Long, c: RiskConfig = RiskConfig(),
    ): RiskResult {
        val hard = mutableListOf<String>()
        val daily = mutableListOf<String>()
        if (s.openMints.size >= c.maxPositions) hard += "সর্বোচ্চ পজিশন খোলা"
        if (mint in s.openMints || mint in s.boughtMints) hard += "এই mint আগেই কেনা"
        val reserve = c.reserveBase + c.reservePerPosition * (s.openMints.size + 1)
        if (s.balance - cost < reserve) hard += "SOL reserve-সহ ব্যালেন্স যথেষ্ট নয়"
        if (s.realizedToday + minOf(0, s.openUnrealized) <= -c.dailyLossLimit) daily += "দৈনিক লস সীমা"
        if (s.tradesToday >= c.realDailyTrades) daily += "দৈনিক ট্রেড সীমা"
        if (s.consecutiveLosses >= c.lossStreak && s.lastLossAt != null && now - s.lastLossAt < c.pauseMillis) {
            daily += "টানা লসের বিরতি"
        }
        return if (paper) RiskResult(hard, daily) else RiskResult(hard + daily, emptyList())
    }
}
