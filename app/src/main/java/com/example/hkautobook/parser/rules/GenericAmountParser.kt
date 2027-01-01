package com.example.hkautobook.parser.rules

import com.example.hkautobook.data.local.TransactionEntity
import com.example.hkautobook.parser.ParsedTransaction
import java.util.Locale

data class ExtractedAmount(
    val currency: String,
    val amount: Double,
    val rawMatch: String,
    val startIndex: Int,
    val endIndex: Int
)

/**
 * 通用金額、幣別（含雙幣折算優先規則）、收支方向、商戶及分類回退解析器。
 */
object GenericAmountParser {

    // 依明確度排序，避免 HK$100.00 被重複匹配為 $100.00
    private val CURRENCY_PATTERNS: List<Pair<String, Regex>> = listOf(
        "HKD" to Regex("""(?i)(?:HKD|HK\$|港幣|港元)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*元?"""),
        "HKD" to Regex("""(?i)([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:HKD|港幣|港元)"""),
        "CNY" to Regex("""(?i)(?:CNY|RMB|人民幣|人民币|￥|¥)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*元?"""),
        "CNY" to Regex("""(?i)([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:CNY|RMB|人民幣|人民币)"""),
        "JPY" to Regex("""(?i)(?:JPY|JP¥|日圓|日元|円)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:圓|円)?"""),
        "JPY" to Regex("""(?i)([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:JPY|日圓|日元|円)"""),
        "MOP" to Regex("""(?i)(?:MOP|MOP\$|澳門幣|澳門元)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*元?"""),
        "MOP" to Regex("""(?i)([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:MOP|澳門幣|澳門元)"""),
        "USD" to Regex("""(?i)(?:USD|US\$|美元|美金)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""),
        "USD" to Regex("""(?i)([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:USD|美元|美金)"""),
        "GBP" to Regex("""(?i)(?:GBP|£|英鎊)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""),
        "EUR" to Regex("""(?i)(?:EUR|€|歐元)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""),
        "TWD" to Regex("""(?i)(?:TWD|NT\$|新台幣|台幣)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*元?"""),
        "SGD" to Regex("""(?i)(?:SGD|SG\$|S\$|新加坡元|新元|坡紙)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""),
        "SGD" to Regex("""(?i)([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:SGD|新加坡元|新元)"""),
        "THB" to Regex("""(?i)(?:THB|฿|泰銖|泰铢)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*銖?"""),
        "THB" to Regex("""(?i)([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:THB|泰銖|泰铢)"""),
        "VND" to Regex("""(?i)(?:VND|₫|越南盾)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*盾?"""),
        "VND" to Regex("""(?i)([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:VND|越南盾)"""),
        "KRW" to Regex("""(?i)(?:KRW|₩|韓圜|韓元|韩元|원)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*원?"""),
        "KRW" to Regex("""(?i)([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:KRW|韓圜|韓元|韩元|원)"""),
        "HKD" to Regex("""(?<![A-Za-z¥￥฿₫₩])\$([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")
    )

    private val INCOME_KEYWORDS = listOf(
        "退款", "已退款", "退回", "已收到", "收到", "存入", "已存入",
        "已收款", "收款成功", "已收妥", "收妥", "轉入",
        "已誌入", "誌入", "匯入", "出糧", "支薪", "薪金", "回贈",
        "向您轉賬", "向您轉帳", "向你轉賬", "向你轉帳",
        "向您支付", "向你支付", "向您付款", "向你付款", "向您過數", "向你過數",
        "轉賬給您", "轉帳給您", "轉賬給你", "轉帳給你",
        "支付給您", "支付給你", "付款給您", "付款給你",
        "過數給您", "過數給你", "轉給了您", "轉給了你", "轉給您", "轉給你",
        "refund", "refunded", "received", "credited", "credit to", "credited to",
        "deposit", "deposited", "cashback", "salary", "payroll", "incoming",
        "paid you", "sent you", "transferred to you", "transferred you"
    )

    // 避免「登入賬戶 / 進入帳戶 / 輸入帳號 / 載入帳戶」誤命中「入帳 / 入賬」
    val CREDIT_IN_ZH_REGEX = Regex("""(?<![登進輸錄載加插嵌寫])入[帳賬]""")

    private val REPAYMENT_KEYWORDS = listOf(
        "信用卡還款", "信用卡繳款", "信用卡繳費", "繳付信用卡", "繳交卡數", "清還卡數", "卡數",
        "credit card payment", "card repayment", "repayment", "card payment received"
    )

    private val CREDIT_CARD_REPAYMENT_ZH_REGEX = Regex(
        """(?:信用卡|卡戶口|卡賬戶|卡帳戶)[^\n]{0,28}(?:繳款|繳交款項|繳交|繳費|還款)|(?:繳款|繳交款項|還款)[^\n]{0,16}(?:信用卡|卡數)"""
    )

    private val CREDIT_CARD_REPAYMENT_EN_REGEX = Regex(
        """(?i)(?:credit card|card account).{0,30}(?:payment received|received.{0,12}payment|repayment|paid off)|payment received.{0,24}credit card"""
    )

    private val REFUND_OR_CASHBACK_KEYWORDS = listOf(
        "退款", "已退款", "回贈", "現金回贈", "refund", "refunded", "cashback"
    )

    private val TOPUP_KEYWORDS = listOf(
        "自動增值", "增值", "aavs", "top-up", "top up", "topup"
    )

    // 會再產生二次消費通知嘅儲值錢包／交通卡（排除單純英文 "wallet" 以免誤配 Google/Samsung Wallet 付款字眼）
    private val WALLET_TOPUP_ENTITY_KEYWORDS = listOf(
        "八達通", "octopus", "aavs",
        "payme", "alipay", "支付寶", "wechat", "微信",
        "tap & go", "tapngo", "拍住賞", "tng", "boc pay", "bocpay",
        "電子錢包", "錢包", "e-wallet", "ewallet"
    )

    private val WALLET_TOPUP_PACKAGES = setOf(
        "com.octopuscards.nfc_reader",
        "hk.com.hsbc.paymefromhsbc",
        "hk.alipay.wallet",
        "com.tencent.mm",
        "com.bochk.bocpay"
    )

    // 電訊商 / SIM 卡增值屬真實電話費支出，唔會再有二次扣帳，必須保留為 EXPENSE
    private val TELECOM_SIM_KEYWORDS = listOf(
        "sosim", "club sim", "clubsim", "birdie", "自由鳥", "3hk", "3香港",
        "csl", "smartone", "數碼通", "cmhk", "中移動", "中國移動",
        "mysim", "lucky sim", "luckysim", "sun mobile", "儲值卡", "電話卡", "上網卡", "數據卡", "sim卡"
    )

    private val EXPENSE_KEYWORDS = listOf(
        "消費", "付款", "扣帳", "扣賬", "已支付", "支付成功", "轉出", "轉帳", "轉賬",
        "增值", "自動增值", "交易成功", "授權", "簽賬", "簽帳", "過數", "支出", "繳費",
        "purchase", "paid", "payment", "spent", "charged", "debited", "top-up", "top up", "transaction"
    )

    /**
     * 判斷是否屬信用卡還款（涵蓋付款方「繳交卡數／信用卡還款」及發卡方「信用卡已收到繳款／繳交款項」）。
     * 若通知同時含「退款／回贈／cashback」，則交回 INCOME 判斷以免誤傷。
     */
    fun isCreditCardRepaymentText(text: String): Boolean {
        val lower = text.lowercase(Locale.ENGLISH)
        if (REFUND_OR_CASHBACK_KEYWORDS.any { lower.contains(it) }) {
            return false
        }
        return REPAYMENT_KEYWORDS.any { lower.contains(it.lowercase(Locale.ENGLISH)) } ||
            CREDIT_CARD_REPAYMENT_ZH_REGEX.containsMatchIn(lower) ||
            CREDIT_CARD_REPAYMENT_EN_REGEX.containsMatchIn(lower)
    }

    /**
     * 方案 A（白名單制）：
     * 1. 信用卡還款一律視為 TRANSFER。
     * 2. 只有當通知含增值字眼，且非電訊／SIM 卡，並屬於八達通 AAVS／電子錢包（文字或來源 App），
     *    先會歸類為 TRANSFER（避免 double count）；其他商戶（如 SoSIM、會籍／咖啡卡）正常計入支出。
     */
    fun isTransferText(text: String, packageName: String = ""): Boolean {
        if (isCreditCardRepaymentText(text)) {
            return true
        }
        val lower = text.lowercase(Locale.ENGLISH)
        if (TOPUP_KEYWORDS.none { lower.contains(it.lowercase(Locale.ENGLISH)) }) {
            return false
        }
        if (TELECOM_SIM_KEYWORDS.any { lower.contains(it.lowercase(Locale.ENGLISH)) }) {
            return false
        }
        if (lower.contains("aavs")) return true
        if (packageName in WALLET_TOPUP_PACKAGES) return true
        return WALLET_TOPUP_ENTITY_KEYWORDS.any { lower.contains(it.lowercase(Locale.ENGLISH)) }
    }

    // 用於在「折合/約/≈」後方提示 HKD 金額，或作為多金額判斷輔助
    private val BALANCE_PREFIX_REGEX = Regex("""(?:可用餘額|帳戶餘額|賬戶餘額|結餘|餘額|剩餘|balance|available)\s*[:：為是]?\s*$""", RegexOption.IGNORE_CASE)

    fun extractAmounts(text: String): List<ExtractedAmount> {
        val matches = mutableListOf<ExtractedAmount>()
        val occupied = BooleanArray(text.length)

        for ((currency, regex) in CURRENCY_PATTERNS) {
            for (result in regex.findAll(text)) {
                val range = result.range
                if (range.any { idx -> idx in occupied.indices && occupied[idx] }) {
                    continue
                }
                val numStr = result.groupValues.getOrNull(1)?.replace(",", "") ?: continue
                val amount = numStr.toDoubleOrNull() ?: continue
                if (amount <= 0.0) continue

                // 排除緊接在「餘額/結餘」後面的金額，避免把戶口餘額誤判為消費金額
                val prefixStart = maxOf(0, range.first - 16)
                val prefix = text.substring(prefixStart, range.first)
                if (BALANCE_PREFIX_REGEX.containsMatchIn(prefix)) {
                    for (idx in range) {
                        if (idx in occupied.indices) occupied[idx] = true
                    }
                    continue
                }

                for (idx in range) {
                    if (idx in occupied.indices) occupied[idx] = true
                }
                matches.add(
                    ExtractedAmount(
                        currency = currency,
                        amount = amount,
                        rawMatch = result.value.trim(),
                        startIndex = range.first,
                        endIndex = range.last
                    )
                )
            }
        }
        return matches.sortedBy { it.startIndex }
    }

    /**
     * 雙幣折算優先規則：
     * - 若同時存在 HKD 與外幣（如 CNY / JPY / USD / MOP），優先採用 HKD 折算金額，
     *   並於 note 記錄 `原幣：CNY 100.00`
     * - 若僅有外幣，如實記錄該外幣與金額
     */
    fun selectPrimaryAndNote(amounts: List<ExtractedAmount>): Triple<Double, String, String>? {
        if (amounts.isEmpty()) return null

        val hkdAmounts = amounts.filter { it.currency == "HKD" }
        val foreignAmounts = amounts.filter { it.currency != "HKD" }

        return if (hkdAmounts.isNotEmpty() && foreignAmounts.isNotEmpty()) {
            val hkd = hkdAmounts.last()
            val foreign = foreignAmounts.first()
            val note = "原幣：${foreign.currency} ${formatAmountForNote(foreign.amount)}"
            Triple(hkd.amount, "HKD", note)
        } else {
            val primary = amounts.first()
            Triple(primary.amount, primary.currency, "")
        }
    }

    fun detectType(text: String): String {
        val lower = text.lowercase(Locale.ENGLISH)
        // 先判斷收入/退款關鍵字，避免「退款交易成功」被誤判為支出
        val hasIncomeKeyword = INCOME_KEYWORDS.any { keyword -> lower.contains(keyword.lowercase(Locale.ENGLISH)) } ||
            CREDIT_IN_ZH_REGEX.containsMatchIn(lower)
        if (hasIncomeKeyword) {
            // 特殊排除：「未能收到」或「付款成功，收到商戶確認」之類的交易
            if (lower.contains("交易成功") && (lower.contains("消費") || lower.contains("付款") || lower.contains("支付") || lower.contains("扣帳"))) {
                return TransactionEntity.TYPE_EXPENSE
            }
            if ((lower.contains("已支付") && !lower.contains("已支付給")) || lower.contains("付款成功") || lower.contains("扣帳")) {
                return TransactionEntity.TYPE_EXPENSE
            }
            return TransactionEntity.TYPE_INCOME
        }
        if (EXPENSE_KEYWORDS.any { keyword -> lower.contains(keyword.lowercase(Locale.ENGLISH)) }) {
            return TransactionEntity.TYPE_EXPENSE
        }
        return TransactionEntity.TYPE_EXPENSE
    }

    fun extractMerchant(title: String, text: String, defaultAppName: String): String {
        val combined = "$title\n$text"
        val merchantPatterns = listOf(
            Regex("""(?:商戶名稱?|商店|商家|收款方|收款人)\s*[:：]\s*([^\n,，。；;（(]{1,40})"""),
            Regex("""(?:於|在)\s*([^\n,，。；;]{1,30}?)\s*(?:消費|付款|支付|簽賬|簽帳|刷卡|交易|扣帳|已支付)"""),
            Regex("""(?:向|給|轉帳給|轉賬給|支付給)\s*([^\n,，。；;]{1,30}?)\s*(?:支付|付款|轉帳|轉賬|過數|HKD|HK\$|CNY|RMB|人民幣|￥|¥|\$)"""),
            Regex("""(?i)\bat\s+([A-Za-z0-9&'.\- ]{2,35}?)(?:\s+(?:on|for|with|was|has)|[.,;\n]|$)"""),
            Regex("""(?i)\bto\s+([A-Za-z0-9&'.\- ]{2,35}?)(?:\s+(?:on|for|via|with)|[.,;\n]|$)""")
        )

        for (pattern in merchantPatterns) {
            val match = pattern.find(combined)
            val candidate = match?.groupValues?.getOrNull(1)?.trim()
                ?.trim(':', '：', ' ', '-', '—', '"', '「', '」')
            if (!candidate.isNullOrBlank() && candidate.length in 1..40) {
                return candidate
            }
        }

        // 若標題本身簡潔且非純銀行名稱，可作為參考，否則回傳來源名稱
        val cleanTitle = title.trim()
        if (cleanTitle.isNotBlank() &&
            cleanTitle.length <= 24 &&
            !cleanTitle.equals(defaultAppName, ignoreCase = true) &&
            !cleanTitle.contains("交易通知") &&
            !cleanTitle.contains("付款通知") &&
            !cleanTitle.contains("消費提示")
        ) {
            return cleanTitle
        }

        return "$defaultAppName 消費"
    }

    fun guessCategory(merchant: String, text: String): String {
        val haystack = "$merchant $text".lowercase(Locale.ENGLISH)
        return when {
            DINING_KEYWORDS.any { haystack.contains(it) } -> TransactionEntity.CATEGORY_DINING
            TRANSPORT_KEYWORDS.any { haystack.contains(it) } -> TransactionEntity.CATEGORY_TRANSPORT
            DAILY_KEYWORDS.any { haystack.contains(it) } -> TransactionEntity.CATEGORY_DAILY
            ENTERTAINMENT_KEYWORDS.any { haystack.contains(it) } -> TransactionEntity.CATEGORY_ENTERTAINMENT
            SHOPPING_KEYWORDS.any { haystack.contains(it) } -> TransactionEntity.CATEGORY_SHOPPING
            else -> TransactionEntity.CATEGORY_OTHER
        }
    }

    fun parse(
        title: String,
        text: String,
        defaultAppName: String,
        ruleName: String = "Generic"
    ): ParsedTransaction? {
        val combined = listOf(title, text).filter { it.isNotBlank() }.joinToString(" ")
        val amounts = extractAmounts(combined)
        val (primaryAmount, primaryCurrency, note) = selectPrimaryAndNote(amounts) ?: return null
        val type = detectType(combined)
        val merchant = extractMerchant(title, text, defaultAppName)
        val category = guessCategory(merchant, combined)

        return ParsedTransaction(
            amount = primaryAmount,
            currency = primaryCurrency,
            type = type,
            merchant = merchant,
            category = category,
            note = note,
            ruleName = ruleName
        )
    }

    fun formatAmountForNote(amount: Double): String {
        return String.format(Locale.US, "%.2f", amount)
    }

    private val DINING_KEYWORDS = listOf(
        "mcdonald", "麥當勞", "starbucks", "星巴克", "大家樂", "大快活", "美心", "譚仔",
        "壽司郎", "sushiro", "kfc", "肯德基", "吉野家", "太興", "茶餐廳", "冰室", "咖啡",
        "coffee", "cafe", "茶記", "拉麵", "火鍋", "foodpanda", "deliveroo", "keeta",
        "restaurant", "bistro", "bakery", "美團", "喜茶", "瑞幸", "茶飲", "飲品", "餐飲", "食肆"
    )

    private val TRANSPORT_KEYWORDS = listOf(
        "mtr", "港鐵", "八達通", "octopus", "kmb", "九巴", "城巴", "citybus", "uber",
        "taxi", "的士", "小巴", "渡輪", "天星", "高鐵", "12306", "滴滴", "didi",
        "停車場", "parking", "油站", "shell", "caltex", "esso", "sinopec", "隧道", "易通行", "hketoll"
    )

    private val DAILY_KEYWORDS = listOf(
        "7-eleven", "7-11", "circle k", "ok便利店", "百佳", "parknshop", "惠康", "wellcome",
        "donki", "萬寧", "mannings", "屈臣氏", "watsons", "aeon", "一田", "yata",
        "city'super", "sasa", "莎莎", "ikea", "日本城", "supermarket", "超市", "便利店", "藥房"
    )

    private val ENTERTAINMENT_KEYWORDS = listOf(
        "netflix", "spotify", "youtube", "disney", "apple.com/bill", "google play",
        "steam", "playstation", "nintendo", "戲院", "cinema", "mcl", "broadway", "百老匯",
        "emperor cinema", "ktv", "唱k", "演唱會", "ticket", "遊戲", "game"
    )

    private val SHOPPING_KEYWORDS = listOf(
        "uniqlo", "zara", "h&m", "gu ", "muji", "無印", "decathlon", "hktvmall",
        "taobao", "淘寶", "天貓", "jd.com", "京東", "拼多多", "amazon", "apple store",
        "fortress", "豐澤", "百老匯電器", "sogo", "崇光", "lane crawford", "連卡佛",
        "log-on", "誠品", "eshop", "mall", "shop", "百貨", "服裝"
    )
}
