package com.cardsmanager.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ApkInstallerTest {

    @Test
    fun completeDownloadPasses() {
        ApkInstaller.verifyDownload(57_044_332L, 57_044_332L)
    }

    @Test
    fun truncatedDownloadIsRejected() {
        // gh-proxy 实测会把 57MB 的包截成 51MB，这种包交给安装器只会解析失败
        val error = assertThrows(IllegalStateException::class.java) {
            ApkInstaller.verifyDownload(51_097_172L, 57_044_332L)
        }
        assertTrue(error.message.orEmpty().contains("不完整"))
    }

    @Test
    fun emptyDownloadIsRejected() {
        assertThrows(IllegalStateException::class.java) { ApkInstaller.verifyDownload(0L, 0L) }
    }

    @Test
    fun unknownContentLengthAcceptsWrittenBytes() {
        // 代理不返回 Content-Length 时无从比较，只能接受已落盘的字节
        ApkInstaller.verifyDownload(1024L, -1L)
        ApkInstaller.verifyDownload(1024L, 0L)
    }

    @Test
    fun overshootIsRejectedToo() {
        val error = assertThrows(IllegalStateException::class.java) {
            ApkInstaller.verifyDownload(2000L, 1000L)
        }
        assertEquals("下载不完整（2000/1000 字节），请重试或更换更新源", error.message)
    }

    /**
     * 上次下完、只是取消了系统安装：复用它直接拉安装器，不再重下几十兆。
     * 这里守住「什么才算可复用的包」——空文件、半截文件、目录都不能当安装包。
     */
    @Test
    fun onlyCompleteLookingDownloadsAreReusable() {
        val dir = Files.createTempDirectory("apk-cache").toFile()
        try {
            val complete = File(dir, "CardsManager-1.7.99.apk")
                .apply { writeBytes(ByteArray(2 * 1024 * 1024)) }
            assertTrue(ApkInstaller.isReusableDownload(complete))

            val truncated = File(dir, "CardsManager-1.7.99.part").apply { writeBytes(ByteArray(1024)) }
            assertTrue(!ApkInstaller.isReusableDownload(truncated))

            val empty = File(dir, "CardsManager-empty.apk").apply { createNewFile() }
            assertTrue(!ApkInstaller.isReusableDownload(empty))

            val missing = File(dir, "CardsManager-missing.apk")
            assertTrue(!ApkInstaller.isReusableDownload(missing))

            assertTrue(!ApkInstaller.isReusableDownload(dir))
            assertTrue(!ApkInstaller.isReusableDownload(null))
        } finally {
            dir.deleteRecursively()
        }
    }
}
