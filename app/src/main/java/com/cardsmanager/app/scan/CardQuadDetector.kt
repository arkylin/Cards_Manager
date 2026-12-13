package com.cardsmanager.app.scan

import com.cardsmanager.app.model.CropPoint
import com.cardsmanager.app.model.CropQuad
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class GrayImage(
    val width: Int,
    val height: Int,
    val pixels: ByteArray
)

data class DetectedCard(
    val quad: CropQuad,
    val confidence: Float
)

object CardQuadDetector {

    private const val MAX_EDGE = 640
    private const val MIN_AREA = 0.06f
    private const val MAX_AREA = 0.995f
    private const val MAX_ASPECT = 3.6f
    private const val MIN_SIDE = 0.04f
    private const val MIN_CONTRAST = 10f
    private const val MIN_EDGE_SUPPORT = 0.40f
    private const val MAX_ANGLE_DEVIATION = 38f
    private const val ACCEPT_CONFIDENCE = 0.45f
    private const val SAMPLE_DEPTH = 3f
    private const val SIDE_SAMPLES = 12

    // 边拟合：每条边取多少个采样点、峰值梯度的最低要求
    private const val FIT_SAMPLES = 20
    private const val EDGE_PEAK_GRADIENT = 22f

    fun detect(image: GrayImage): DetectedCard? = detect(image, null)

    internal fun detect(image: GrayImage, debug: ((String) -> Unit)?): DetectedCard? {
        if (image.width < 16 || image.height < 16) return null
        if (image.pixels.size < image.width * image.height) return null
        val prepared = prepare(image) ?: return null
        val width = prepared.width
        val height = prepared.height
        val lum = prepared.lum

        val histogram = IntArray(256)
        var sum = 0L
        var sumSquares = 0.0
        lum.forEach { value ->
            histogram[value]++
            sum += value
            sumSquares += value.toDouble() * value
        }
        val count = lum.size.toDouble()
        val mean = sum / count
        if (sumSquares / count - mean * mean < 16.0) return null

        val threshold = otsu(histogram, lum.size) ?: return null
        val gradient = sobel(lum, width, height)
        // 阈值阶梯取细一些：单靠 otsu 时，卡片被浅色桌面/背光包住会整块糊在一起，
        // 多试几档更容易切出卡片轮廓。
        val levels = intArrayOf(
            (threshold - 34).coerceIn(1, 254),
            (threshold - 22).coerceIn(1, 254),
            (threshold - 11).coerceIn(1, 254),
            threshold,
            (threshold + 11).coerceIn(1, 254),
            (threshold + 22).coerceIn(1, 254),
            (threshold + 34).coerceIn(1, 254)
        ).distinct()
        debug?.invoke(
            "prepared=${width}x$height variance=${sumSquares / count - mean * mean} " +
                "otsu=$threshold levels=${levels.joinToString()}"
        )

        val mask = ByteArray(width * height)
        val queue = IntArray(width * height)
        var best: DetectedCard? = null
        levels.forEach { level ->
            listOf(true, false).forEach { bright ->
                val candidate = scan(
                    lum = lum,
                    width = width,
                    height = height,
                    threshold = level,
                    bright = bright,
                    mask = mask,
                    queue = queue,
                    gradient = gradient,
                    debug = debug
                )
                if (candidate != null && (best == null || candidate.confidence > best!!.confidence)) {
                    best = candidate
                }
            }
        }
        return best?.takeIf { it.confidence >= ACCEPT_CONFIDENCE }
    }

    private class Prepared(val width: Int, val height: Int, val lum: IntArray)

