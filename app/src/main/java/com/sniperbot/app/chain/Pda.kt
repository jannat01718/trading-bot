package com.sniperbot.app.chain

import java.math.BigInteger
import java.security.MessageDigest

/** Program Derived Address: ed25519 curve-এর বাইরে থাকা প্রথম hash। */
object Pda {
    private val P = BigInteger.ONE.shiftLeft(255) - BigInteger.valueOf(19)
    private val D = BigInteger.valueOf(-121665).multiply(BigInteger.valueOf(121666).modInverse(P)).mod(P)

    fun isOnCurve(key: ByteArray): Boolean {
        val bigEndian = key.reversedArray()
        bigEndian[0] = (bigEndian[0].toInt() and 0x7f).toByte()
        val y = BigInteger(1, bigEndian).mod(P)
        val y2 = y.multiply(y).mod(P)
        val u = (y2 - BigInteger.ONE).mod(P)
        val v = (D * y2 + BigInteger.ONE).mod(P)
        val x2 = (u * v.modInverse(P)).mod(P)
        return x2.signum() == 0 || x2.modPow((P - BigInteger.ONE).shiftRight(1), P) == BigInteger.ONE
    }

    fun find(seeds: List<ByteArray>, programId: String): String {
        val program = Base58.decode(programId)
        for (bump in 255 downTo 0) {
            val digest = MessageDigest.getInstance("SHA-256")
            seeds.forEach(digest::update)
            digest.update(bump.toByte())
            digest.update(program)
            digest.update("ProgramDerivedAddress".toByteArray())
            val hash = digest.digest()
            if (!isOnCurve(hash)) return Base58.encode(hash)
        }
        error("PDA পাওয়া যায়নি")
    }
}
