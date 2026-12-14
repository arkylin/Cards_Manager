package com.cardsmanager.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    private val checker = UpdateChecker("arkylin/Cards_Manager")

    @Test
    fun versionCodeMatchesBuildFormula() {
        assertEquals(100000, UpdateChecker.versionCodeOf("1.0.0"))
        assertEquals(100010, UpdateChecker.versionCodeOf("1.0.1"))
        assertEquals(101000, UpdateChecker.versionCodeOf("1.1.0"))
        assertEquals(105070, UpdateChecker.versionCodeOf("1.5.7"))
        assertEquals(106010, UpdateChecker.versionCodeOf("1.6.1"))
    }

    @Test
    fun invalidVersionsAreRejected() {
        assertNull(UpdateChecker.versionCodeOf(""))
        assertNull(UpdateChecker.versionCodeOf("v1.6.1"))
        assertNull(UpdateChecker.versionCodeOf("1.6"))
        assertNull(UpdateChecker.versionCodeOf("1.100.0"))
        assertNull(UpdateChecker.versionCodeOf("1.6.100"))
        assertNull(UpdateChecker.versionCodeOf("beta"))
    }

    @Test
    fun releaseJsonIsParsed() {
        val body = """
            {
              "tag_name": "v1.7.0",
              "draft": false,
              "prerelease": false,
              "body": "修复若干问题",
              "assets": [
                {"name": "SHA256SUMS.txt", "browser_download_url": "https://github.com/a/b/releases/download/v1.7.0/SHA256SUMS.txt", "size": 97},
                {"name": "CardsManager-1.7.0-release.apk", "browser_download_url": "https://github.com/a/b/releases/download/v1.7.0/app.apk", "size": 56945380}
              ]
            }
        """.trimIndent()

        val info = checker.parseRelease(body, UpdateSource.GITHUB)

        assertNotNull(info)
        assertEquals("1.7.0", info!!.versionName)
        assertEquals(107000, info.versionCode)
        assertEquals("修复若干问题", info.notes)
        assertTrue(info.downloadUrl.endsWith("app.apk"))
        assertEquals(56945380L, info.sizeBytes)
        assertEquals("54.3 MB", info.sizeLabel)
    }

    @Test
    fun draftAndPrereleaseAreSkipped() {
        val draft = """{"tag_name":"v1.7.0","draft":true,"assets":[]}"""
        val pre = """{"tag_name":"v1.7.0","prerelease":true,"assets":[]}"""
        assertNull(checker.parseRelease(draft, UpdateSource.GITHUB))
        assertNull(checker.parseRelease(pre, UpdateSource.GITHUB))
    }

    @Test
    fun releaseWithoutApkIsIgnored() {
        val body = """{"tag_name":"v1.7.0","assets":[{"name":"notes.txt","browser_download_url":"https://x/y.txt"}]}"""
        assertNull(checker.parseRelease(body, UpdateSource.GITHUB))
    }

    @Test
    fun sourceUrlsAreBuiltPerSource() {
        assertEquals(
            "https://api.github.com/repos/arkylin/Cards_Manager/releases/latest",
            checker.releaseApiUrl(UpdateSource.GITHUB, "")
        )
        assertEquals(
            "https://gh-proxy.com/https://api.github.com/repos/arkylin/Cards_Manager/releases/latest",
            checker.releaseApiUrl(UpdateSource.GH_PROXY, "")
        )
        assertEquals(
            "https://self.example/latest.json",
            checker.releaseApiUrl(UpdateSource.CUSTOM, "  https://self.example/latest.json  ")
        )
    }

    @Test
    fun downloadUrlFollowsSource() {
        val asset = "https://github.com/a/b/releases/download/v1.7.0/app.apk"
        assertEquals(asset, checker.downloadUrl(UpdateSource.GITHUB, asset))
        assertEquals("https://gh-proxy.com/$asset", checker.downloadUrl(UpdateSource.GH_PROXY, asset))
        assertEquals(asset, checker.downloadUrl(UpdateSource.CUSTOM, asset))
    }

    @Test
    fun ghProxyUrlIsNotPrefixedTwice() {
        val asset = "https://github.com/a/b/releases/download/v1.7.0/app.apk"
        val proxied = "https://gh-proxy.com/$asset"
        // 已经带前缀的地址原样返回，避免代理请求自己导致 404
        assertEquals(proxied, checker.downloadUrl(UpdateSource.GH_PROXY, proxied))
    }

    @Test
    fun parsedDownloadUrlCanBeUsedDirectly() {
        val body = """
            {
              "tag_name": "v1.7.3",
              "assets": [
                {"name": "CardsManager-1.7.3-release.apk", "browser_download_url": "https://github.com/a/b/releases/download/v1.7.3/CardsManager-1.7.3-release.apk", "size": 57044332}
              ]
            }
        """.trimIndent()
        val info = checker.parseRelease(body, UpdateSource.GH_PROXY)
        assertNotNull(info)
        val expected =
            "https://gh-proxy.com/https://github.com/a/b/releases/download/v1.7.3/CardsManager-1.7.3-release.apk"
        assertEquals(expected, info!!.downloadUrl)
        // 下载时直接用 info.downloadUrl，再经过一次计算也不能变
        assertEquals(expected, checker.downloadUrl(UpdateSource.GH_PROXY, info.downloadUrl))
        assertEquals(1, Regex("gh-proxy\\.com").findAll(expected).count())
    }

    @Test
    fun releasePageFollowsSource() {
        // OTA 取不到版本时用这个地址去浏览器手动下载
        assertEquals(
            "https://github.com/arkylin/Cards_Manager/releases/latest",
            checker.releasePageUrl(UpdateSource.GITHUB)
        )
        assertEquals(
            "https://gh-proxy.com/https://github.com/arkylin/Cards_Manager/releases/latest",
            checker.releasePageUrl(UpdateSource.GH_PROXY)
        )
        assertEquals(
            "https://github.com/arkylin/Cards_Manager/releases/latest",
            checker.releasePageUrl(UpdateSource.CUSTOM)
        )
    }

    @Test
    fun updateSourceDefaultsToGhProxy() {
        // 首次安装没有存过偏好，默认必须走国内能直连的 gh-proxy
        assertEquals(UpdateSource.GH_PROXY, UpdateSource.fromName(null))
        assertEquals(UpdateSource.GH_PROXY, UpdateSource.fromName("nonsense"))
        assertEquals(UpdateSource.GITHUB, UpdateSource.fromName("GITHUB"))
        assertEquals(UpdateSource.GH_PROXY, UpdateSource.fromName("GH_PROXY"))
        assertEquals(UpdateSource.CUSTOM, UpdateSource.fromName("CUSTOM"))
    }
}
