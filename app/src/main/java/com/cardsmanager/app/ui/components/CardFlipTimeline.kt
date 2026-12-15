package com.cardsmanager.app.ui.components

import kotlin.math.abs
import kotlin.math.roundToInt

/** 翻面时间轴上的一个关键帧：在 [timeMs] 时刻卡片转到 [angle] 度。 */
data class FlipKey(val angle: Float, val timeMs: Int)

/** 卡片转到 90° 时正好侧立、薄得看不见；停顿放在它前面一点点，留一条可见的薄边。 */
private const val EDGE_ON = 90f
private const val HOLD_OFFSET = 6f

/** 完整翻一次 180° 的总时长。比上一版 340ms 慢一档，手上有「捏着翻」的余量。 */
const val FULL_FLIP_MS = 640

/** 在侧立前那一顿的时长。 */
const val PAUSE_MS = 130

private const val MIN_FLIP_MS = 140

/**
 * 翻面的时间轴：先加速转到接近侧立、停一瞬（像手指捏住卡片顿一下），再翻过去。
 *
 * 停顿处用两个角度相同的关键帧表达——Compose 的 keyframes 在两点之间插值，
 * 值相同则这一段时间角度不变，看起来就是卡片被捏住停了一下。
 */
fun flipTimeline(from: Float, to: Float): List<FlipKey> {
    val start = from.coerceIn(0f, 180f)
    val end = to.coerceIn(0f, 180f)
    val span = abs(end - start)
    // 几乎没动：给一个最短的有效时长，避免 durationMillis = 0
    if (span < 1f) return listOf(FlipKey(start, 0), FlipKey(end, 1))

    val total = (FULL_FLIP_MS * (span / 180f)).roundToInt().coerceAtLeast(MIN_FLIP_MS)
    val forward = end > start
    // 停顿点：往哪边翻就停在那边一点点之前，薄边仍然朝着镜头
    val hold = if (forward) EDGE_ON - HOLD_OFFSET else EDGE_ON + HOLD_OFFSET
    val crossesEdge = (start < EDGE_ON) != (end < EDGE_ON)
    if (!crossesEdge) {
        // 同一侧内的调整（例如拖到一半松手回弹）：不插停顿，一口气转过去
        return listOf(FlipKey(start, 0), FlipKey(end, total))
    }

    val turnMs = (total - PAUSE_MS).coerceAtLeast(MIN_FLIP_MS)
    // 两段按角度占比分时间，短的那段自然更快
    val holdAt = (turnMs * (abs(hold - start) / span)).roundToInt().coerceIn(1, turnMs - 1)
    return listOf(
        FlipKey(start, 0),
        FlipKey(hold, holdAt),
        FlipKey(hold, holdAt + PAUSE_MS),
        FlipKey(end, turnMs + PAUSE_MS)
    )
}
