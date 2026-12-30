package com.sniperbot.app.chain

import kotlinx.coroutines.delay

sealed interface Verification {
    data class Verified(
        val poolAddress: String,
        val pool: Pool,
        val poolData: ByteArray,
        val mint: Mint,
        val price: PoolPrice,
        val slot: Long,
    ) : Verification

    data class Rejected(val reason: String) : Verification
}

/** signature → transaction → ওই base mint-এর canonical PumpSwap SOL pool। */
class MigrationVerifier(private val rpc: RpcClient) {
    suspend fun verify(signature: String, baseMint: String): Verification {
        if (Base58.publicKey(baseMint) == null) return Verification.Rejected("mint ঠিকানা ঠিক নয়")

        var transaction = rpc.getTransaction(signature)
        var attempt = 0
        while (transaction == null && attempt++ < 5) {
            delay(2000)
            transaction = rpc.getTransaction(signature)
        }
        if (transaction == null) return Verification.Rejected("transaction পাওয়া যায়নি")
        val keys = RpcParsing.accountKeys(transaction) ?: return Verification.Rejected("transaction ব্যর্থ")

        var found: String? = null
        var otherPair = false
        for (chunk in keys.chunked(100)) {
            val accounts = rpc.getAccounts(chunk).list
            chunk.zip(accounts).forEach { (address, account) ->
                val pool = account?.let(Pool::decode) ?: return@forEach
                if (pool.baseMint != baseMint) return@forEach
                if (pool.quoteMint == Programs.WSOL) found = address else otherPair = true
            }
            if (found != null) break
        }
        val poolAddress = found
            ?: return Verification.Rejected(if (otherPair) "SOL pair নয়" else "PumpSwap pool পাওয়া যায়নি")

        val first = rpc.getAccounts(listOf(poolAddress)).list.single()
        val pool = first?.let(Pool::decode) ?: return Verification.Rejected("pool পড়া যায়নি")

        // দাম একই slot-এর ডেটা থেকে
        val snapshot = rpc.getAccounts(listOf(poolAddress, pool.baseVault, pool.quoteVault, baseMint))
        val (poolAccount, baseAccount, quoteAccount, mintAccount) = snapshot.list
        val current = poolAccount?.let(Pool::decode) ?: return Verification.Rejected("pool পড়া যায়নি")
        if (!current.isCanonical()) return Verification.Rejected("canonical pool নয়")
        val mint = mintAccount?.let(Mint::decode) ?: return Verification.Rejected("mint বা token program অচেনা")
        val base = baseAccount?.let(TokenAccount::amount)
        val quote = quoteAccount?.let(TokenAccount::amount)
        if (base == null || quote == null) return Verification.Rejected("vault পড়া যায়নি")
        val price = poolPrice(base, quote, current.virtualQuoteReserves, mint.decimals)
            ?: return Verification.Rejected("reserve শূন্য")

        return Verification.Verified(poolAddress, current, poolAccount.data, mint, price, snapshot.slot)
    }
}
