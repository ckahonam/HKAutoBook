package com.example.hkautobook.parser

import com.example.hkautobook.data.local.RawNotificationEntity
import com.example.hkautobook.data.local.TransactionEntity
import com.example.hkautobook.data.preferences.DefaultWhitelistApps
import com.example.hkautobook.parser.rules.GenericAmountParser
import com.example.hkautobook.parser.rules.HongKongBankRules

sealed class ParseOutcome {
    data class Success(val transaction: ParsedTransaction) : ParseOutcome()
    data class Ignored(val reason: String) : ParseOutcome()
}

interface TransactionParser {
    fun parse(
        packageName: String,
        title: String,
        text: String,
        appName: String = DefaultWhitelistApps.displayNameFor(packageName),
        treatTopUpAsTransfer: Boolean = true,
        customExclusionKeywords: List<String> = emptyList()
    ): ParsedTransaction? = (parseWithReason(
        packageName = packageName,
        title = title,
        text = text,
        appName = appName,
        treatTopUpAsTransfer = treatTopUpAsTransfer,
        customExclusionKeywords = customExclusionKeywords
    ) as? ParseOutcome.Success)?.transaction

    fun parseWithReason(
        packageName: String,
        title: String,
        text: String,
        appName: String = DefaultWhitelistApps.displayNameFor(packageName),
        treatTopUpAsTransfer: Boolean = true,
        customExclusionKeywords: List<String> = emptyList()
    ): ParseOutcome
}

/**
 * 預設交易解析調度器：
 * 1. 排除自訂過濾字、OTP / 驗證碼 / 宣傳優惠券 / 失敗或取消交易 / 登入提示 / 餘額查詢，並要求含交易動詞（感應錢包例外）
 * 2. 優先套用 HongKongBankRules 中對應 packageName 的專屬規則
 * 3. 回退至 GenericAmountParser 通用解析
 * 4. 若開啟「增值／還款視為轉帳」，將自動增值、電子錢包增值、信用卡還款升級為 TRANSFER（不計入月度支出）
 */
class DefaultTransactionParser : TransactionParser {

    override fun parseWithReason(
        packageName: String,
        title: String,
        text: String,
        appName: String,
        treatTopUpAsTransfer: Boolean,
        customExclusionKeywords: List<String>
    ): ParseOutcome {
        val requireHint = packageName !in HongKongBankRules.TAP_WALLET_PACKAGES
        val exclusionReason = HongKongBankRules.findExclusionReason(
            title = title,
            text = text,
            requireTransactionHint = requireHint,
            customExclusionKeywords = customExclusionKeywords
        )
        if (exclusionReason != null) {
            return ParseOutcome.Ignored(exclusionReason)
        }

        var parsed: ParsedTransaction? = null
        val matchingRules = HongKongBankRules.RULES.filter { packageName in it.packageNames }
        for (rule in matchingRules) {
            parsed = rule.matcher(title, text, appName)
            if (parsed != null) break
        }

        if (parsed == null) {
            // WeChat 聊天訊息不可落入通用回退解析
            if (packageName == "com.tencent.mm") {
                return ParseOutcome.Ignored(RawNotificationEntity.REASON_NO_TX_HINT)
            }
            parsed = GenericAmountParser.parse(title, text, appName, ruleName = "GenericFallback")
        }

        val result = parsed ?: return ParseOutcome.Ignored(RawNotificationEntity.REASON_NO_AMOUNT)
        val combinedText = "$title $text"
        val shouldMarkTransfer = treatTopUpAsTransfer && (
            GenericAmountParser.isCreditCardRepaymentText(combinedText) ||
                (result.type == TransactionEntity.TYPE_EXPENSE &&
                    GenericAmountParser.isTransferText(combinedText, packageName))
            )
        val finalTx = if (shouldMarkTransfer) {
            result.copy(
                type = TransactionEntity.TYPE_TRANSFER,
                category = TransactionEntity.CATEGORY_TRANSFER
            )
        } else {
            result
        }
        return ParseOutcome.Success(finalTx)
    }
}
