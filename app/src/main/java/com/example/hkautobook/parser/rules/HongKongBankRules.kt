package com.example.hkautobook.parser.rules

import com.example.hkautobook.data.local.RawNotificationEntity
import com.example.hkautobook.data.local.TransactionEntity
import com.example.hkautobook.parser.ParsedTransaction

data class BankRule(
    val name: String,
    val packageNames: Set<String>,
    val matcher: (title: String, text: String, appName: String) -> ParsedTransaction?
)

/**
 * 香港常見銀行、電子錢包、Samsung Wallet、Google Wallet 與雲閃付雙幣 Regex 規則集。
 * 採用模組化陣列設計，日後新增或調整規則只需於 RULES 增刪條目。
 */
object HongKongBankRules {

    // OTP / 宣傳優惠券 / 登入 / 純餘額查詢 排除關鍵字
    private val STRICT_EXCLUSION_KEYWORDS = listOf(
        "驗證碼", "验证码", "otp", "一次性密碼", "一次性密码", "動態密碼", "动态密码",
        "verification code", "one-time password", "one time password", "security code",
        "passcode", "sms密碼", "sms code", "授權碼",
        "促銷", "優惠推廣", "限時優惠", "立即登記", "立即申請", "抽獎", "贏取",
        "優惠券", "現金券", "折扣券", "代金券", "禮券", "優惠碼", "立減",
        "消費滿", "單筆滿", "滿$", "滿 $", "減$", "減 $", "免運",
        "立即領取", "免費領取", "領券", "領取優惠", "高達", "最高可獲",
        "現金回贈高達", "低至", "迎新獎賞", "借貸", "私人貸款", "推廣活動",
        "promo", "promotion", "promo code", "coupon", "voucher", "discount",
        "free delivery", "% off", "cashback up to", "welcome gift", "limited time offer", "apply now",
        "登入提示", "成功登入", "新裝置登入", "login alert", "signed in from", "new device sign",
        "餘額查詢", "結餘查詢", "結餘提示", "balance inquiry", "account balance alert"
    )

    // 交易失敗 / 未能過數 / 被拒 / 餘額不足 排除關鍵字
    private val FAILED_TRANSACTION_KEYWORDS = listOf(
        "失敗", "失败", "未有過數", "未有成功", "未成功", "不成功", "並未成功",
        "被拒", "被拒絕", "已拒絕", "拒絕交易", "拒付", "未獲授權", "未獲批准", "不獲批准", "未批核",
        "彈票", "退票",
        "餘額不足", "結餘不足", "存款不足", "資金不足", "信用額不足", "額度不足", "餘額不夠", "超出信用額",
        "已中止", "已終止", "已撤銷", "已失效", "交易無效", "付款無效", "轉帳無效", "轉賬無效",
        "failed", "failure", "unsuccessful", "not successful", "declined", "rejected",
        "not processed", "could not process", "could not be processed", "couldn't process", "couldn't be processed",
        "unable to process", "unable to complete", "unable to transfer", "unable to pay", "unable to charge",
        "could not be completed", "couldn't be completed", "cannot be processed", "cannot be completed",
        "not completed", "not approved", "not authorised", "not authorized", "unauthorised", "unauthorized",
        "insufficient funds", "insufficient balance", "bounced", "dishonoured", "dishonored"
    )

    // 精準匹配「未能過數 / 無法完成 / 未能自動轉帳」等句式，避免誤殺銀行安全頁尾「如您未能識別此交易」
    private val FAILED_ZH_REGEX = Regex(
        """(?:未能|無法|无法)(?:成功|即時|如期|自動|顺利|順利|正常|繼續|暫時|為您|為你|幫你|幫您)?(?:過數|过数|過帳|過賬|轉帳|轉賬|转账|自動轉帳|自動轉賬|付款|支付|扣帳|扣賬|扣款|扣除|增值|完成|處理|处理|成功|進行|授權|執行|收到|收款|存入|入帳|入賬|兌現|繳費|繳付|還款|過戶|辦妥)"""
    )