    private fun prepare(image: GrayImage): Prepared? {
        val sourceWidth = image.width
        val sourceHeight = image.height
        val longest = max(sourceWidth, sourceHeight)
        if (longest <= MAX_EDGE) {
            val lum = IntArray(sourceWidth * sourceHeight) { index ->
                image.pixels[index].toInt() and 0xFF
            }
            return Prepared(sourceWidth, sourceHeight, blur(lum, sourceWidth, sourceHeight))
        }
        val ratio = MAX_EDGE.toFloat() / longest
        val targetWidth = max(16, (sourceWidth * ratio).roundToInt())
        val targetHeight = max(16, (sourceHeight * ratio).roundToInt())
        val lum = IntArray(targetWidth * targetHeight)
        for (y in 0 until targetHeight) {
            val sourceY = ((y + 0.5f) * sourceHeight / targetHeight).toInt()
                .coerceIn(0, sourceHeight - 1)
            for (x in 0 until targetWidth) {
                val sourceX = ((x + 0.5f) * sourceWidth / targetWidth).toInt()
                    .coerceIn(0, sourceWidth - 1)
                lum[y * targetWidth + x] =
                    image.pixels[sourceY * sourceWidth + sourceX].toInt() and 0xFF
            }
        }
        return Prepared(targetWidth, targetHeight, blur(lum, targetWidth, targetHeight))
    }

