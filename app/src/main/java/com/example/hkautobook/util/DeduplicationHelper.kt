package com.example.hkautobook.util

import com.example.hkautobook.data.local.TransactionEntity
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.max

enum class DuplicateReason {
    NONE,
    EXACT_HASH,
    CROSS_APP_MATCH
}

/**
 * 跨 App 防重複與防誤殺工具：
 * 1. 完全重複攔截：10 分鐘內相同 rawHash（標題＋內文相同）直接跳過。
 * 2. 跨 App 雙重通知攔截：10 分鐘內不同 packageName + 同幣別 + 同收支方向 + 金額誤差 < 1% 視為重複。
 * 3. 同 App 連續消費防誤殺：同 packageName 且 rawHash 不同，必須放行。
 */
object DeduplicationHelper {

    const val WINDOW_MS: Long = 10 * 60 * 1000L // 10 分鐘
    const val AMOUNT_TOLERANCE_RATIO: Double = 0.01 // 誤差 < 1%

    fun computeRawHash(title: String, text: String): String {
        val normalized = "${normalize(title)}\n${normalize(text)}"
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun normalize(input: String): String {
        return input.trim().replace(Regex("""\s+"""), " ")
    }

    fun checkDuplicate(
        candidatePackageName: String,
        candidateAmount: Double,
        candidateCurrency: String,
        candidateType: String,
        candidateRawHash: String,
        candidateTimestamp: Long,
        recentTransactions: List<TransactionEntity>
    ): DuplicateReason {
        val cutoff = candidateTimestamp - WINDOW_MS
        val inWindow = recentTransactions.filter { it.timestamp in cutoff..candidateTimestamp + WINDOW_MS }

        // 1. 完全重複攔截（相同 rawHash）
        if (inWindow.any { it.rawHash != null && it.rawHash == candidateRawHash }) {
            return DuplicateReason.EXACT_HASH
        }

        // 2. 跨 App 雙重通知攔截（不同 packageName + 同幣別 + 同方向 + 金額誤差 < 1%）
        val crossAppMatch = inWindow.any { existing ->
            val differentApp = !existing.packageName.isNullOrBlank() &&
                existing.packageName != candidatePackageName
            val sameCurrency = existing.currency.equals(candidateCurrency, ignoreCase = true)
            val sameType = existing.type.equals(candidateType, ignoreCase = true)
            val similarAmount = isAmountWithinTolerance(existing.amount, candidateAmount)

            differentApp && sameCurrency && sameType && similarAmount
        }
        if (crossAppMatch) {
            return DuplicateReason.CROSS_APP_MATCH
        }

        // 3. 同 App 但 rawHash 不同（如便利店連續兩次購買同價商品）→ 必須放行
        return DuplicateReason.NONE
    }

    fun isAmountWithinTolerance(a: Double, b: Double, maxRatio: Double = AMOUNT_TOLERANCE_RATIO): Boolean {
        if (a <= 0.0 || b <= 0.0) return false
        val diff = abs(a - b)
        val base = max(a, b)
        return (diff / base) < maxRatio
    }
}