    // 預約／設定變更／未來扣帳提醒（未真正扣帳，如 SoSIM「自動增值設定：將於每月1號增值 HK$41」）
    private val SCHEDULED_NOTICE_KEYWORDS = listOf(
        "自動增值設定", "自動轉帳設定", "自動轉賬設定", "自動付款設定", "隨時更改設定",
        "到期提醒", "到期提示", "還款提示", "繳費提示", "續費提醒", "自動續費通知",
        "will be charged", "will be debited", "will be deducted", "will be topped up",
        "will renew", "will auto-renew", "upcoming payment", "upcoming charge",
        "scheduled payment", "auto top-up setting", "auto-pay setting", "autopay setting",
        "payment due", "due date reminder"
    )

    private val FUTURE_CHARGE_ZH_REGEX = Regex(
        """將於[^。\n]{0,24}(?:扣帳|扣賬|扣款|過數|過帳|過賬|轉帳|轉賬|增值|繳付|繳費|還款|收取|自動續費|續期|執行|生效)"""
    )

    private val UPCOMING_CHARGE_ZH_REGEX = Regex(
        """即將(?:扣帳|扣賬|扣款|過數|過帳|過賬|轉帳|轉賬|增值|繳付|繳費|還款|到期|續費|自動續費)"""
    )

    // 取消類通知（若同時含「退款 / 退回 / refund」，則屬真實退款收入，不應排除）
    private val CANCELLED_TRANSACTION_KEYWORDS = listOf(
        "已取消", "取消交易", "交易取消", "付款取消", "轉帳取消", "轉賬取消",
        "過數取消", "取消付款", "取消轉帳", "取消轉賬", "取消扣帳", "cancelled", "canceled"
    )

    private val REFUND_ALLOW_KEYWORDS = listOf(
        "退款", "退回", "refund", "refunded"
    )

    // 明確交易動作（用於排除非交易純宣傳/聊天/優惠通知）
    private val TRANSACTION_HINT_KEYWORDS = listOf(
        "消費", "消费", "付款", "扣帳", "扣賬", "已支付", "支付", "轉出", "轉入",
        "轉帳", "轉賬", "自動轉帳", "自動轉賬", "轉數快", "增值", "交易", "授權", "簽賬", "簽帳",
        "退款", "退回", "存入", "收到", "收款", "已收妥", "收妥", "過數",
        "誌入", "誌帳", "誌賬", "匯入", "出糧", "支薪", "薪金", "繳費", "繳款", "繳交",
        "paid", "payment", "purchase", "spent", "charged", "refund", "received",
        "transfer", "debited", "credited", "credit", "top-up", "top up", "transaction",
        "deposit", "salary", "payroll", "autopay", "fps", "aavs", "topup", "還款", "repayment"
    )

    // 感應支付錢包（例如 Google Wallet 常只顯示 "HK$42.00 with Visa •••• 1234" 而無消費動詞）
    val TAP_WALLET_PACKAGES: Set<String> = setOf(
        "com.google.android.apps.walletnfcrel",
        "com.samsung.android.spay"
    )

    fun findExclusionReason(
        title: String,
        text: String,
        requireTransactionHint: Boolean = true,
        customExclusionKeywords: List<String> = emptyList()
    ): String? {
        val combined = "$title $text".lowercase()
        if (combined.isBlank()) return RawNotificationEntity.REASON_NO_TX_HINT

        val matchedCustom = customExclusionKeywords
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() && combined.contains(it.lowercase()) }
        if (matchedCustom != null) {
            return "${RawNotificationEntity.REASON_CUSTOM_KEYWORD_PREFIX}$matchedCustom"
        }

