package com.example.hkautobook.util

import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val tagName: String,
    val versionName: String,
    val releaseUrl: String,
    val apkDownloadUrl: String? = null
)

/**
 * 透過公開 GitHub Releases API 檢查新版本（支援 prerelease 如 v1.0.9-debug）。
 * 以純 Kotlin 實作 JSON 解析，確保可在 JVM 單元測試環境直接驗證。
 */
object AppUpdateChecker {

    const val RELEASES_API_URL =
        "https://api.github.com/repos/ckahonam/HKAutoBook/releases?per_page=10"
    const val RELEASES_PAGE_URL =
        "https://github.com/ckahonam/HKAutoBook/releases"
    const val CHECK_INTERVAL_MS: Long = 24L * 60L * 60L * 1000L // 每日最多自動檢查一次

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
