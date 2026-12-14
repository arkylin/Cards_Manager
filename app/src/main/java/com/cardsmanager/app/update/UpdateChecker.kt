package com.cardsmanager.app.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val notes: String,
    val downloadUrl: String,
    val sizeBytes: Long
) {
    val sizeLabel: String
        get() = when {
            sizeBytes <= 0L -> ""
            sizeBytes >= 1024L * 1024L -> "%.1f MB".format(sizeBytes / 1024f / 1024f)
            else -> "%d KB".format(sizeBytes / 1024)
        }
}

/**
 * 通过 GitHub Release 接口检测新版本。只用 JDK 自带的 HttpURLConnection，
 * 不引入额外网络库。
 */
class UpdateChecker(private val repo: String = DEFAULT_REPO) {

    fun releaseApiUrl(source: UpdateSource, customUrl: String): String = when (source) {
        UpdateSource.GITHUB -> "https://api.github.com/repos/$repo/releases/latest"
        UpdateSource.GH_PROXY -> "${GH_PROXY_PREFIX}https://api.github.com/repos/$repo/releases/latest"
        UpdateSource.CUSTOM -> customUrl.trim()
    }

    fun downloadUrl(source: UpdateSource, assetUrl: String): String = when (source) {
        // parseRelease 已经按更新源生成过下载地址，这里再叠一层前缀会让代理去请求
        // gh-proxy.com/gh-proxy.com/... 并返回 404，所以先判断是否已经加过。
        UpdateSource.GH_PROXY -> when {
            assetUrl.startsWith(GH_PROXY_PREFIX) -> assetUrl
            assetUrl.startsWith("http") -> "$GH_PROXY_PREFIX$assetUrl"
            else -> assetUrl
        }
        else -> assetUrl
    }

    /**
     * 发布页地址：OTA 拿不到最新版本时可以一键去浏览器手动下载。
     * gh-proxy 源下同样加上代理前缀，国内网络才打得开。
     */
    fun releasePageUrl(source: UpdateSource): String {
        val page = "https://github.com/$repo/releases/latest"
        return if (source == UpdateSource.GH_PROXY) "$GH_PROXY_PREFIX$page" else page
    }

    /**
     * 返回 null 表示已是最新版本；抛异常表示检测失败（网络或数据格式问题）。
     */
    suspend fun check(
        source: UpdateSource,
        customUrl: String,
        currentVersionCode: Int
    ): UpdateInfo? = withContext(Dispatchers.IO) {
        val apiUrl = releaseApiUrl(source, customUrl)
        if (apiUrl.isBlank()) throw IllegalArgumentException("请先填写更新地址")
        val body = request(apiUrl)
        val info = parseRelease(body, source) ?: return@withContext null
        if (info.versionCode > currentVersionCode) info else null
    }

    fun parseRelease(body: String, source: UpdateSource): UpdateInfo? {
        val json = JSONObject(body)
        if (json.optBoolean("draft") || json.optBoolean("prerelease")) return null
        val tag = json.optString("tag_name").ifBlank {
            json.optString("name")
        }.trim()
        val versionName = tag.removePrefix("v").removePrefix("V")
        val versionCode = versionCodeOf(versionName) ?: return null

        val assets = json.optJSONArray("assets")
        var apkUrl: String? = null
        var size = 0L
        if (assets != null) {
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                val url = asset.optString("browser_download_url")
                if (url.isBlank()) continue
                apkUrl = url
                size = asset.optLong("size")
                break
            }
        }
        val url = apkUrl ?: return null
        return UpdateInfo(
            versionName = versionName,
            versionCode = versionCode,
            notes = json.optString("body").trim(),
            downloadUrl = downloadUrl(source, url),
            sizeBytes = size
        )
    }

    private fun request(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException(friendlyError(code))
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun friendlyError(code: Int): String = when (code) {
        403, 429 -> "GitHub 接口限制了访问频率，请换用 gh-proxy 加速"
        404 -> "没有找到发布信息，请确认更新源或自定义地址"
        in 500..599 -> "服务器暂时不可用（$code），稍后再试"
        else -> "服务器返回 $code"
    }

    companion object {
        const val DEFAULT_REPO = "arkylin/Cards_Manager"
        private const val GH_PROXY_PREFIX = "https://gh-proxy.com/"
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val USER_AGENT = "CardsManager-Updater"

        private val VERSION_PATTERN = Regex("""^(\d+)\.(\d+)\.(\d+)$""")

        /**
         * 与构建脚本一致的版本号换算：MAJOR*100000 + MINOR*1000 + PATCH*10。
         */
        fun versionCodeOf(version: String): Int? {
            val match = VERSION_PATTERN.find(version.trim()) ?: return null
            val (major, minor, patch) = match.destructured
            val minorValue = minor.toIntOrNull() ?: return null
            val patchValue = patch.toIntOrNull() ?: return null
            if (minorValue > 99 || patchValue > 99) return null
            val majorValue = major.toIntOrNull() ?: return null
            if (majorValue > 2100) return null
            return majorValue * 100_000 + minorValue * 1_000 + patchValue * 10
        }
    }
}
