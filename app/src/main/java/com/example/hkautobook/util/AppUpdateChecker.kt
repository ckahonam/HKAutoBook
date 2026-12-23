package com.example.hkautobook.util

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.example.hkautobook.MainActivity
import com.example.hkautobook.R
import com.example.hkautobook.service.UpdateCheckReceiver
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val tagName: String,
    val versionName: String,
    val releaseUrl: String,
    val apkDownloadUrl: String? = null
)

/**
 * 透過公開 GitHub Releases API 檢查新版本（支援 prerelease 如 v1.0.12-debug），
 * 支援背景定期檢查並發出一次性新版本通知、於 App 內直接下載 APK 及喚起系統安裝器覆蓋更新。
 * 以純 Kotlin 實作 JSON 解析，確保可在 JVM 單元測試環境直接驗證。
 */
object AppUpdateChecker {

    const val RELEASES_API_URL =
        "https://api.github.com/repos/ckahonam/HKAutoBook/releases?per_page=10"
    const val RELEASES_PAGE_URL =
        "https://github.com/ckahonam/HKAutoBook/releases"
    const val CHECK_INTERVAL_MS: Long = 24L * 60L * 60L * 1000L // 開啟 App 每日最多自動檢查一次
    const val BACKGROUND_CHECK_INTERVAL_MS: Long = 12L * 60L * 60L * 1000L // 背景每 12 小時檢查一次
    const val UPDATE_CHANNEL_ID = "hk_autobook_updates"
    const val UPDATE_NOTIFICATION_ID = 1002
    const val ACTION_OPEN_UPDATE = "com.example.hkautobook.action.OPEN_UPDATE"
    private const val REQUEST_CODE_OPEN_UPDATE = 10
    private const val REQUEST_CODE_BG_UPDATE_ALARM = 11
    private const val UPDATES_DIR = "updates"
    private const val UPDATE_APK_NAME = "HKAutoBook-update.apk"

    fun normalizeVersion(raw: String): String {
        return raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
    }

