package com.cardsmanager.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * 下载 APK 并交给系统安装器。文件放在 cacheDir 下，通过 FileProvider 授权读取。
 */
class ApkInstaller(private val context: Context) {

    suspend fun download(
        url: String,
        fileName: String,
        onProgress: (DownloadProgress) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        val target = File(context.cacheDir, fileName)
        if (target.exists()) target.delete()
        // 旧版本的安装包会一直留在 cache 里，每次更新 57MB，下载前顺手清掉
        pruneOtherApks(keep = target)
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "CardsManager-Updater")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("下载失败：服务器返回 $code")
            val total = connection.contentLengthLong
            val speed = SpeedSampler()
            var written = 0L
            var emittedAt = System.nanoTime()
            onProgress(DownloadProgress(0L, total, 0L))
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        written += read
                        // 按 64KB 逐块回调一秒能到几十次，节流到 8 次/秒足够让进度条走得平滑
                        val now = System.nanoTime()
                        if ((now - emittedAt) / 1_000_000L >= PROGRESS_INTERVAL_MILLIS) {
                            emittedAt = now
                            onProgress(DownloadProgress(written, total, speed.sample(written)))
                        }
                    }
                    output.flush()
                }
            }
            try {
                verifyDownload(written, total)
            } catch (error: IllegalStateException) {
                // 半截 APK 交给安装器只会得到“解析失败”，直接删掉并要求重下
                target.delete()
                throw error
            }
            onProgress(DownloadProgress(written, maxOf(total, written), speed.sample(written)))
            target
        } finally {
            connection.disconnect()
        }
    }

    /**
     * 已经下载完、只是用户在系统安装器上取消掉的包。重试更新时直接复用它拉起安装，
     * 不必再等一次几十兆的下载。半截文件不会被 verifyDownload 留下，这里只兜底空文件。
     */
    fun existingDownload(fileName: String): File? =
        File(context.cacheDir, fileName).takeIf { isReusableDownload(it) }

    fun canInstallPackages(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun install(apk: File): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    /** 缓存里现存的更新包，最近的排前面。设置页据此告诉用户还占着多少空间。 */
    fun cachedDownloads(): List<File> =
        context.cacheDir?.listFiles()
            ?.filter(::isDownloadPackage)
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()

    /** 清掉所有更新包。新版装好后由 [UpdateCleanupReceiver] 调用，也可以手动触发。 */
    fun purgeDownloads() {
        cachedDownloads().forEach { runCatching { it.delete() } }
    }

    private fun pruneOtherApks(keep: File) {
        cachedDownloads().filter { it != keep }.forEach { runCatching { it.delete() } }
    }

    private fun isDownloadPackage(file: File): Boolean =
        file.isFile && file.name.startsWith(APK_PREFIX) && file.name.endsWith(APK_SUFFIX)

    companion object {
        private const val APK_PREFIX = "CardsManager-"
        private const val APK_SUFFIX = ".apk"

        /** 进度回调最多这么密：再快也只是让 Compose 重复重组，看不见差别。 */
        private const val PROGRESS_INTERVAL_MILLIS = 120L

        /** 一份完整安装包至少几十兆；小于 1MB 的文件只可能是残留，不能拿去安装。 */
        private const val MIN_APK_BYTES = 1L * 1024 * 1024

        /**
         * 校验下载结果。第三方加速代理偶尔会提前断开，contentLength 写了 57MB
         * 却只给 51MB；这种包交给安装器只会报解析失败。
         */
        /**
         * 缓存里那份包能不能直接拿去安装：必须是文件，且大到一只完整 APK 的地步。
         * 半截下载在 verifyDownload 失败时已被删除，这里主要挡空文件和别的残留。
         */
        internal fun isReusableDownload(file: File?): Boolean =
            file != null && file.isFile && file.length() > MIN_APK_BYTES

        internal fun verifyDownload(written: Long, total: Long) {
            if (written <= 0L) throw IllegalStateException("下载到的文件为空")
            if (total > 0L && written != total) {
                throw IllegalStateException("下载不完整（$written/$total 字节），请重试或更换更新源")
            }
        }
    }
}
