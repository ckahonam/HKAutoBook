package com.example.hkautobook.util

import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * 匯率管理與快取轉換工具：
 * - 內置離線參考匯率（1 HKD = X 外幣），即使未聯網或關閉自動更新依然可折算月度總開支。
 * - 開啟自動更新後，每日最多一次向公開無金鑰 API (open.er-api.com) 拉取最新 HKD 匯率表（零個人資料上傳）。
 */
object ExchangeRateManager {

    const val API_URL = "https://open.er-api.com/v6/latest/HKD"
    const val REFRESH_INTERVAL_MS: Long = 24L * 60L * 60L * 1000L // 每日一次

    // 2026-12-22 核實之參考匯率（1 HKD = X 外幣）
    val DEFAULT_RATES_PER_HKD: Map<String, Double> = mapOf(
        "HKD" to 1.0,
        "CNY" to 0.857106,
        "JPY" to 20.644869,
        "USD" to 0.127693,
        "MOP" to 1.03,
        "GBP" to 0.099934,
        "EUR" to 0.119324,
        "TWD" to 4.218383,
        "THB" to 4.36379,
        "VND" to 3330.566363,
        "KRW" to 170.266996,
        "SGD" to 0.166173
    )

    val TRACKED_FOREIGN_CURRENCIES: List<String> = listOf(
        "CNY", "JPY", "USD", "MOP", "THB", "VND", "KRW", "SGD", "TWD", "GBP", "EUR"
    )

    fun convertToHkd(
        amount: Double,
        currency: String,
        ratesPerHkd: Map<String, Double> = DEFAULT_RATES_PER_HKD
    ): Double? {
        val code = currency.uppercase(Locale.ENGLISH)
        if (code == "HKD") return amount
        val rate = ratesPerHkd[code] ?: DEFAULT_RATES_PER_HKD[code] ?: return null
        if (rate <= 0.0) return null
        return amount / rate
    }

    /**
     * 以純 Kotlin regex 解析 open.er-api.com JSON（避免在 JVM 單元測試觸發 Android org.json stub）。
     */
    fun parseRatesFromJson(json: String): Map<String, Double>? {
        val ratesSectionMatch = Regex(""""rates"\s*:\s*\{([^}]+)\}""").find(json) ?: return null
        val section = ratesSectionMatch.groupValues[1]
        val parsed = mutableMapOf<String, Double>("HKD" to 1.0)
        val entryRegex = Regex(""""([A-Z]{3})"\s*:\s*([0-9]+(?:\.[0-9]+)?)""")
        for (match in entryRegex.findAll(section)) {
            val code = match.groupValues[1]
            val value = match.groupValues[2].toDoubleOrNull() ?: continue
            if (code in TRACKED_FOREIGN_CURRENCIES && value > 0.0) {
                parsed[code] = value
            }
        }
        return if (parsed.size > 1) parsed else null
    }

    fun serializeRates(rates: Map<String, Double>): String {
        return rates.entries
            .filter { it.key != "HKD" && it.value > 0.0 }
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}=${it.value}" }
    }

    fun deserializeRates(raw: String): Map<String, Double> {
        if (raw.isBlank()) return DEFAULT_RATES_PER_HKD
        val result = DEFAULT_RATES_PER_HKD.toMutableMap()
        raw.split(",").forEach { pair ->
            val parts = pair.split("=")
            if (parts.size == 2) {
                val code = parts[0].trim().uppercase(Locale.ENGLISH)
                val value = parts[1].trim().toDoubleOrNull()
                if (code.length == 3 && value != null && value > 0.0) {
                    result[code] = value
                }
            }
        }
        result["HKD"] = 1.0
        return result
    }

    fun fetchLatestRatesPerHkd(): Result<Map<String, Double>> = runCatching {
        val connection = (URL(API_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            useCaches = false
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseRatesFromJson(body) ?: throw IllegalStateException("匯率資料格式無效")
        } finally {
            connection.disconnect()
        }
    }

    fun formatRateLabelForDisplay(currency: String, ratePerHkd: Double): String {
        if (ratePerHkd <= 0.0) return "$currency -"
        val unit = when (currency) {
            "VND" -> 10_000
            "KRW" -> 1_000
            "JPY", "THB" -> 100
            else -> 1
        }
        val hkdValue = unit / ratePerHkd
        val unitText = if (unit >= 1000) String.format(Locale.US, "%,d", unit) else unit.toString()
        return "$unitText $currency ≈ HK$${String.format(Locale.US, "%.2f", hkdValue)}"
    }
}
