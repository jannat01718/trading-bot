package com.sniperbot.app.chain

import com.sniperbot.app.data.CreditPolicy
import com.sniperbot.app.listener.MigrationMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger

class ChainTest {
    // PUMP_SWAP_README-এর আসল উদাহরণ Pool
    private val poolAddress = "GseMAnNDvntR5uFePZ51yZBXzNSn7GdFPkfHwfr6d77J"
    private val creator = "9XDYTfQKwW8sHPqnFdUreMmtmffmkHVPGTNV2e3LKxNW"
    private val base = "7LSsEoJGhLeZzGvDofTdNg7M3JttxQqGWNLo6vWMpump"
    private val coinCreator = "5L5k7gtNLbeXdzpvNrFshg1E1id1ceUDfc6vPUTxp98q"

    @Test
    fun base58RoundTrip() {
        assertArrayEquals(ByteArray(32), Base58.decode(Programs.ZERO))
        assertEquals(Programs.WSOL, Base58.encode(Base58.decode(Programs.WSOL)))
        assertNull(Base58.publicKey("0x1234567890123456789012345678901234567890"))
    }

    @Test
    fun canonicalCreatorMatchesRealPool() {
        assertEquals(creator, Programs.poolAuthority(base))
    }

    @Test
    fun poolAddressMatchesRealPool() {
        val derived = Pda.find(
            listOf(
                "pool".toByteArray(), byteArrayOf(0, 0), Base58.decode(creator),
                Base58.decode(base), Base58.decode(Programs.WSOL),
            ),
            Programs.PUMP_AMM,
        )
        assertEquals(poolAddress, derived)
        assertFalse(Pda.isOnCurve(Base58.decode(poolAddress)))
    }

    /** কৃত্রিম byte: আসল account-এর নমুনা এখনো যোগ হয়নি। */
    private fun syntheticPool(length: Int, virtual: BigInteger = BigInteger.ZERO): AccountData {
        val d = ByteArray(271)
        Pool.DISCRIMINATOR.copyInto(d, 0)
        Base58.decode(creator).copyInto(d, 11)
        Base58.decode(base).copyInto(d, 43)
        Base58.decode(Programs.WSOL).copyInto(d, 75)
        Base58.decode(coinCreator).copyInto(d, 211)
        val raw = virtual.toByteArray().reversedArray()
        val fill = if (virtual.signum() < 0) 0xff.toByte() else 0
        for (i in 0 until 16) d[245 + i] = if (i < raw.size) raw[i] else fill
        return AccountData(Programs.PUMP_AMM, d.copyOf(length))
    }

    @Test
    fun decodesPoolIncludingNegativeVirtualReserve() {
        val pool = Pool.decode(syntheticPool(271, BigInteger.valueOf(-5_000_000_000)))!!
        assertEquals(base, pool.baseMint)
        assertEquals(Programs.WSOL, pool.quoteMint)
        assertEquals(BigInteger.valueOf(-5_000_000_000), pool.virtualQuoteReserves)
        assertTrue(pool.isCanonical())
    }

    @Test
    fun oldShortPoolReadsMissingFieldsAsZero() {
        val pool = Pool.decode(syntheticPool(243))!!
        assertEquals(BigInteger.ZERO, pool.virtualQuoteReserves)
        assertFalse(pool.holderReward)
    }

    @Test
    fun wrongOwnerIsNotAPool() {
        assertNull(Pool.decode(AccountData(Programs.TOKEN, syntheticPool(271).data)))
    }

    @Test
    fun priceUsesVirtualReserve() {
        val price = poolPrice(
            BigInteger.valueOf(1_000_000_000_000), BigInteger.valueOf(90_000_000_000),
            BigInteger.valueOf(-5_000_000_000), 6,
        )!!
        assertEquals(0, price.liquiditySol.compareTo(85.toBigDecimal()))
        assertEquals(0, price.solPerToken.compareTo("0.000085".toBigDecimal()))
        assertNull(poolPrice(BigInteger.ZERO, BigInteger.ONE, BigInteger.ZERO, 6))
    }

    @Test
    fun transactionKeysIncludeLookupTableAddresses() {
        val ok = Json.parseToJsonElement(
            """{"meta":{"err":null,"loadedAddresses":{"writable":["b"],"readonly":["c"]}},
               "transaction":{"message":{"accountKeys":["a"]}}}""",
        ).jsonObject
        assertEquals(listOf("a", "b", "c"), RpcParsing.accountKeys(ok))
        val failed = Json.parseToJsonElement("""{"meta":{"err":{"x":1}}}""").jsonObject
        assertNull(RpcParsing.accountKeys(failed))
    }

    @Test
    fun migrationMessageNeedsSignatureAndMint() {
        val signature = "5".repeat(88)
        assertEquals(base, MigrationMessage.parse("""{"signature":"$signature","mint":"$base"}""")!!.mint)
        assertNull(MigrationMessage.parse("""{"message":"Successfully subscribed"}"""))
        assertNull(MigrationMessage.parse("""{"signature":"$signature","mint":"bad"}"""))
    }

    @Test
    fun creditLevels() {
        assertEquals(0, CreditPolicy.level(799, 1000))
        assertEquals(80, CreditPolicy.level(800, 1000))
        assertEquals(90, CreditPolicy.level(900, 1000))
        assertEquals(100, CreditPolicy.level(1000, 1000))
        assertFalse(CreditPolicy.allowsAutoBuy(900, 1000))
        assertFalse(CreditPolicy.canSpend(1000, 1000))
        assertTrue(CreditPolicy.canSpend(1_000_000, 0))
    }
}
