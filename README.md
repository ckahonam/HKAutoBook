# 自動記帳 HK (HKAutoBook)

專為香港用戶設計、輕量且**完全本地優先 (Local-first)** 的 Android 自動記帳 App。

## 核心特色

- **本地優先 / 極致私隱**：所有通知與財務資料 100% 只儲存於手機本地 Room Database，絕不上傳。網絡權限**僅用於**開啟「每日自動更新匯率」時向公開無金鑰 API (`open.er-api.com`) 讀取 HKD 匯率表（關閉後會沿用最後快取或內置參考匯率）。
- **自動記帳 + 極速手動補記**：透過 `NotificationListenerService` 攔截已啟用白名單內的銀行、電子錢包、`Samsung Wallet`、`Google Wallet` 及 `雲閃付` 通知，同時提供手動補記 BottomSheet。
- **雙幣折算優先**：雲閃付及外幣交易若同時包含外幣與港幣折算金額，優先記錄 HKD 金額並於備註保留原幣（例如 `原幣：CNY 100.00`）。
- **跨 App 防重複與防誤殺**：
  - 10 分鐘內相同 `rawHash` 攔截
  - 10 分鐘內不同 `packageName` + 同幣別 + 同收支方向 + 金額誤差 `< 1%` 攔截
  - 同 `packageName` 不同 `rawHash`（連續購買同價商品）必須放行
- **Samsung One UI 防殺保護**：內建權限狀態檢查、電池優化豁免跳轉、可選前台保活通知 (`KeepAliveService`)、`BootReceiver` 及 `onListenerDisconnected()` 自動重連指引。
- **CSV 匯出**：透過 Android Storage Access Framework (SAF) 匯出 UTF-8 (含 BOM) `.csv` 檔案，兼容 Google Sheets 與 Excel。

## 技術棧

- Kotlin 2.0.21 / AGP 8.6.1 / Gradle 8.8
- `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`
- Jetpack Compose + Material 3（深色 / 淺色模式）
- Room Database (SQLite) + Jetpack DataStore (Preferences)
- MVVM (`StateFlow` + Kotlin Coroutines)

## 建置與測試

```bash
# 執行 JVM 單元測試
./gradlew testDebugUnitTest

# 編譯 Debug APK
./gradlew assembleDebug
```

APK 輸出位置：`app/build/outputs/apk/debug/app-debug.apk`

## Samsung 實機安裝貼士

1. 下載 APK（可於本倉庫 **Releases** 頁面直接取得 `app-debug.apk`）並安裝。
2. Android 13+ / One UI 側載 App 若「通知讀取權限」開關反灰，請先到：
   `系統設定 → 應用程式 → 自動記帳 HK → 右上角「⋮」→ 允許受限制的設定`
3. 回到 App「設定」分頁：
   - 開啟「通知讀取權限」
   - 將「忽略電池最佳化」設為 **不受限制 (Unrestricted)**
   - 按需要開啟「前景保活通知」
   - 依指引設定「保持開啟 (Keep open)」與「永不休眠的應用程式」
4. 先到「日誌」分頁點按「模擬測試通知」體驗完整流程，再以真實通知微調 `HongKongBankRules.kt` 及白名單套件名。

## 固定簽名設定（方便日後直接覆蓋更新、保留資料）

GitHub Actions 每次打包預設會產生隨機 `debug.keystore`，會導致手機直接更新時出現「未安裝應用程式」。於 Repo 的 **Settings → Secrets and variables → Actions** 加入以下 4 個 Secrets 後，CI 就會自動改用固定簽名：

- `SIGNING_KEYSTORE_BASE64`（`.jks` 轉為 base64 字串）
- `SIGNING_STORE_PASSWORD`
- `SIGNING_KEY_ALIAS`
- `SIGNING_KEY_PASSWORD`

如未設定上述 Secrets，建置會自動 fallback 至預設 debug keystore，不影響編譯。

## 驗證狀態

- 已通過：`./gradlew testDebugUnitTest`（19 個單元測試：`HongKongBankRulesTest`、`DeduplicationHelperTest`、`CsvExporterTest`）
- 已通過：`./gradlew assembleDebug` 與 Merged Manifest 無 `INTERNET` 權限檢查
- 待實機驗證 (UAT)：真實銀行通知句式與 `packageName`、Samsung One UI 長時間待機保活、SAF 真機匯出至 Google Sheets
