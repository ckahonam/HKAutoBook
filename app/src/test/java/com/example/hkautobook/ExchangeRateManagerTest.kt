package com.example.hkautobook

import com.example.hkautobook.util.ExchangeRateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExchangeRateManagerTest {

    @Test
    fun `parseRatesFromJson extracts tracked currencies including THB VND KRW SGD`() {
        val sampleJson = """
            {"result":"success","base_code":"HKD","rates":{"HKD":1,"CNY":0.86,"JPY":20.5,"USD":0.128,"THB":4.35,"VND":3300,"KRW":170,"SGD":0.166,"ZZZ":999}}
        """.trimIndent()
        val parsed = ExchangeRateManager.parseRatesFromJson(sampleJson)
        assertNotNull(parsed)
        assertEquals(0.86, parsed!!["CNY"]!!, 0.0001)
        assertEquals(4.35, parsed["THB"]!!, 0.0001)
        assertEquals(3300.0, parsed["VND"]!!, 0.0001)
        assertEquals(170.0, parsed["KRW"]!!, 0.0001)
        assertEquals(0.166, parsed["SGD"]!!, 0.0001)
        assertTrue("ZZZ" !in parsed)
    }

    @Test
    fun `serialize and deserialize preserve FX rates accurately`() {
        val rates = mapOf("HKD" to 1.0, "CNY" to 0.85, "THB" to 4.4)
        val raw = ExchangeRateManager.serializeRates(rates)
        val restored = ExchangeRateManager.deserializeRates(raw)
        assertEquals(0.85, restored["CNY"]!!, 0.0001)
        assertEquals(4.4, restored["THB"]!!, 0.0001)
        // Missing currencies fall back to built-in defaults
        assertNotNull(restored["KRW"])
    }

    @Test
    fun `convertToHkd converts foreign currencies accurately`() {
        val rates = mapOf("HKD" to 1.0, "JPY" to 20.0, "SGD" to 0.16)
        assertEquals(100.0, ExchangeRateManager.convertToHkd(100.0, "HKD", rates)!!, 0.001)
        assertEquals(50.0, ExchangeRateManager.convertToHkd(1000.0, "JPY", rates)!!, 0.001)
        assertEquals(62.5, ExchangeRateManager.convertToHkd(10.0, "SGD", rates)!!, 0.001)
    }
}
