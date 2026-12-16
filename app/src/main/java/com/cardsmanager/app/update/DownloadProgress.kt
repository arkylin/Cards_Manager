package com.cardsmanager.app.update

import java.util.Locale

/**
 * 一次下载的即时快照。速度由 [SpeedSampler] 平滑过，进度条和数字才不会随 64KB 的读块乱跳。
 */
data class DownloadProgress(
    val bytesRead: Long,
    val totalBytes: Long,
    val bytesPerSecond: Long
) {
    val hasTotal: Boolean get() = totalBytes > 0L

    val fraction: Float
        get() = if (hasTotal) {
            (bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val percent: Int get() = (fraction * 100f).toInt()

    val remainingBytes: Long get() = (totalBytes - bytesRead).coerceAtLeast(0L)

    /** 剩余秒数；总长度或速度未知时给 null，界面就不显示这一段。 */
    val remainingSeconds: Long?
        get() {
            if (!hasTotal || bytesPerSecond <= 0L) return null
            return (remainingBytes + bytesPerSecond - 1) / bytesPerSecond
        }

    /** 第一行：进度百分比（长度未知时给已下载量）+ 速度。 */
    val headline: String
        get() {
            val prefix = if (hasTotal) "$percent%" else formatBytes(bytesRead)
            val speed = formatSpeed(bytesPerSecond)
            return if (speed.isEmpty()) prefix else "$prefix · $speed"
        }

    /** 第二行：已下载 / 总量 + 预计剩余时间。 */
    val detail: String
        get() = buildString {
            append(formatBytes(bytesRead))
            if (hasTotal) {
                append(" / ")
                append(formatBytes(totalBytes))
            }
            remainingSeconds?.let {
                append(" · 剩余 ")
                append(formatDuration(it))
            }
        }
}

/**
 * 下载速度采样。只在窗口边界上更新读数，并对相邻两次做指数平滑：
 * 一个 57MB 的包按 64KB 读块会回调近九百次，逐次显示原始速度只会让数字闪烁。
 */
internal class SpeedSampler(
    private val windowMillis: Long = WINDOW_MILLIS,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000L }
) {
    private var lastAtMillis: Long? = null
    private var lastBytes = 0L
    private var speed = 0L

    fun sample(bytesRead: Long): Long {
        val now = clock()
        val last = lastAtMillis
        if (last == null) {
            lastAtMillis = now
            lastBytes = bytesRead
            return 0L
        }
        val elapsed = now - last
        if (elapsed < windowMillis) return speed
        val instant = if (elapsed > 0L) (bytesRead - lastBytes) * 1000L / elapsed else 0L
        speed = if (speed <= 0L) instant else (speed * 2 + instant) / 3
        lastAtMillis = now
        lastBytes = bytesRead
        return speed
    }

    private companion object {
        const val WINDOW_MILLIS = 700L
    }
}

private const val KILOBYTE = 1024L
private const val MEGABYTE = KILOBYTE * 1024L
private const val GIGABYTE = MEGABYTE * 1024L

internal fun formatBytes(bytes: Long): String = when {
    bytes >= GIGABYTE -> "%.1f GB".format(Locale.US, bytes / GIGABYTE.toDouble())
    bytes >= MEGABYTE -> "%.1f MB".format(Locale.US, bytes / MEGABYTE.toDouble())
    bytes >= KILOBYTE -> "%.0f KB".format(Locale.US, bytes / KILOBYTE.toDouble())
    else -> "$bytes B"
}

/** 速度未知时给空串，调用方据此决定要不要画这一段，避免出现 "0 B/s"。 */
internal fun formatSpeed(bytesPerSecond: Long): String =
    if (bytesPerSecond <= 0L) "" else "${formatBytes(bytesPerSecond)}/s"

internal fun formatDuration(seconds: Long): String = when {
    seconds <= 0L -> "即将完成"
    seconds < 60L -> "$seconds 秒"
    seconds < 3600L -> "${seconds / 60} 分 ${seconds % 60} 秒"
    else -> "${seconds / 3600} 小时 ${seconds % 3600 / 60} 分"
}