    private fun blur(source: IntArray, width: Int, height: Int): IntArray {
        val horizontal = IntArray(source.size)
        val vertical = IntArray(source.size)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val left = (x - 1).coerceAtLeast(0)
                val right = (x + 1).coerceAtMost(width - 1)
                horizontal[row + x] =
                    (source[row + left] + source[row + x] + source[row + right]) / 3
            }
        }
        for (y in 0 until height) {
            val above = (y - 1).coerceAtLeast(0)
            val below = (y + 1).coerceAtMost(height - 1)
            for (x in 0 until width) {
                vertical[y * width + x] =
                    (horizontal[above * width + x] +
                        horizontal[y * width + x] +
                        horizontal[below * width + x]) / 3
            }
        }
        return vertical
    }

    private fun otsu(histogram: IntArray, total: Int): Int? {
        var sum = 0.0
        for (value in 0..255) sum += value * histogram[value]
        var backgroundSum = 0.0
        var backgroundWeight = 0
        var best = -1.0
        var threshold = 0
        for (value in 0..255) {
            backgroundWeight += histogram[value]
            if (backgroundWeight == 0) continue
            val foregroundWeight = total - backgroundWeight
            if (foregroundWeight == 0) break
            backgroundSum += value * histogram[value]
            val backgroundMean = backgroundSum / backgroundWeight
            val foregroundMean = (sum - backgroundSum) / foregroundWeight
            val between = backgroundWeight.toDouble() * foregroundWeight *
                (backgroundMean - foregroundMean) * (backgroundMean - foregroundMean)
            if (between > best) {
                best = between
                threshold = value
            }
        }
        return if (best < 0.0) null else threshold
    }

    private fun sobel(lum: IntArray, width: Int, height: Int): IntArray {
        val out = IntArray(lum.size)
        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                val index = y * width + x
                val topLeft = lum[index - width - 1]
                val top = lum[index - width]
                val topRight = lum[index - width + 1]
                val left = lum[index - 1]
                val right = lum[index + 1]
                val bottomLeft = lum[index + width - 1]
                val bottom = lum[index + width]
                val bottomRight = lum[index + width + 1]
                val gx = (topRight + 2 * right + bottomRight) -
                    (topLeft + 2 * left + bottomLeft)
                val gy = (bottomLeft + 2 * bottom + bottomRight) -
                    (topLeft + 2 * top + topRight)
                out[index] = abs(gx) + abs(gy)
            }
        }
        return out
    }

    private class PixelCandidate(
        val sumMinX: Int,
        val sumMinY: Int,
        val sumMaxX: Int,
        val sumMaxY: Int,
        val diffMaxX: Int,
        val diffMaxY: Int,
        val diffMinX: Int,
        val diffMinY: Int
    )

    private fun scan(
        lum: IntArray,
        width: Int,
        height: Int,
        threshold: Int,
        bright: Boolean,
        mask: ByteArray,
        queue: IntArray,
        gradient: IntArray,
        debug: ((String) -> Unit)?
    ): DetectedCard? {
        val total = width * height
        for (index in 0 until total) {
            val value = lum[index]
            mask[index] = if (bright) {
                if (value > threshold) 1 else 0
            } else {
                if (value <= threshold) 1 else 0
            }
        }

        val minComponentArea = (total * 0.06f).toInt().coerceAtLeast(1)
        val maxComponentArea = (total * 0.985f).toInt()
        var best: DetectedCard? = null

        for (start in 0 until total) {
            if (mask[start].toInt() == 0) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            mask[start] = 0

            var area = 0
            var minX = width
            var maxX = -1
            var minY = height
            var maxY = -1
            var sumMin = Int.MAX_VALUE
            var sumMinX = 0
            var sumMinY = 0
            var sumMax = Int.MIN_VALUE
            var sumMaxX = 0
            var sumMaxY = 0
            var diffMin = Int.MAX_VALUE
            var diffMinX = 0
            var diffMinY = 0
            var diffMax = Int.MIN_VALUE
            var diffMaxX = 0
            var diffMaxY = 0

            while (head < tail) {
                val index = queue[head++]
                val x = index % width
                val y = index / width
                area++
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y

                val sum = x + y
                if (sum < sumMin) {
                    sumMin = sum
                    sumMinX = x
                    sumMinY = y
                }
                if (sum > sumMax) {
                    sumMax = sum
                    sumMaxX = x
                    sumMaxY = y
                }
                val diff = x - y
                if (diff < diffMin) {
                    diffMin = diff
                    diffMinX = x
                    diffMinY = y
                }
                if (diff > diffMax) {
                    diffMax = diff
                    diffMaxX = x
                    diffMaxY = y
                }

                if (x > 0 && mask[index - 1].toInt() != 0) {
                    mask[index - 1] = 0
                    queue[tail++] = index - 1
                }
                if (x < width - 1 && mask[index + 1].toInt() != 0) {
                    mask[index + 1] = 0
                    queue[tail++] = index + 1
                }
                if (y > 0 && mask[index - width].toInt() != 0) {
                    mask[index - width] = 0
                    queue[tail++] = index - width
                }
                if (y < height - 1 && mask[index + width].toInt() != 0) {
                    mask[index + width] = 0
                    queue[tail++] = index + width
                }
            }

            if (area < minComponentArea || area > maxComponentArea) continue
            if (maxX - minX + 1 >= width * 0.92f &&
                maxY - minY + 1 >= height * 0.92f
            ) {
                debug?.invoke("level=$threshold bright=$bright skip full-frame area=$area")
                continue
            }
            val candidate = evaluate(
                candidate = PixelCandidate(
                    sumMinX, sumMinY, sumMaxX, sumMaxY,
                    diffMaxX, diffMaxY, diffMinX, diffMinY
                ),
                width = width,
                height = height,
                lum = lum,
                gradient = gradient,
                debug = debug,
                level = threshold,
                bright = bright
            ) ?: continue
            if (best == null || candidate.confidence > best!!.confidence) best = candidate
        }
        return best
    }

    private fun evaluate(
        candidate: PixelCandidate,
        width: Int,
        height: Int,
        lum: IntArray,
        gradient: IntArray,
        debug: ((String) -> Unit)?,
        level: Int,
        bright: Boolean
    ): DetectedCard? {
        val approxQuad = CropQuad.orderedFrom(
            listOf(
                CropPoint(candidate.sumMinX / width.toFloat(), candidate.sumMinY / height.toFloat()),
                CropPoint(candidate.sumMaxX / width.toFloat(), candidate.sumMaxY / height.toFloat()),
                CropPoint(candidate.diffMaxX / width.toFloat(), candidate.diffMaxY / height.toFloat()),
                CropPoint(candidate.diffMinX / width.toFloat(), candidate.diffMinY / height.toFloat())
            )
        ) ?: return null
        val refinedPoints = refineToEdges(
            QuadGeometry.toPixels(approxQuad, width, height),
            width,
            height,
            gradient
        )
        val quad = QuadGeometry.fromPixels(refinedPoints, width, height) ?: approxQuad

        val area = abs(quad.signedArea())
        if (area < MIN_AREA || area > MAX_AREA) {
            debug?.invoke("level=$level bright=$bright reject area=$area")
            return null
        }

        val points = QuadGeometry.toPixels(quad, width, height)
        val top = hypot(points[2] - points[0], points[3] - points[1])
        val right = hypot(points[4] - points[2], points[5] - points[3])
        val bottom = hypot(points[6] - points[4], points[7] - points[5])
        val left = hypot(points[0] - points[6], points[1] - points[7])
        val averageWidth = (top + bottom) / 2f
        val averageHeight = (right + left) / 2f
        val shortSide = min(averageWidth, averageHeight)
        val longSide = max(averageWidth, averageHeight)
        if (shortSide < 1f) return null
        if (shortSide < MIN_SIDE * hypot(width.toFloat(), height.toFloat())) {
            debug?.invoke("level=$level bright=$bright reject shortSide=$shortSide")
            return null
        }
        if (longSide / shortSide > MAX_ASPECT) {
            debug?.invoke("level=$level bright=$bright reject aspect=${longSide / shortSide}")
            return null
        }

        val angleDeviation = meanAngleDeviation(points)
        if (angleDeviation > MAX_ANGLE_DEVIATION) {
            debug?.invoke("level=$level bright=$bright reject angle=$angleDeviation")
            return null
        }

        val stats = boundaryStats(points, width, height, lum, gradient)
        if (stats.contrast < MIN_CONTRAST) {
            debug?.invoke("level=$level bright=$bright reject contrast=${stats.contrast}")
            return null
        }
        if (stats.edgeSupport < MIN_EDGE_SUPPORT) {
            debug?.invoke(
                "level=$level bright=$bright reject edge=${stats.edgeSupport} " +
                    "contrast=${stats.contrast} area=$area"
            )
            return null
        }
        debug?.invoke(
            "level=$level bright=$bright accept area=$area edge=${stats.edgeSupport} " +
                "contrast=${stats.contrast}"
        )

        val contrastScore = (stats.contrast / 60f).coerceIn(0f, 1f)
        val areaScore = ((area - MIN_AREA) / 0.42f).coerceIn(0f, 1f)
        val angleScore = (1f - angleDeviation / 45f).coerceIn(0f, 1f)
        val confidence = 0.40f * stats.edgeSupport +
            0.25f * contrastScore +
            0.15f * areaScore +
            0.20f * angleScore
        return DetectedCard(quad, confidence)
    }

    private fun refineToEdges(
        points: FloatArray,
        width: Int,
        height: Int,
        gradient: IntArray
    ): FloatArray {
        val centerX = (points[0] + points[2] + points[4] + points[6]) / 4f
        val centerY = (points[1] + points[3] + points[5] + points[7]) / 4f
        // 搜索范围放宽到短边的 6%：相机拍出来的卡片往往离近似四边形差得更多
        val maxShift = max(6, (min(width, height) * 0.06f).roundToInt())
        val lines = Array(4) { FloatArray(4) }

        for (side in 0 until 4) {
            val current = side * 2
            val next = ((side + 1) % 4) * 2
            val ax = points[current]
            val ay = points[current + 1]
            val bx = points[next]
            val by = points[next + 1]
            val dx = bx - ax
            val dy = by - ay
            val length = hypot(dx, dy)
            if (length < 6f) return points
            var normalX = -dy / length
            var normalY = dx / length
            val midX = (ax + bx) / 2f
            val midY = (ay + by) / 2f
            if ((centerX - midX) * normalX + (centerY - midY) * normalY > 0f) {
                normalX = -normalX
                normalY = -normalY
            }

            // 沿边等距取样，每个采样点沿法向找梯度峰，收集真正落在卡片边缘上的点。
            // 老版本只给整条边算一个平均位移，遇到透视或局部遮挡就会整边偏掉。
            val sampleXs = ArrayList<Float>(FIT_SAMPLES)
            val sampleYs = ArrayList<Float>(FIT_SAMPLES)
            for (sample in 1..FIT_SAMPLES) {
                val fraction = sample / (FIT_SAMPLES + 1f)
                val x = ax + dx * fraction
                val y = ay + dy * fraction
                var bestOffset = 0
                var bestGradient = 0f
                for (offset in -maxShift..maxShift) {
                    val value = sampleGradient(
                        gradient, width, height,
                        x + normalX * offset,
                        y + normalY * offset
                    )
                    if (value > bestGradient) {
                        bestGradient = value
                        bestOffset = offset
                    }
                }
                if (bestGradient >= EDGE_PEAK_GRADIENT) {
                    sampleXs.add(x + normalX * bestOffset)
                    sampleYs.add(y + normalY * bestOffset)
                }
            }

            val fitted = fitLine(sampleXs, sampleYs)
            if (fitted != null) {
                lines[side] = fitted
            } else {
                // 边缘证据不足时沿用近似边：转成 nx·x + ny·y + c = 0 的形式，与拟合结果统一
                val edgeLength = hypot(dx, dy).coerceAtLeast(1e-3f)
                val nx = -dy / edgeLength
                val ny = dx / edgeLength
                lines[side][0] = nx
                lines[side][1] = ny
                lines[side][2] = -(nx * ax + ny * ay)
            }
        }

        val refined = FloatArray(8)
        for (corner in 0 until 4) {
            val previous = lines[(corner + 3) % 4]
            val current = lines[corner]
            val intersection = intersect(
                previous[0], previous[1], previous[2], previous[3],
                current[0], current[1], current[2], current[3]
            ) ?: return points
            refined[corner * 2] = intersection.first
            refined[corner * 2 + 1] = intersection.second
        }
        return refined
    }

    /**
     * 总体最小二乘拟合直线，两轮剔除离群点后返回 ax+by+c=0 的两个端点。
     * 采样点少于 4 个时返回 null，交给调用方回退到原边。
     */
    private fun fitLine(xs: ArrayList<Float>, ys: ArrayList<Float>): FloatArray? {
        if (xs.size < 4) return null
        var keepX = xs
        var keepY = ys
        var line: FloatArray? = null
        repeat(2) {
            val fit = totalLeastSquares(keepX, keepY) ?: return line
            line = fit
            // 第一轮后剔除明显偏离的边缘点，第二轮用剩下的点重算
            val residualLimit = max(1.6f, fit[4])
            val nextX = ArrayList<Float>(keepX.size)
            val nextY = ArrayList<Float>(keepY.size)
            for (index in keepX.indices) {
                val distance = abs(fit[0] * keepX[index] + fit[1] * keepY[index] + fit[2])
                if (distance <= residualLimit) {
                    nextX.add(keepX[index])
                    nextY.add(keepY[index])
                }
            }
            if (nextX.size < 4) return line
            keepX = nextX
            keepY = nextY
        }
        return line
    }

    /**
     * 返回 [nx, ny, c, 0, 平均残差]，直线写作 nx·x + ny·y + c = 0。
     */
    private fun totalLeastSquares(xs: List<Float>, ys: List<Float>): FloatArray? {
        val count = xs.size
        if (count < 4) return null
        var meanX = 0f
        var meanY = 0f
        for (index in 0 until count) {
            meanX += xs[index]
            meanY += ys[index]
        }
        meanX /= count
        meanY /= count
        var sxx = 0f
        var syy = 0f
        var sxy = 0f
        for (index in 0 until count) {
            val dx = xs[index] - meanX
            val dy = ys[index] - meanY
            sxx += dx * dx
            syy += dy * dy
            sxy += dx * dy
        }
        // 协方差主轴是边的方向，法向与之垂直
        val theta = 0.5f * kotlin.math.atan2(2f * sxy, sxx - syy)
        val dirX = kotlin.math.cos(theta)
        val dirY = kotlin.math.sin(theta)
        val normalX = -dirY
        val normalY = dirX
        if (!normalX.isFinite() || !normalY.isFinite()) return null
        var residual = 0f
        for (index in 0 until count) {
            residual += abs(normalX * (xs[index] - meanX) + normalY * (ys[index] - meanY))
        }
        residual /= count
        val c = -(normalX * meanX + normalY * meanY)
        return floatArrayOf(normalX, normalY, c, 0f, residual)
    }

    /**
     * 求两条直线交点。每条线用 [dx, dy, c] 表示：dx·x + dy·y + c = 0。
     * 拟合出来的边和回退的原边都能用这个形式，调用方不需要区分。
     */
    private fun intersect(
        adx: Float,
        ady: Float,
        ac: Float,
        unused0: Float,
        bdx: Float,
        bdy: Float,
        bc: Float,
        unused1: Float
    ): Pair<Float, Float>? {
        val denominator = adx * bdy - ady * bdx
        if (abs(denominator) < 1e-4f) return null
        val x = (ady * bc - bdy * ac) / denominator
        val y = (bdx * ac - adx * bc) / denominator
        if (!x.isFinite() || !y.isFinite()) return null
        return x to y
    }

    private fun meanAngleDeviation(points: FloatArray): Float {
        var sum = 0f
        for (index in 0 until 4) {
            val current = index * 2
            val previous = ((index + 3) % 4) * 2
            val next = ((index + 1) % 4) * 2
            val ax = points[previous] - points[current]
            val ay = points[previous + 1] - points[current + 1]
            val bx = points[next] - points[current]
            val by = points[next + 1] - points[current + 1]
            val lengthA = hypot(ax, ay)
            val lengthB = hypot(bx, by)
            if (lengthA < 1e-3f || lengthB < 1e-3f) return 180f
            val cosine = ((ax * bx + ay * by) / (lengthA * lengthB)).coerceIn(-1f, 1f)
            val angle = Math.toDegrees(acos(cosine).toDouble()).toFloat()
            sum += abs(angle - 90f)
        }
        return sum / 4f
    }

    private class BoundaryStats(val edgeSupport: Float, val contrast: Float)

    private fun boundaryStats(
        points: FloatArray,
        width: Int,
        height: Int,
        lum: IntArray,
        gradient: IntArray
    ): BoundaryStats {
        val centerX = (points[0] + points[2] + points[4] + points[6]) / 4f
        val centerY = (points[1] + points[3] + points[5] + points[7]) / 4f
        var contrastSum = 0f

        for (side in 0 until 4) {
            val current = side * 2
            val next = ((side + 1) % 4) * 2
            val ax = points[current]
            val ay = points[current + 1]
            val bx = points[next]
            val by = points[next + 1]
            val dx = bx - ax
            val dy = by - ay
            val length = hypot(dx, dy)
            if (length < 1f) return BoundaryStats(0f, 0f)
            var normalX = -dy / length
            var normalY = dx / length
            val midX = (ax + bx) / 2f
            val midY = (ay + by) / 2f
            if ((centerX - midX) * normalX + (centerY - midY) * normalY < 0f) {
                normalX = -normalX
                normalY = -normalY
            }
            var insideSum = 0f
            var outsideSum = 0f
            for (sample in 1..SIDE_SAMPLES) {
                val fraction = sample / (SIDE_SAMPLES + 1f)
                val x = ax + dx * fraction
                val y = ay + dy * fraction
                insideSum += sampleLum(
                    lum, width, height,
                    x + normalX * SAMPLE_DEPTH,
                    y + normalY * SAMPLE_DEPTH
                )
                outsideSum += sampleLum(
                    lum, width, height,
                    x - normalX * SAMPLE_DEPTH,
                    y - normalY * SAMPLE_DEPTH
                )
            }
            contrastSum += abs(insideSum - outsideSum) / SIDE_SAMPLES
        }

        val contrast = contrastSum / 4f
        val edgeThreshold = max(16f, contrast * 0.22f)
        var hits = 0
        var samples = 0
        for (side in 0 until 4) {
            val current = side * 2
            val next = ((side + 1) % 4) * 2
            val ax = points[current]
            val ay = points[current + 1]
            val bx = points[next]
            val by = points[next + 1]
            val dx = bx - ax
            val dy = by - ay
            for (sample in 1..SIDE_SAMPLES) {
                val fraction = sample / (SIDE_SAMPLES + 1f)
                val value = sampleGradient(
                    gradient, width, height,
                    ax + dx * fraction,
                    ay + dy * fraction
                )
                if (value >= edgeThreshold) hits++
                samples++
            }
        }
        return BoundaryStats(
            edgeSupport = if (samples == 0) 0f else hits.toFloat() / samples,
            contrast = contrast
        )
    }

    private fun sampleLum(
        lum: IntArray,
        width: Int,
        height: Int,
        x: Float,
        y: Float
    ): Float {
        val px = x.roundToInt().coerceIn(0, width - 1)
        val py = y.roundToInt().coerceIn(0, height - 1)
        return lum[py * width + px].toFloat()
    }

    private fun sampleGradient(
        gradient: IntArray,
        width: Int,
        height: Int,
        x: Float,
        y: Float
    ): Float {
        val px = x.roundToInt().coerceIn(0, width - 1)
        val py = y.roundToInt().coerceIn(0, height - 1)
        return gradient[py * width + px].toFloat()
    }
}
