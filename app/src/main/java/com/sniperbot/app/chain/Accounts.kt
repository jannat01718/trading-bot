package com.sniperbot.app.chain

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.security.MessageDigest

object Programs {
    const val PUMP = "6EF8rrecthR5Dkzon8Nwu78hRvfCKubJ14M5uBEwF6P"
    const val PUMP_AMM = "pAMMBay6oceH9fJKBRHGP5D4bD4sWpmSwMn52FMfXEA"
    const val TOKEN = "TokenkegQfeZyiNwAJbNbGKPFXCWuBvf9Ss623VQ5DA"
    const val TOKEN_2022 = "TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb"
    const val WSOL = "So11111111111111111111111111111111111111112"
    const val ZERO = "11111111111111111111111111111111"

    fun poolAuthority(baseMint: String): String =
        Pda.find(listOf("pool-authority".toByteArray(), Base58.decode(baseMint)), PUMP)
}

/** getAccountInfo / getMultipleAccounts-এর একটি account। */
class AccountData(val owner: String, val data: ByteArray)

private fun ByteArray.unsigned(offset: Int, size: Int): BigInteger =
    BigInteger(1, copyOfRange(offset, offset + size).reversedArray())

private fun ByteArray.signed(offset: Int, size: Int): BigInteger =
    BigInteger(copyOfRange(offset, offset + size).reversedArray())

private fun ByteArray.key(offset: Int): String = Base58.encode(copyOfRange(offset, offset + 32))

data class Pool(
    val index: Int,
    val creator: String,
    val baseMint: String,
    val quoteMint: String,
    val baseVault: String,
    val quoteVault: String,
    val coinCreator: String,
    val virtualQuoteReserves: BigInteger,
    val holderReward: Boolean,
) {
    /** আসল ডেভ যাচাই করা না গেলে null। */
    fun developer(): String? = coinCreator.takeIf {
        !holderReward && it != Programs.ZERO && Pda.isOnCurve(Base58.decode(it))
    }

    fun isCanonical(): Boolean = index == 0 && creator == Programs.poolAuthority(baseMint)

    companion object {
        val DISCRIMINATOR: ByteArray =
            MessageDigest.getInstance("SHA-256").digest("account:Pool".toByteArray()).copyOf(8)
        private const val MIN_LENGTH = 211
        private const val FULL_LENGTH = 271

        fun decode(account: AccountData): Pool? {
            if (account.owner != Programs.PUMP_AMM || account.data.size < MIN_LENGTH) return null
            if (!account.data.copyOf(8).contentEquals(DISCRIMINATOR)) return null
            // পুরোনো ছোট account-এ যে অংশ নেই তা শূন্য
            val d = account.data.copyOf(maxOf(account.data.size, FULL_LENGTH))
            return Pool(
                index = d.unsigned(9, 2).toInt(),
                creator = d.key(11),
                baseMint = d.key(43),
                quoteMint = d.key(75),
                baseVault = d.key(139),
                quoteVault = d.key(171),
                coinCreator = d.key(211),
                virtualQuoteReserves = d.signed(245, 16),
                holderReward = d[270].toInt() != 0,
            )
        }
    }
}

data class Mint(
    val tokenProgram: String,
    val supply: BigInteger,
    val decimals: Int,
    val mintAuthorityActive: Boolean,
    val freezeAuthorityActive: Boolean,
) {
    companion object {
        fun decode(account: AccountData): Mint? {
            if (account.owner != Programs.TOKEN && account.owner != Programs.TOKEN_2022) return null
            val d = account.data
            if (d.size < 82 || d[45].toInt() != 1) return null
            return Mint(
                tokenProgram = account.owner,
                supply = d.unsigned(36, 8),
                decimals = d[44].toInt() and 0xff,
                mintAuthorityActive = d.unsigned(0, 4).signum() != 0,
                freezeAuthorityActive = d.unsigned(46, 4).signum() != 0,
            )
        }
    }
}

object TokenAccount {
    fun amount(account: AccountData): BigInteger? =
        if (account.data.size < 165) null else account.data.unsigned(64, 8)
}

data class PoolPrice(val solPerToken: BigDecimal, val liquiditySol: BigDecimal)

/** দাম = (quote vault + virtual reserve) / base reserve। হিসাব করা না গেলে null। */
fun poolPrice(baseRaw: BigInteger, quoteRaw: BigInteger, virtualQuote: BigInteger, baseDecimals: Int): PoolPrice? {
    val effective = quoteRaw + virtualQuote
    if (baseRaw.signum() <= 0 || effective.signum() <= 0) return null
    val sol = BigDecimal(effective).movePointLeft(9)
    val tokens = BigDecimal(baseRaw).movePointLeft(baseDecimals)
    return PoolPrice(sol.divide(tokens, MathContext.DECIMAL64), sol)
}