    fun compareVersions(remote: String, current: String): Int {
        val rParts = normalizeVersion(remote).split('.').map { it.toIntOrNull() ?: 0 }
        val cParts = normalizeVersion(current).split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrElse(i) { 0 }
            val cv = cParts.getOrElse(i) { 0 }
            if (rv != cv) return rv.compareTo(cv)
        }
        return 0
    }

    /**
     * 從 GitHub `/releases` JSON 陣列找出版本號最高且非 draft 的發佈。
     */
    fun parseLatestRelease(json: String): UpdateInfo? {
        val objects = splitTopLevelJsonObjects(json)
        var best: UpdateInfo? = null

        for (obj in objects) {
            val isDraft = Regex(""""draft"\s*:\s*(true|false)""")
                .find(obj)?.groupValues?.getOrNull(1) == "true"
            if (isDraft) continue

            val tagName = extractTopLevelString(obj, "tag_name") ?: continue
            val htmlUrl = extractTopLevelString(obj, "html_url") ?: RELEASES_PAGE_URL
            val apkUrl = Regex(""""browser_download_url"\s*:\s*"([^"]+\.apk)"""" )
                .find(obj)?.groupValues?.getOrNull(1)
            val normalized = normalizeVersion(tagName)
            if (normalized.isBlank()) continue

            val candidate = UpdateInfo(
                tagName = tagName,
                versionName = normalized,
                releaseUrl = htmlUrl,
                apkDownloadUrl = apkUrl
            )
            if (best == null || compareVersions(candidate.versionName, best.versionName) > 0) {
                best = candidate
            }
        }
        return best
    }

    fun checkForUpdate(currentVersion: String): Result<UpdateInfo?> = runCatching {
        val connection = (URL(RELEASES_API_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            useCaches = false
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "HKAutoBook-Android")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val latest = parseLatestRelease(body) ?: return@runCatching null
            if (compareVersions(latest.versionName, currentVersion) > 0) latest else null
        } finally {
            connection.disconnect()
        }
    }

    fun isValidApkHeader(header: ByteArray, length: Int): Boolean {
        // APK 本質為 ZIP 檔案，開頭必須為 'P' 'K' 0x03 0x04
        return length >= 4 &&
            header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()
    }

    fun cleanupDownloadedApks(context: Context) {
        runCatching {
            File(context.cacheDir, UPDATES_DIR).deleteRecursively()
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun openUnknownSourcesSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Int) -> Unit
    ): Result<File> = runCatching {
        val updatesDir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
        val targetFile = File(updatesDir, UPDATE_APK_NAME)
        val tempFile = File(updatesDir, "$UPDATE_APK_NAME.part")
        if (tempFile.exists()) tempFile.delete()

        val connection = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 60_000
            useCaches = false
            setRequestProperty("User-Agent", "HKAutoBook-Android")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("下載失敗 (HTTP $code)")
            }
            val totalBytes = connection.contentLengthLong
            var downloadedBytes = 0L
            var lastReported = -1

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0L) {
                            val percent = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (percent != lastReported) {
                                lastReported = percent
                                onProgress(percent)
                            }
                        }
                    }
                    output.flush()
                }
            }

            val header = ByteArray(4)
            val headerLen = FileInputStream(tempFile).use { it.read(header) }
            if (!isValidApkHeader(header, headerLen)) {
                tempFile.delete()
                throw IllegalStateException("下載檔案格式無效，並非有效 APK")
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(100)
            targetFile
        } catch (err: Throwable) {
            tempFile.delete()
            throw err
        } finally {
            connection.disconnect()
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun shouldNotifyForTag(updateTag: String?, lastNotifiedTag: String?): Boolean {
        val cleanTag = updateTag?.trim().orEmpty()
        if (cleanTag.isBlank()) return false
        return !cleanTag.equals(lastNotifiedTag?.trim(), ignoreCase = true)
    }

    fun scheduleBackgroundUpdateCheck(context: Context, enabled: Boolean) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, UpdateCheckReceiver::class.java).apply {
            action = UpdateCheckReceiver.ACTION_CHECK_APP_UPDATE
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_BG_UPDATE_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        if (!enabled) return

        val triggerAt = SystemClock.elapsedRealtime() + BACKGROUND_CHECK_INTERVAL_MS
        alarmManager.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME,
            triggerAt,
            BACKGROUND_CHECK_INTERVAL_MS,
            pendingIntent
        )
    }

    fun showUpdateAvailableNotification(context: Context, update: UpdateInfo): Boolean {
        if (!PermissionUtils.isPostNotificationsGranted(context)) return false
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false

        if (manager.getNotificationChannel(UPDATE_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                UPDATE_CHANNEL_ID,
                context.getString(R.string.update_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.update_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_UPDATE
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_UPDATE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bookkeeping)
            .setContentTitle("發現新版本 ${update.tagName}")
            .setContentText("點此開啟「自動記帳Assistant」直接下載更新，保留所有資料")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            manager.notify(UPDATE_NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    private fun extractTopLevelString(jsonObj: String, key: String): String? {
        // 僅掃描最外層（depth == 1）避免誤抓 nested author/assets 內的 html_url
        var depth = 0
        var inString = false
        var escape = false
        var i = 0
        val keyToken = "\"$key\""
        while (i < jsonObj.length) {
            val ch = jsonObj[i]
            if (inString) {
                if (escape) {
                    escape = false
                } else if (ch == '\\') {
                    escape = true
                } else if (ch == '"') {
                    inString = false
                }
                i++
                continue
            }
            when (ch) {
                '{', '[' -> depth++
                '}', ']' -> depth--
                '"' -> {
                    if (depth == 1 && jsonObj.startsWith(keyToken, i)) {
                        var j = i + keyToken.length
                        while (j < jsonObj.length && jsonObj[j].isWhitespace()) j++
                        if (j < jsonObj.length && jsonObj[j] == ':') {
                            j++
                            while (j < jsonObj.length && jsonObj[j].isWhitespace()) j++
                            if (j < jsonObj.length && jsonObj[j] == '"') {
                                val start = j + 1
                                var k = start
                                var valEsc = false
                                val sb = StringBuilder()
                                while (k < jsonObj.length) {
                                    val c = jsonObj[k]
                                    if (valEsc) {
                                        sb.append(c)
                                        valEsc = false
                                    } else if (c == '\\') {
                                        valEsc = true
                                    } else if (c == '"') {
                                        return sb.toString()
                                    } else {
                                        sb.append(c)
                                    }
                                    k++
                                }
                            }
                        }
                    }
                    inString = true
                }
            }
            i++
        }
        return null
    }

    private fun splitTopLevelJsonObjects(jsonArray: String): List<String> {
        val result = mutableListOf<String>()
        var depth = 0
        var inString = false
        var escape = false
        var objStart = -1

        for (i in jsonArray.indices) {
            val ch = jsonArray[i]
            if (inString) {
                if (escape) {
                    escape = false
                } else if (ch == '\\') {
                    escape = true
                } else if (ch == '"') {
                    inString = false
                }
                continue
            }
            when (ch) {
                '"' -> inString = true
                '{' -> {
                    if (depth == 0) objStart = i
                    depth++
                }
                '}' -> {
                    depth--
                    if (depth == 0 && objStart >= 0) {
                        result.add(jsonArray.substring(objStart, i + 1))
                        objStart = -1
                    }
                }
            }
        }
        return result
    }
}
