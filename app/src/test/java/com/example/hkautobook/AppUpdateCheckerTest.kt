package com.example.hkautobook

import com.example.hkautobook.util.AppUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun `normalizeVersion strips v prefix and prerelease suffix`() {
        assertEquals("1.0.9", AppUpdateChecker.normalizeVersion("v1.0.9-debug"))
        assertEquals("1.2.0", AppUpdateChecker.normalizeVersion("V1.2.0"))
        assertEquals("2.0.1", AppUpdateChecker.normalizeVersion("2.0.1+build4"))
    }

    @Test
    fun `compareVersions orders semantic versions numerically`() {
        assertTrue(AppUpdateChecker.compareVersions("1.0.10", "1.0.9") > 0)
        assertTrue(AppUpdateChecker.compareVersions("1.1.0", "1.0.9") > 0)
        assertEquals(0, AppUpdateChecker.compareVersions("v1.0.9-debug", "1.0.9"))
        assertTrue(AppUpdateChecker.compareVersions("1.0.8", "1.0.9") < 0)
    }

    @Test
    fun `parseLatestRelease handles prerelease, skips drafts, and ignores nested html_url`() {
        val sampleJson = """
            [
              {
                "html_url": "https://github.com/ckahonam/HKAutoBook/releases/tag/v1.0.10-debug",
                "tag_name": "v1.0.10-debug",
                "draft": true,
                "prerelease": true,
                "author": { "html_url": "https://github.com/ckahonam" }
              },
              {
                "html_url": "https://github.com/ckahonam/HKAutoBook/releases/tag/v1.0.8-debug",
                "tag_name": "v1.0.8-debug",
                "draft": false,
                "prerelease": true,
                "author": { "html_url": "https://github.com/ckahonam" },
                "assets": [
                  { "browser_download_url": "https://github.com/ckahonam/HKAutoBook/releases/download/v1.0.8-debug/app-debug.apk" }
                ]
              },
              {
                "html_url": "https://github.com/ckahonam/HKAutoBook/releases/tag/v1.0.9-debug",
                "tag_name": "v1.0.9-debug",
                "draft": false,
                "prerelease": true,
                "author": { "html_url": "https://github.com/ckahonam" },
                "assets": [
                  { "browser_download_url": "https://github.com/ckahonam/HKAutoBook/releases/download/v1.0.9-debug/app-debug.apk" }
                ]
              }
            ]
        """.trimIndent()

        val latest = AppUpdateChecker.parseLatestRelease(sampleJson)
        assertNotNull(latest)
        assertEquals("v1.0.9-debug", latest!!.tagName)
        assertEquals("1.0.9", latest.versionName)
        assertEquals("https://github.com/ckahonam/HKAutoBook/releases/tag/v1.0.9-debug", latest.releaseUrl)
        assertEquals(
            "https://github.com/ckahonam/HKAutoBook/releases/download/v1.0.9-debug/app-debug.apk",
            latest.apkDownloadUrl
        )
    }

    @Test
    fun `isValidApkHeader accepts ZIP magic bytes and rejects HTML or truncated data`() {
        val validApk = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
        val htmlBytes = "<htm".toByteArray(Charsets.UTF_8)
        val shortBytes = byteArrayOf(0x50, 0x4B)

        assertTrue(AppUpdateChecker.isValidApkHeader(validApk, validApk.size))
        assertFalse(AppUpdateChecker.isValidApkHeader(htmlBytes, htmlBytes.size))
        assertFalse(AppUpdateChecker.isValidApkHeader(shortBytes, shortBytes.size))
        assertFalse(AppUpdateChecker.isValidApkHeader(ByteArray(0), 0))
    }

    @Test
    fun `shouldNotifyForTag notifies once per unique non-blank release tag`() {
        assertTrue(AppUpdateChecker.shouldNotifyForTag("v1.0.12-debug", null))
        assertTrue(AppUpdateChecker.shouldNotifyForTag("v1.0.12-debug", "v1.0.11-debug"))
        assertFalse(AppUpdateChecker.shouldNotifyForTag("v1.0.12-debug", "v1.0.12-debug"))
        assertFalse(AppUpdateChecker.shouldNotifyForTag("v1.0.12-debug", "V1.0.12-DEBUG"))
        assertFalse(AppUpdateChecker.shouldNotifyForTag("", "v1.0.11-debug"))
        assertFalse(AppUpdateChecker.shouldNotifyForTag(null, null))
    }
}
