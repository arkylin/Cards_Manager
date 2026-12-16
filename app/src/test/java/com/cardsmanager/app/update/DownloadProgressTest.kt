package com.cardsmanager.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadProgressTest {

    @Test
    fun fractionAndDetailFollowBytes() {
        val progress = DownloadProgress(9_700_000L, 28_600_000L, 1_200_000L)
        assertEquals(33, progress.percent)
        assertEquals("33% · 1.1 MB/s", progress.headline)
        assertEquals("9.3 MB / 27.3 MB · 剩余 16 秒", progress.detail)
    }

    @Test
    fun unknownLengthShowsOnlyDownloadedBytes() {
        // 代理不返回 Content-Length 时没有总量可比，只能显示已收多少
        val progress = DownloadProgress(2_000_000L, -1L, 0L)
        assertEquals(false, progress.hasTotal)
        assertEquals(0f, progress.fraction)
        assertNull(progress.remainingSeconds)
        assertEquals("1.9 MB", progress.headline)
        assertEquals("1.9 MB", progress.detail)
    }

    @Test
    fun overrunStaysAtFull() {
        val progress = DownloadProgress(2_000L, 1_000L, 500L)
        assertEquals(1f, progress.fraction)
        assertEquals(0L, progress.remainingBytes)
    }

    @Test
    fun speedIsSmoothedOverTheWindow() {
        var now = 0L
        val sampler = SpeedSampler(windowMillis = 1_000L, clock = { now })
        assertEquals(0L, sampler.sample(0L))

        // 窗口没到就沿用上一次读数，避免屏幕上数字乱跳
        now = 500L
        assertEquals(0L, sampler.sample(500_000L))

        now = 1_000L
        assertEquals(1_000_000L, sampler.sample(1_000_000L))

        // 第二段更快：新样本只占三分之一权重
        now = 2_000L
        assertEquals(1_333_333L, sampler.sample(3_000_000L))
    }

    @Test
    fun bytesAreRoundedForDisplay() {
        assertEquals("512 B", formatBytes(512L))
        assertEquals("1 KB", formatBytes(1024L))
        assertEquals("1.0 MB", formatBytes(1024L * 1024L))
        assertEquals("1.0 GB", formatBytes(1024L * 1024L * 1024L))
        assertEquals("1.2 MB/s", formatSpeed(1_258_291L))
        assertEquals("", formatSpeed(0L))
    }

    @Test
    fun durationsReadLikeChinese() {
        assertEquals("即将完成", formatDuration(0L))
        assertEquals("45 秒", formatDuration(45L))
        assertEquals("1 分 30 秒", formatDuration(90L))
        assertEquals("1 小时 1 分", formatDuration(3_700L))
    }
}