        if (STRICT_EXCLUSION_KEYWORDS.any { combined.contains(it.lowercase()) }) {
            return RawNotificationEntity.REASON_EXCLUDED_BUILTIN
        }
        if (SCHEDULED_NOTICE_KEYWORDS.any { combined.contains(it.lowercase()) } ||
            FUTURE_CHARGE_ZH_REGEX.containsMatchIn(combined) ||
            UPCOMING_CHARGE_ZH_REGEX.containsMatchIn(combined)
        ) {
            return RawNotificationEntity.REASON_SCHEDULED_NOTICE
        }
        if (FAILED_TRANSACTION_KEYWORDS.any { combined.contains(it.lowercase()) } ||
            FAILED_ZH_REGEX.containsMatchIn(combined)
        ) {
            return RawNotificationEntity.REASON_FAILED_TX
        }
        val isCancelled = CANCELLED_TRANSACTION_KEYWORDS.any { combined.contains(it.lowercase()) }
        val isRefund = REFUND_ALLOW_KEYWORDS.any { combined.contains(it.lowercase()) }
        if (isCancelled && !isRefund) {
            return RawNotificationEntity.REASON_FAILED_TX
        }
        val hasTransactionHint = TRANSACTION_HINT_KEYWORDS.any { combined.contains(it.lowercase()) } ||
            GenericAmountParser.CREDIT_IN_ZH_REGEX.containsMatchIn(combined)
        if (requireTransactionHint) {
            return if (!hasTransactionHint) RawNotificationEntity.REASON_NO_TX_HINT else null
        }
        val hasCurrencySymbol = combined.contains("hk$") || combined.contains("hkd") ||
            combined.contains("cny") || combined.contains("rmb") || combined.contains("人民幣") ||
            combined.contains("jpy") || combined.contains("usd") || combined.contains("mop") ||
            combined.contains("$") || combined.contains("¥") || combined.contains("￥")
        return if (!hasTransactionHint && !hasCurrencySymbol) RawNotificationEntity.REASON_NO_TX_HINT else null
    }

    // 用於「日誌只記似交易通知」模式的額外帳單／收據／常見外幣提示
    private val EXTRA_LOG_TRANSACTION_KEYWORDS = listOf(
        "billed", "settled", "receipt", "invoice", "debit", "withdraw", "withdrawn",
        "扣款", "收據", "發票", "帳單", "賬單", "結帳", "結賬", "提款", "提現",
        "優惠券", "現金券", "折扣券", "立減"
    )

    private val LOG_CURRENCY_OR_AMOUNT_REGEX = Regex(
        """(?i)(?:hk\$|hkd|cny|rmb|人民幣|人民币|jpy|日圓|日元|usd|us\$|mop|gbp|eur|twd|nt\$|sgd|sg\$|s\$|thb|泰銖|vnd|越南盾|krw|韓圜|韓元|aud|cad|nzd|chf|myr|php|idr|[\$¥￥£€฿₫₩]|[0-9]+[.,][0-9]{2}\b|[0-9,]+\s*(?:元|蚊|圓|銖|盾))"""
    )

    /**
     * 判斷非白名單 App 的通知是否「似交易」（含金額／幣別、交易字眼、失敗／取消字眼或帳單收據字眼）。
     * 用於開啟「所有 App」時大幅減少新聞、普通聊天、媒體播放等無關通知佔滿日誌。
     */
    fun looksLikeTransactionNotification(title: String, text: String): Boolean {
        val combined = "$title $text".trim().lowercase()
        if (combined.isBlank()) return false
        if (LOG_CURRENCY_OR_AMOUNT_REGEX.containsMatchIn(combined)) return true
        if (TRANSACTION_HINT_KEYWORDS.any { combined.contains(it.lowercase()) } ||
            GenericAmountParser.CREDIT_IN_ZH_REGEX.containsMatchIn(combined)
        ) return true
        if (FAILED_TRANSACTION_KEYWORDS.any { combined.contains(it.lowercase()) } ||
            FAILED_ZH_REGEX.containsMatchIn(combined)
        ) return true
        if (CANCELLED_TRANSACTION_KEYWORDS.any { combined.contains(it.lowercase()) }) return true
        if (REFUND_ALLOW_KEYWORDS.any { combined.contains(it.lowercase()) }) return true
        if (EXTRA_LOG_TRANSACTION_KEYWORDS.any { combined.contains(it.lowercase()) }) return true
        return false
    }

    fun isExcludedNotification(
        title: String,
        text: String,
        requireTransactionHint: Boolean = true,
        customExclusionKeywords: List<String> = emptyList()
    ): Boolean {
        return findExclusionReason(
            title = title,
            text = text,
            requireTransactionHint = requireTransactionHint,
            customExclusionKeywords = customExclusionKeywords
        ) != null
    }

    /**
     * 模組化規則陣列：優先匹配特定 App 句式（如雲閃付雙幣、Samsung Wallet、Google Wallet、HSBC、AlipayHK 等）。
     */
    val RULES: List<BankRule> = listOf(
        // 1. 雲閃付 UnionPay（含 CNY/HKD 雙幣折算）
        BankRule(
            name = "UnionPay Dual-Currency",
            packageNames = setOf("com.unionpay"),
            matcher = { title, text, appName ->
                val combined = "$title $text"
                val amounts = GenericAmountParser.extractAmounts(combined)
                val primary = GenericAmountParser.selectPrimaryAndNote(amounts) ?: return@BankRule null

                // 常見雲閃付格式：「商戶：喜茶；消費人民幣100.00元（折合港幣HK$108.50）」
                val merchant = Regex("""(?:商戶|商户|商家|於|在)\s*[:：]?\s*([^\n，,。；;（(]{1,30}?)(?=[，,。；;（(]|消費|消费|付款|交易|$)""")
                    .find(combined)?.groupValues?.getOrNull(1)?.trim()
                    ?.takeIf { it.isNotBlank() && !it.contains("雲閃付") && !it.contains("云闪付") }
                    ?: GenericAmountParser.extractMerchant(title, text, appName)

                val type = GenericAmountParser.detectType(combined)
                ParsedTransaction(
                    amount = primary.first,
                    currency = primary.second,
                    type = type,
                    merchant = merchant,
                    category = GenericAmountParser.guessCategory(merchant, combined),
                    note = primary.third,
                    ruleName = "UnionPay"
                )
            }
        ),

        // 2. Samsung Wallet（常見格式：「HK$45.00 - 麥當勞」、「於 7-Eleven 消費 HK$18.00」）
        BankRule(
            name = "Samsung Wallet",
            packageNames = setOf("com.samsung.android.spay"),
            matcher = { title, text, appName ->
                val combined = "$title $text"
                val amounts = GenericAmountParser.extractAmounts(combined)
                val primary = GenericAmountParser.selectPrimaryAndNote(amounts) ?: return@BankRule null

                // 嘗試匹配 "HK$45.00 - 商戶名" 或標題為商戶名
                val dashMerchant = Regex("""(?:HK\$|HKD|CNY|RMB|JPY|USD|MOP|\$|¥|￥)\s*[0-9,]+\.?[0-9]*\s*[-–—]\s*([^\n•·]{1,35})""")
                    .find(combined)?.groupValues?.getOrNull(1)?.trim()
                val merchant = dashMerchant
                    ?: GenericAmountParser.extractMerchant(title, text, appName)

                val type = GenericAmountParser.detectType(combined)
                ParsedTransaction(
                    amount = primary.first,
                    currency = primary.second,
                    type = type,
                    merchant = merchant,
                    category = GenericAmountParser.guessCategory(merchant, combined),
                    note = primary.third,
                    ruleName = "SamsungWallet"
                )
            }
        ),

        // 3. Google Wallet（常見格式：「HK$50.00 with Visa •••• 1234」、Title 為商戶名稱）
        BankRule(
            name = "Google Wallet",
            packageNames = setOf("com.google.android.apps.walletnfcrel"),
            matcher = { title, text, appName ->
                val combined = "$title $text"
                val amounts = GenericAmountParser.extractAmounts(combined)
                val primary = GenericAmountParser.selectPrimaryAndNote(amounts) ?: return@BankRule null

                val merchant = if (title.isNotBlank() &&
                    !title.contains("Google", ignoreCase = true) &&
                    !title.contains("Wallet", ignoreCase = true)
                ) {
                    title.trim()
                } else {
                    GenericAmountParser.extractMerchant(title, text, appName)
                }

                val type = GenericAmountParser.detectType(combined)
                ParsedTransaction(
                    amount = primary.first,
                    currency = primary.second,
                    type = type,
                    merchant = merchant,
                    category = GenericAmountParser.guessCategory(merchant, combined),
                    note = primary.third,
                    ruleName = "GoogleWallet"
                )
            }
        ),

        // 4. PayMe（付款 / 收款 / 轉帳）
        BankRule(
            name = "PayMe",
            packageNames = setOf("hk.com.hsbc.paymefromhsbc"),
            matcher = { title, text, appName ->
                val combined = "$title $text"
                val amounts = GenericAmountParser.extractAmounts(combined)
                val primary = GenericAmountParser.selectPrimaryAndNote(amounts) ?: return@BankRule null

                val lower = combined.lowercase()
                val isIncoming = Regex(
                    """(?:paid you|sent you|transferred(?: to)? you|收到|退款|向[您你](?:轉[帳賬]|支付|付款|過數)|(?:支付|付款|轉[帳賬]|過數|轉)給[您你]|轉給了[您你])""",
                    RegexOption.IGNORE_CASE
                ).containsMatchIn(lower)
                val type = if (isIncoming) TransactionEntity.TYPE_INCOME else TransactionEntity.TYPE_EXPENSE

                val merchant = if (isIncoming) {
                    Regex(
                        """([^\n|]{1,32}?)\s*(?:向[您你](?:轉[帳賬]|支付|付款|過數)|(?:已)?(?:支付|付款|轉[帳賬]|過數|轉)給[您你]|轉給了[您你]|paid you|sent you|transferred(?: to)? you)""",
                        RegexOption.IGNORE_CASE
                    ).find(text)?.groupValues?.getOrNull(1)?.trim()
                        ?.takeIf { it.isNotBlank() && !it.equals("PayMe", ignoreCase = true) }
                        ?: GenericAmountParser.extractMerchant(title, text, appName)
                } else {
                    Regex(
                        """(?:你已支付|您已支付|已向|paid|向)\s*([^\n]{1,30}?)\s*(?:轉[帳賬]|支付|付款|過數|HK\$|HKD|港幣|\$)""",
                        RegexOption.IGNORE_CASE
                    ).find(text)?.groupValues?.getOrNull(1)?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?: GenericAmountParser.extractMerchant(title, text, appName)
                }

                val transferMemo = Regex("""轉[帳賬]訊息[為是:：]\s*([^。，,\n]{1,40})""")
                    .find(text)?.groupValues?.getOrNull(1)?.trim()
                    ?.takeIf { it.isNotBlank() }
                val note = listOfNotNull(
                    primary.third.takeIf { it.isNotBlank() },
                    transferMemo?.let { "訊息：$it" }
                ).joinToString(" · ")

                ParsedTransaction(
                    amount = primary.first,
                    currency = primary.second,
                    type = type,
                    merchant = merchant,
                    category = GenericAmountParser.guessCategory(merchant, combined),
                    note = note,
                    ruleName = "PayMe"
                )
            }
        ),

        // 5. AlipayHK & WeChat Pay HK（支援內地消費 CNY/HKD 雙幣）
        BankRule(
            name = "AlipayHK / WeChat Pay HK",
            packageNames = setOf("hk.alipay.wallet", "com.tencent.mm"),
            matcher = { title, text, appName ->
                val combined = "$title $text"
                val isWeChat = appName.contains("WeChat", ignoreCase = true)
                // WeChat 同時是聊天 App：必須包含明確支付字眼，避免將聊天訊息中的金額誤判為交易
                if (isWeChat && !listOf("微信支付", "WeChat Pay", "已支付", "已付款", "收款", "退款", "轉帳", "轉賬").any {
                        combined.contains(it, ignoreCase = true)
                    }
                ) {
                    return@BankRule null
                }
                GenericAmountParser.parse(title, text, appName, ruleName = if (isWeChat) "WeChatPayHK" else "AlipayHK")
            }
        ),

        // 6. HSBC / BOCHK / Hang Seng / SC / Citi / ZA / Mox / DBS Card+ HK / AEON / inMotion / OmyCard / Octopus
        BankRule(
            name = "HK Banks & Octopus",
            packageNames = setOf(
                "hk.com.hsbc.hsbchkmobilebanking",
                "hk.com.hsbc.hsbchkrewards",
                "com.bochk.app.aos",
                "com.bochk.bocpay",
                "com.hangseng.rbmobile",
                "com.scb.breezebanking.hk",
                "hk.com.aeoncredit.mobile",
                "com.citibank.mobile.hk",
                "com.citic.inmotion",
                "com.zhongan.ibank",
                "com.mox.app",
                "com.primecredit.projectPCL",
                "com.compass.rewards",
                "com.octopuscards.nfc_reader"
            ),
            matcher = { title, text, appName ->
                GenericAmountParser.parse(title, text, appName, ruleName = "HKBank")
            }
        )
    )
}
