package com.example.hkautobook.parser

import com.example.hkautobook.data.preferences.DefaultWhitelistApps
import com.example.hkautobook.parser.rules.GenericAmountParser
import com.example.hkautobook.parser.rules.HongKongBankRules

interface TransactionParser {
    fun parse(
        packageName: String,
        title: String,
        text: String,
        appName: String = DefaultWhitelistApps.displayNameFor(packageName)
    ): ParsedTransaction?
}

/**
 * 預設交易解析調度器：
 * 1. 排除 OTP / 驗證碼 / 宣傳促銷 / 登入提示 / 餘額查詢
 * 2. 優先套用 HongKongBankRules 中對應 packageName 的專屬規則
 * 3. 回退至 GenericAmountParser 通用解析
 */
class DefaultTransactionParser : TransactionParser {

    override fun parse(
        packageName: String,
        title: String,
        text: String,
        appName: String
    ): ParsedTransaction? {
        val requireHint = packageName !in HongKongBankRules.TAP_WALLET_PACKAGES
        if (HongKongBankRules.isExcludedNotification(title, text, requireTransactionHint = requireHint)) {
            return null
        }

        val matchingRules = HongKongBankRules.RULES.filter { packageName in it.packageNames }
        for (rule in matchingRules) {
            val parsed = rule.matcher(title, text, appName)
            if (parsed != null) return parsed
        }

        // WeChat 聊天訊息不可落入通用回退解析
        if (packageName == "com.tencent.mm") {
            return null
        }

        return GenericAmountParser.parse(title, text, appName, ruleName = "GenericFallback")
    }
}
