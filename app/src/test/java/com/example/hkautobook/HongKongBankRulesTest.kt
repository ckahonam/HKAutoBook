package com.example.hkautobook

import com.example.hkautobook.data.local.TransactionEntity
import com.example.hkautobook.data.preferences.DefaultWhitelistApps
import com.example.hkautobook.parser.DefaultTransactionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HongKongBankRulesTest {

    private val parser = DefaultTransactionParser()

    @Test
    fun `unionpay dual currency prioritizes HKD and records original CNY in note`() {
        val result = parser.parse(
            packageName = "com.unionpay",
            title = "交易成功提醒",
            text = "商戶：喜茶（深圳灣）消費人民幣 100.00 元（折合港幣 HK$108.50）"
        )
        assertNotNull(result)
        assertEquals(108.50, result!!.amount, 0.001)
        assertEquals("HKD", result.currency)
        assertEquals(TransactionEntity.TYPE_EXPENSE, result.type)
        assertEquals("原幣：CNY 100.00", result.note)
    }

    @Test
    fun `unionpay foreign currency only preserves CNY amount`() {
        val result = parser.parse(
            packageName = "com.unionpay",
            title = "掃碼付款成功",
            text = "商戶：美團外賣，已支付 RMB 68.50"
        )
        assertNotNull(result)
        assertEquals(68.50, result!!.amount, 0.001)
        assertEquals("CNY", result.currency)
        assertEquals(TransactionEntity.TYPE_EXPENSE, result.type)
        assertEquals("", result.note)
    }

    @Test
    fun `jpy amount with comma is parsed correctly`() {
        val result = parser.parse(
            packageName = "hk.com.hsbc.hsbchkmobilebanking",
            title = "HSBC 信用卡簽賬",
            text = "您已於 Don Quijote 消費 JPY 1,200"
        )
        assertNotNull(result)
        assertEquals(1200.0, result!!.amount, 0.001)
        assertEquals("JPY", result.currency)
    }

    @Test
    fun `hsbc hk salary and payroll incoming notifications are marked as INCOME`() {
        val zh = parser.parse(
            packageName = "hk.com.hsbc.hsbchkmobilebanking",
            title = "存款通知",
            text = "您的戶口已收到薪金 HKD 25,000.00"
        )
        assertNotNull(zh)
        assertEquals(25000.0, zh!!.amount, 0.001)
        assertEquals("HKD", zh.currency)
        assertEquals(TransactionEntity.TYPE_INCOME, zh.type)

        val en = parser.parse(
            packageName = "hk.com.hsbc.hsbchkmobilebanking",
            title = "HSBC HK",
            text = "HKD 28,500.00 salary has been credited to your account"
        )
        assertNotNull(en)
        assertEquals(28500.0, en!!.amount, 0.001)
        assertEquals("HKD", en.currency)
        assertEquals(TransactionEntity.TYPE_INCOME, en.type)
    }

    @Test
    fun `legacy whitelist package names migrate cleanly to verified play store IDs`() {
        val migrated = DefaultWhitelistApps.migratePackages(
            setOf("hk.com.hsbc.hsbchk", "com.bochk.com", "com.primecredit.wewa", "com.dbs.hk.dbsdigibank")
        )
        assertTrue("hk.com.hsbc.hsbchkmobilebanking" in migrated)
        assertTrue("com.bochk.app.aos" in migrated)
        assertTrue("com.primecredit.projectPCL" in migrated)
        assertTrue("com.compass.rewards" in migrated)
    }

    @Test
    fun `samsung wallet dash merchant format parses properly`() {
        val result = parser.parse(
            packageName = "com.samsung.android.spay",
            title = "付款通知",
            text = "HK$45.00 - 麥當勞 交易成功 (Visa ••1234)"
        )
        assertNotNull(result)
        assertEquals(45.00, result!!.amount, 0.001)
        assertEquals("HKD", result.currency)
        assertEquals(TransactionEntity.CATEGORY_DINING, result.category)
        assertEquals(TransactionEntity.TYPE_EXPENSE, result.type)
    }

    @Test
    fun `google wallet uses title as merchant when present`() {
        val result = parser.parse(
            packageName = "com.google.android.apps.walletnfcrel",
            title = "Starbucks",
            text = "HK$42.00 with Visa •••• 1234"
        )
        assertNotNull(result)
        assertEquals("Starbucks", result!!.merchant)
        assertEquals(42.0, result.amount, 0.001)
        assertEquals("HKD", result.currency)
    }

    @Test
    fun `payme incoming transfer is marked as INCOME`() {
        val result = parser.parse(
            packageName = "hk.com.hsbc.paymefromhsbc",
            title = "PayMe",
            text = "陳大文 已支付給你 HK$120.00"
        )
        assertNotNull(result)
        assertEquals(120.0, result!!.amount, 0.001)
        assertEquals("HKD", result.currency)
        assertEquals(TransactionEntity.TYPE_INCOME, result.type)
    }

    @Test
    fun `refund notification with transaction success is still INCOME`() {
        val result = parser.parse(
            packageName = "hk.com.hsbc.hsbchkmobilebanking",
            title = "退款交易成功",
            text = "您收到商戶退款 HK$250.00"
        )
        assertNotNull(result)
        assertEquals(250.0, result!!.amount, 0.001)
        assertEquals(TransactionEntity.TYPE_INCOME, result.type)
    }

    @Test
    fun `balance amount is ignored when transaction amount exists`() {
        val result = parser.parse(
            packageName = "com.bochk.app.aos",
            title = "扣帳通知",
            text = "已消費HK$50.00，可用餘額HK$1,200.00"
        )
        assertNotNull(result)
        assertEquals(50.0, result!!.amount, 0.001)
        assertEquals("HKD", result.currency)
    }

    @Test
    fun `otp verification code notification is filtered out`() {
        val result = parser.parse(
            packageName = "hk.com.hsbc.hsbchkmobilebanking",
            title = "一次性密碼",
            text = "您的 OTP 驗證碼為 482910，用於 HK$500.00 網上交易，請勿告知他人。"
        )
        assertNull(result)
    }

    @Test
    fun `login alert and promo notifications are filtered out`() {
        assertNull(
            parser.parse(
                packageName = "hk.com.hsbc.hsbchkmobilebanking",
                title = "登入提示",
                text = "您剛於新裝置成功登入 HSBC Mobile Banking。"
            )
        )
        assertNull(
            parser.parse(
                packageName = "com.zhongan.ibank",
                title = "限時優惠",
                text = "立即登記消費抽獎贏取高達 HK$1,000 獎賞！"
            )
        )
        assertNull(
            parser.parse(
                packageName = "com.bochk.app.aos",
                title = "餘額查詢",
                text = "您目前的帳戶餘額查詢結果為 HK$5,000.00"
            )
        )
    }

    @Test
    fun `wechat personal chat containing dollar amount is ignored`() {
        val result = parser.parse(
            packageName = "com.tencent.mm",
            title = "阿明",
            text = "今日食飯夹 HK$150 好唔好？"
        )
        assertNull(result)
    }

    @Test
    fun `keeta coupon and promo notifications with dollar amounts are ignored`() {
        assertNull(
            parser.parse(
                packageName = "com.sankuai.sailor.afooddelivery",
                title = "KeeTa",
                text = "恭喜你獲得 $100 優惠券，立即下單！"
            )
        )
        assertNull(
            parser.parse(
                packageName = "com.sankuai.sailor.afooddelivery",
                title = "限時福利",
                text = "單筆消費滿 $200 送 $100 現金券"
            )
        )
    }

    @Test
    fun `chat message without transaction verb is ignored even in all-apps mode`() {
        val result = parser.parse(
            packageName = "com.whatsapp",
            title = "阿明",
            text = "幫我買杯野 HK$35"
        )
        assertNull(result)
    }

    @Test
    fun `real cashback income and unknown bank payment with verb are still captured`() {
        val cashback = parser.parse(
            packageName = "hk.com.hsbc.hsbchkmobilebanking",
            title = "入帳通知",
            text = "您已收到現金回贈 HK$50.00 已存入戶口"
        )
        assertNotNull(cashback)
        assertEquals(50.0, cashback!!.amount, 0.001)
        assertEquals(TransactionEntity.TYPE_INCOME, cashback.type)

        val unknownBank = parser.parse(
            packageName = "hk.com.example.tapngo",
            title = "付款通知",
            text = "您已支付 HK$68.00"
        )
        assertNotNull(unknownBank)
        assertEquals(68.0, unknownBank!!.amount, 0.001)
        assertEquals(TransactionEntity.TYPE_EXPENSE, unknownBank.type)
    }

    @Test
    fun `thb vnd krw and sgd notifications parse accurately`() {
        val thb = parser.parse("hk.com.hsbc.hsbchkmobilebanking", "簽賬", "您已消費 ฿250.00")
        assertNotNull(thb)
        assertEquals("THB", thb!!.currency)
        assertEquals(250.0, thb.amount, 0.001)

        val vnd = parser.parse("hk.com.hsbc.hsbchkmobilebanking", "簽賬", "您已支付 VND 150,000")
        assertNotNull(vnd)
        assertEquals("VND", vnd!!.currency)
        assertEquals(150000.0, vnd.amount, 0.001)

        val krw = parser.parse("hk.com.hsbc.hsbchkmobilebanking", "簽賬", "您已消費 ₩55,000")
        assertNotNull(krw)
        assertEquals("KRW", krw!!.currency)
        assertEquals(55000.0, krw.amount, 0.001)

        val sgd = parser.parse("hk.com.hsbc.hsbchkmobilebanking", "簽賬", "您已支付 S$18.50")
        assertNotNull(sgd)
        assertEquals("SGD", sgd!!.currency)
        assertEquals(18.5, sgd.amount, 0.001)
    }

    @Test
    fun `octopus auto add value and card repayment are classified as TRANSFER when enabled`() {
        val aavs = parser.parse(
            packageName = "com.samsung.android.spay",
            title = "付款通知",
            text = "HK$500.00 - 八達通自動增值 交易成功",
            treatTopUpAsTransfer = true
        )
        assertNotNull(aavs)
        assertEquals(TransactionEntity.TYPE_TRANSFER, aavs!!.type)
        assertEquals(TransactionEntity.CATEGORY_TRANSFER, aavs.category)

        val asExpense = parser.parse(
            packageName = "com.samsung.android.spay",
            title = "付款通知",
            text = "HK$500.00 - 八達通自動增值 交易成功",
            treatTopUpAsTransfer = false
        )
        assertNotNull(asExpense)
        assertEquals(TransactionEntity.TYPE_EXPENSE, asExpense!!.type)

        val repayment = parser.parse(
            packageName = "hk.com.hsbc.hsbchkmobilebanking",
            title = "還款通知",
            text = "您已完成信用卡還款 HK$3,200.00",
            treatTopUpAsTransfer = true
        )
        assertNotNull(repayment)
        assertEquals(TransactionEntity.TYPE_TRANSFER, repayment!!.type)

        val mtrSpend = parser.parse(
            packageName = "com.octopuscards.nfc_reader",
            title = "付款通知",
            text = "八達通付款 HK$12.00 MTR",
            treatTopUpAsTransfer = true
        )
        assertNotNull(mtrSpend)
        assertEquals(TransactionEntity.TYPE_EXPENSE, mtrSpend!!.type)
    }

    @Test
    fun `failed declined insufficient funds and cancelled emails are ignored`() {
        assertNull(
            parser.parse(
                packageName = "com.google.android.gm",
                title = "自動轉帳通知",
                text = "由於戶口餘額不足，您的戶口未能過數 HK$500.00，請盡快存入資金。"
            )
        )
        assertNull(
            parser.parse(
                packageName = "com.google.android.gm",
                title = "過數通知",
                text = "未能如期轉帳 HK$1,200.00 予陳大文"
            )
        )
        assertNull(
            parser.parse(
                packageName = "hk.com.hsbc.hsbchkmobilebanking",
                title = "轉帳失敗",
                text = "您的 FPS 轉數快轉帳 HK$300.00 失敗"
            )
        )
        assertNull(
            parser.parse(
                packageName = "com.google.android.gm",
                title = "Payment declined",
                text = "Your autopay of HK$88.00 was unsuccessful and could not be processed."
            )
        )
        assertNull(
            parser.parse(
                packageName = "com.google.android.gm",
                title = "交易取消通知",
                text = "您於 HKTVmall 的付款已取消 HK$250.00"
            )
        )
    }

    @Test
    fun `cancelled order refund and unrecognized transaction footer are still captured`() {
        val refund = parser.parse(
            packageName = "com.google.android.gm",
            title = "已取消訂單退款",
            text = "訂單已取消，退款 HK$200.00 已退回您的信用卡"
        )
        assertNotNull(refund)
        assertEquals(200.0, refund!!.amount, 0.001)
        assertEquals(TransactionEntity.TYPE_INCOME, refund.type)

        val validAlert = parser.parse(
            packageName = "hk.com.hsbc.hsbchkmobilebanking",
            title = "HSBC 交易提示",
            text = "您已於 麥當勞 消費 HK$48.00。如您未能識別此交易，請致電熱線。"
        )
        assertNotNull(validAlert)
        assertEquals(48.0, validAlert!!.amount, 0.001)
        assertEquals(TransactionEntity.TYPE_EXPENSE, validAlert.type)
    }

    @Test
    fun `parseWithReason reports custom keyword, failed tx, builtin promo, missing hint, and missing amount`() {
        val custom = parser.parseWithReason(
            packageName = "com.example.shop",
            title = "預約提醒",
            text = "您已付款預約 HK$100.00",
            customExclusionKeywords = listOf("預約")
        ) as com.example.hkautobook.parser.ParseOutcome.Ignored
        assertEquals("命中自訂過濾字：預約", custom.reason)

        val failed = parser.parseWithReason(
            packageName = "com.google.android.gm",
            title = "過數通知",
            text = "未能過數 HK$500.00"
        ) as com.example.hkautobook.parser.ParseOutcome.Ignored
        assertEquals(com.example.hkautobook.data.local.RawNotificationEntity.REASON_FAILED_TX, failed.reason)

        val noHint = parser.parseWithReason(
            packageName = "com.whatsapp",
            title = "阿明",
            text = "今晚食咩 HK$50"
        ) as com.example.hkautobook.parser.ParseOutcome.Ignored
        assertEquals(com.example.hkautobook.data.local.RawNotificationEntity.REASON_NO_TX_HINT, noHint.reason)

        val noAmount = parser.parseWithReason(
            packageName = "hk.com.hsbc.hsbchkmobilebanking",
            title = "交易通知",
            text = "您的付款已完成，詳情請登入查閱。"
        ) as com.example.hkautobook.parser.ParseOutcome.Ignored
        assertEquals(com.example.hkautobook.data.local.RawNotificationEntity.REASON_NO_AMOUNT, noAmount.reason)
    }

    @Test
    fun `looksLikeTransactionNotification skips chat and media noise while keeping amounts and banking keywords`() {
        val rules = com.example.hkautobook.parser.rules.HongKongBankRules
        assertEquals(false, rules.looksLikeTransactionNotification("阿明", "早晨！一陣間食咩好？"))
        assertEquals(false, rules.looksLikeTransactionNotification("Spotify", "Now Playing · Track Title"))
        assertEquals(false, rules.looksLikeTransactionNotification("新聞速遞", "今日天氣預測多雲有微雨"))

        assertEquals(true, rules.looksLikeTransactionNotification("Card Alert", "Charged AUD 25.00"))
        assertEquals(true, rules.looksLikeTransactionNotification("Shop", "Order total 128.50"))
        assertEquals(true, rules.looksLikeTransactionNotification("銀行電郵", "未能過數通知"))
        assertEquals(true, rules.looksLikeTransactionNotification("Billing", "Your monthly invoice has been billed"))
        assertEquals(true, rules.looksLikeTransactionNotification("KeeTa", "恭喜你獲得 $100 優惠券"))
    }

    @Test
    fun `scheduled SoSIM auto top-up setting SMS and upcoming charge alerts are ignored`() {
        val sosimSms = parser.parseWithReason(
            packageName = "com.google.android.apps.messaging",
            title = "#SoSIM",
            text = "[SoSIM提示] 自動增值設定：\n你的賬戶 (67533434) 將於每月1號以已登記的信用卡增值 HK$41。\n你可於賬戶主頁 > 設定 > 自動增值 內隨時更改設定。"
        ) as com.example.hkautobook.parser.ParseOutcome.Ignored
        assertEquals(
            com.example.hkautobook.data.local.RawNotificationEntity.REASON_SCHEDULED_NOTICE,
            sosimSms.reason
        )

        val upcomingEn = parser.parseWithReason(
            packageName = "com.google.android.gm",
            title = "Subscription Reminder",
            text = "Your plan of HK$78.00 will be charged automatically next week."
        ) as com.example.hkautobook.parser.ParseOutcome.Ignored
        assertEquals(
            com.example.hkautobook.data.local.RawNotificationEntity.REASON_SCHEDULED_NOTICE,
            upcomingEn.reason
        )
    }

    @Test
    fun `scheme A marks wallet and octopus top-ups as TRANSFER while SoSIM and merchant top-ups stay EXPENSE`() {
        val sosimCharge = parser.parse(
            packageName = "com.samsung.android.spay",
            title = "付款通知",
            text = "HK$41.00 - SoSIM 自動增值 交易成功",
            treatTopUpAsTransfer = true
        )
        assertNotNull(sosimCharge)
        assertEquals(TransactionEntity.TYPE_EXPENSE, sosimCharge!!.type)

        val starbucksTopUp = parser.parse(
            packageName = "hk.com.hsbc.hsbchkmobilebanking",
            title = "交易通知",
            text = "您已於 Starbucks Card 增值 HK$100.00",
            treatTopUpAsTransfer = true
        )
        assertNotNull(starbucksTopUp)
        assertEquals(TransactionEntity.TYPE_EXPENSE, starbucksTopUp!!.type)

        val paymeTopUp = parser.parse(
            packageName = "hk.com.hsbc.hsbchkmobilebanking",
            title = "轉帳通知",
            text = "您已為 PayMe 增值 HK$500.00",
            treatTopUpAsTransfer = true
        )
        assertNotNull(paymeTopUp)
        assertEquals(TransactionEntity.TYPE_TRANSFER, paymeTopUp!!.type)

        val octopusAppTopUp = parser.parse(
            packageName = "com.octopuscards.nfc_reader",
            title = "自動增值",
            text = "已完成自動增值 HK$500.00",
            treatTopUpAsTransfer = true
        )
        assertNotNull(octopusAppTopUp)
        assertEquals(TransactionEntity.TYPE_TRANSFER, octopusAppTopUp!!.type)
    }

    @Test
    fun `payme real incoming transfer with 向您轉賬 parses as INCOME with sender and memo`() {
        val incoming = parser.parse(
            packageName = "hk.com.hsbc.paymefromhsbc",
            title = "PayMe",
            text = "Yui Kwong Yip向您轉賬港幣260.00元，轉賬訊息為sj。"
        )
        assertNotNull(incoming)
        assertEquals(260.0, incoming!!.amount, 0.001)
        assertEquals("HKD", incoming.currency)
        assertEquals(TransactionEntity.TYPE_INCOME, incoming.type)
        assertEquals("Yui Kwong Yip", incoming.merchant)
        assertEquals("訊息：sj", incoming.note)

        val outgoingKelvin = parser.parse(
            packageName = "hk.com.hsbc.paymefromhsbc",
            title = "PayMe",
            text = "您已向 Kelvin Ho 支付 HK$88.50"
        )
        assertNotNull(outgoingKelvin)
        assertEquals(88.50, outgoingKelvin!!.amount, 0.001)
        assertEquals(TransactionEntity.TYPE_EXPENSE, outgoingKelvin.type)
        assertEquals("Kelvin Ho", outgoingKelvin.merchant)
    }

    @Test
    fun `hang seng credit card repayment received is TRANSFER while refunds and cashback stay INCOME`() {
        val hangSeng = parser.parse(
            packageName = "com.hangseng.rbmobile",
            title = "你的信用卡 已收到一筆繳款",
            text = "你的恒生信用卡(結尾號碼為6172) 已於01/01/2027收到 HKD7,315.61繳交款項。查看繳款詳情。",
            treatTopUpAsTransfer = true
        )
        assertNotNull(hangSeng)
        assertEquals(7315.61, hangSeng!!.amount, 0.001)
        assertEquals("HKD", hangSeng.currency)
        assertEquals(TransactionEntity.TYPE_TRANSFER, hangSeng.type)
        assertEquals(TransactionEntity.CATEGORY_TRANSFER, hangSeng.category)

        val enRepayment = parser.parse(
            packageName = "com.citibank.mobile.hk",
            title = "Card Payment Received",
            text = "Payment received of HKD 4,500.00 for your credit card ending 1234.",
            treatTopUpAsTransfer = true
        )
        assertNotNull(enRepayment)
        assertEquals(TransactionEntity.TYPE_TRANSFER, enRepayment!!.type)

        val cardRefund = parser.parse(
            packageName = "com.hangseng.rbmobile",
            title = "信用卡退款通知",
            text = "你的恒生信用卡已收到退款 HKD 200.00",
            treatTopUpAsTransfer = true
        )
        assertNotNull(cardRefund)
        assertEquals(TransactionEntity.TYPE_INCOME, cardRefund!!.type)

        val topUpCashback = parser.parse(
            packageName = "hk.com.hsbc.hsbchkmobilebanking",
            title = "現金回贈",
            text = "您已收到 PayMe 增值現金回贈 HK$20.00",
            treatTopUpAsTransfer = true
        )
        assertNotNull(topUpCashback)
        assertEquals(TransactionEntity.TYPE_INCOME, topUpCashback!!.type)
    }

    @Test
    fun `sosim top-up confirmation SMS parses as EXPENSE and not INCOME or TRANSFER`() {
        val outcome = parser.parseWithReason(
            packageName = "com.google.android.apps.messaging",
            title = "#SoSIM",
            text = "[SoSIM確認] 你已成功增值。 \n儲值卡號碼：67533434\n增值金額 : \$41.0\n最新儲值卡/號碼到期日：17/05/2027 09:31 (香港時間)\n\n**注意** 如你的現有服務組合已到期，請登入賬戶並選購組合以繼續使用服務。\n查詢有效組合： sosimhk.com/dash/tc",
            treatTopUpAsTransfer = true
        )
        assertTrue("Expected Success but got $outcome", outcome is com.example.hkautobook.parser.ParseOutcome.Success)
        val tx = (outcome as com.example.hkautobook.parser.ParseOutcome.Success).transaction
        assertEquals(41.0, tx.amount, 0.001)
        assertEquals("HKD", tx.currency)
        assertEquals(TransactionEntity.TYPE_EXPENSE, tx.type)

        val realCredit = parser.parse(
            packageName = "hk.com.hsbc.hsbchkmobilebanking",
            title = "入賬通知",
            text = "HKD 500.00 已成功入賬"
        )
        assertNotNull(realCredit)
        assertEquals(TransactionEntity.TYPE_INCOME, realCredit!!.type)

        val loginFooterPurchase = parser.parse(
            packageName = "hk.com.hsbc.hsbchkmobilebanking",
            title = "消費提示",
            text = "您已消費 HK$99.00，詳情請登入賬戶查閱。"
        )
        assertNotNull(loginFooterPurchase)
        assertEquals(TransactionEntity.TYPE_EXPENSE, loginFooterPurchase!!.type)
    }
}
