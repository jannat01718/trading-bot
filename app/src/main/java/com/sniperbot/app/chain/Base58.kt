package com.sniperbot.app.chain

import java.math.BigInteger

object Base58 {
    private const val ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
    private val BASE = BigInteger.valueOf(58)

    fun encode(bytes: ByteArray): String {
        var number = BigInteger(1, bytes)
        val out = StringBuilder()
        while (number.signum() > 0) {
            val (q, r) = number.divideAndRemainder(BASE)
            out.append(ALPHABET[r.toInt()])
            number = q
        }
        repeat(bytes.takeWhile { it.toInt() == 0 }.size) { out.append('1') }
        return out.reverse().toString()
    }

    fun decode(text: String): ByteArray {
        var number = BigInteger.ZERO
        for (c in text) {
            val digit = ALPHABET.indexOf(c)
            require(digit >= 0) { "base58 নয়" }
            number = number.multiply(BASE).add(BigInteger.valueOf(digit.toLong()))
        }
        val zeros = text.takeWhile { it == '1' }.length
        val body = if (number.signum() == 0) ByteArray(0) else number.toByteArray().let {
            if (it[0].toInt() == 0) it.copyOfRange(1, it.size) else it
        }
        return ByteArray(zeros) + body
    }

    /** ৩২ byte-এর Solana ঠিকানা না হলে null। */
    fun publicKey(text: String): ByteArray? =
        if (text.length !in 32..44) null else runCatching { decode(text) }.getOrNull()?.takeIf { it.size == 32 }
}
