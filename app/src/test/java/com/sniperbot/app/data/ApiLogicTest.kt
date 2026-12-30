package com.sniperbot.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiLogicTest {
    private fun rejected(service: ApiService, status: Int, body: String) =
        assertTrue(ResponseCheck.evaluate(service, status, body) is TestResult.Rejected)

    @Test
    fun maskShowsOnlyLastFour() {
        assertEquals("••••wxyz", KeyRules.mask("abcdefghijklmnopqrstuvwxyz"))
    }

    @Test
    fun badKeysAreRefused() {
        assertNotNull(KeyRules.problem(ApiService.HELIUS, ""))
        assertNotNull(KeyRules.problem(ApiService.HELIUS, "has space inside"))
        assertNotNull(KeyRules.problem(ApiService.JUPITER, "বাংলা-অক্ষর-দিয়ে"))
        assertNotNull(KeyRules.problem(ApiService.TELEGRAM, "123456789/../../x"))
        assertNull(KeyRules.problem(ApiService.HELIUS, "0f3c2a1b-1111-2222-3333-444455556666"))
        assertNull(KeyRules.problem(ApiService.TELEGRAM, "123456789:AAExampleExampleExample_123"))
    }

    @Test
    fun goodResponsesAreAccepted() {
        assertEquals(TestResult.Valid, ResponseCheck.evaluate(ApiService.HELIUS, 200, """{"result":1}"""))
        assertEquals(TestResult.Valid, ResponseCheck.evaluate(ApiService.JUPITER, 200, """{"outAmount":"5"}"""))
        assertEquals(TestResult.Valid, ResponseCheck.evaluate(ApiService.TELEGRAM, 200, """{"ok":true}"""))
    }

    @Test
    fun badResponsesAreRejected() {
        rejected(ApiService.HELIUS, 401, "")
        rejected(ApiService.HELIUS, 200, """{"error":{"code":-1}}""")
        rejected(ApiService.JUPITER, 429, "")
        rejected(ApiService.JUPITER, 200, "<html>")
        rejected(ApiService.TELEGRAM, 200, """{"ok":false}""")
        rejected(ApiService.TELEGRAM, 404, "")
    }

    @Test
    fun freePlanIsDefault() {
        assertEquals(1_000_000L, ApiService.HELIUS.plan(null)!!.monthlyCredits)
        assertEquals(10, ApiService.HELIUS.plan("unknown")!!.requestsPerSecond)
        assertEquals(1, ApiService.JUPITER.plan(null)!!.requestsPerSecond)
        assertNull(ApiService.TELEGRAM.plan(null))
    }
}
