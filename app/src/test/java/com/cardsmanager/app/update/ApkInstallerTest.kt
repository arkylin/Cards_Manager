package com.cardsmanager.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
