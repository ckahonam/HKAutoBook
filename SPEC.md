# Android 自動記帳 App 開發規格書 (SPEC.md)

## 1. 專案願景與核心原則
開發一款專為香港用戶設計、輕量且**完全本地優先 (Local-first)** 的 Android 自動記帳 App。
- **物理斷網 / 極致私隱**：`AndroidManifest.xml` **嚴禁宣告 `INTERNET` 權限**，確保所有通知內容與財務資料 100% 只儲存於手機本地 Room Database，絕不外傳，方便日後直接打包 APK 分享給家人朋友使用。
- **自動化與補底並重**：主要透過 `NotificationListenerService` 攔截銀行、電子錢包、感應與掃碼支付通知自動記帳，同時提供極速手動補記（現金 / 漏網之魚）功能。
- **目標環境**：`minSdk = 26` (Android 8.0+)，`targetSdk = 34` 或 `35`，特別針對 **Samsung One UI** 電池與後台限制做防殺保護與權限引導。

## 2. 技術棧 (Tech Stack)
- **語言**：Kotlin (1.9+ / 2.0+)
- **UI 框架**：Jetpack Compose + Material 3（支援深色/淺色模式）
- **架構模式**：MVVM + Clean Architecture 概念（Repository Pattern + StateFlow / Kotlin Coroutines）
- **本地資料庫**：Room Database (SQLite)
- **背景監聽**：`NotificationListenerService` + 前台保活通知選項 (`ForegroundService` / `START_STICKY`)
- **本地設定**：Jetpack DataStore (Preferences) 儲存開關、分類規則、白名單套件名
- **非同步與重啟恢復**：`BootReceiver` (`RECEIVE_BOOT_COMPLETED`) 用於開機後檢查狀態或重新綁定監聽
- **資料匯出**：Android Storage Access Framework (SAF) 匯出 `.csv` 檔案（方便日後匯入 Google Sheets）

## 3. 建議專案目錄結構
```text
app/src/main/java/com/example/hkautobook/
├── data/
│   ├── local/
│   │   ├── AppDatabase.kt
│   │   ├── TransactionEntity.kt      // 記帳交易表
│   │   ├── RawNotificationEntity.kt  // 原始通知日誌（方便除錯及調整 Regex）
│   │   └── TransactionDao.kt
│   ├── preferences/
│   │   └── UserPreferences.kt        // DataStore (監聽開關、白名單 App 等)
│   └── repository/
│       └── TransactionRepository.kt
├── service/
│   ├── BookkeepingNotificationService.kt  // 核心 NotificationListenerService
│   ├── KeepAliveService.kt                // 可選的前台保活服務 (防 Samsung 殺後台)
│   └── BootReceiver.kt                    // 開機檢查權限與服務狀態
├── parser/
│   ├── TransactionParser.kt          // 解析器介面與調度器
│   ├── ParsedTransaction.kt          // 解析結果 DTO
│   └── rules/
│       ├── HongKongBankRules.kt      // 香港銀行/支付 App/雲閃付雙幣 Regex 規則
│       └── GenericAmountParser.kt    // 通用金額/商戶回退解析
├── ui/
│   ├── theme/                        // Material 3 主題
│   ├── navigation/                   // Bottom Navigation (首頁 / 日誌 / 設定)
│   ├── screens/
│   │   ├── HomeScreen.kt             // 月度收支總覽、交易清單、快速搜尋
│   │   ├── AddEditSheet.kt           // 手動新增 / 修改交易 BottomSheet
│   │   ├── DebugLogScreen.kt         // 原始通知日誌 (測試期與新增規則必備)
│   │   └── SettingsScreen.kt         // 權限檢查、Samsung 防殺教學、白名單、匯出 CSV
│   └── components/
│       ├── TransactionCard.kt
│       └── PermissionBanner.kt
├── util/
│   ├── CsvExporter.kt
│   ├── DeduplicationHelper.kt        // 跨 App 防重複與防誤殺邏輯
│   └── PermissionUtils.kt            // 檢查通知讀取與電池優化豁免狀態
└── MainActivity.kt
```

## 4. 資料庫設計 (Room Entities)

### `TransactionEntity` (正式記帳紀錄)
- `id`: `Long` (PK, Auto)
- `amount`: `Double` (正數，配合 `type` 判斷收支)
- `currency`: `String` (預設 `"HKD"`，支援 `"CNY"`, `"JPY"`, `"USD"`, `"MOP"` 等)
- `type`: `String` (`"EXPENSE"` / `"INCOME"`)
- `merchant`: `String`
- `category`: `String` (餐飲、交通、購物、日用品、娛樂、其他)
- `sourceApp`: `String`
- `packageName`: `String?`
- `timestamp`: `Long`
- `note`: `String`
- `rawHash`: `String?`
- `isAutoCaptured`: `Boolean`

### `RawNotificationEntity` (除錯與規則優化用)
- `id`: `Long` (PK, Auto)
- `packageName`: `String`
- `appName`: `String`
- `title`: `String`
- `text`: `String`
- `timestamp`: `Long`
- `isParsed`: `Boolean`

## 5. 香港常見銀行與支付工具解析引擎 (`parser/`)
- 預設白名單清單：HSBC HK / Reward+、BOCHK 中銀香港、Hang Seng、SC Mobile、AEON HK、Citi HK、信銀國際 (inMotion)、ZA Bank、Mox Bank、安信、DBS、PayMe、AlipayHK、WeChat Pay HK、Octopus (八達通)、BoC Pay、Google Wallet (`com.google.android.apps.walletnfcrel`)、Samsung Wallet (`com.samsung.android.spay`)、雲閃付 UnionPay (`com.unionpay`)
- 關鍵字排除：OTP、驗證碼、一次性密碼、促銷、登入提示、餘額查詢
- 雙幣折算優先規則：同時出現外幣與 HKD 時，優先記 HKD 金額，原幣寫入 `note`（例：`原幣：CNY 100.00`）
- 跨 App 去重與防誤殺：10 分鐘內相同 `rawHash` 跳過；10 分鐘內不同 `packageName` + 同幣別 + 金額誤差 < 1% 跳過；同 `packageName` 不同 `rawHash` 必須放行。

## 6. 防止 Samsung One UI 殺後台策略
1. 通知讀取權限 (`ACTION_NOTIFICATION_LISTENER_SETTINGS`)
2. 忽略電池最佳化 (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`)
3. 前台保活通知開關 (`KeepAliveService`)
4. Samsung 防殺與 Samsung Wallet 設定指引
5. `onListenerDisconnected()` 呼叫 `requestRebind()`

## 7. UI 畫面需求
1. 首頁 (`HomeScreen`)
2. 通知日誌 (`DebugLogScreen`)
3. 設定 (`SettingsScreen`)

## 8. 分階段建構指引
- Phase 1 — 專案初始化與資料庫
- Phase 2 — 通知服務與解析引擎
- Phase 3 — UI 畫面與權限引導
- Phase 4 — CSV 匯出與最終編譯測試
