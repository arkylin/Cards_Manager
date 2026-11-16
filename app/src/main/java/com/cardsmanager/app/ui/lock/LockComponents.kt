package com.cardsmanager.app.ui.lock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardsmanager.app.ui.components.GlassSurface
import com.cardsmanager.app.ui.theme.LocalWalletColors
import kotlin.math.hypot

@Composable
fun PinDots(count: Int, filled: Int, error: Boolean) {
    val colors = LocalWalletColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(count) { index ->
            val active = index < filled
            GlassSurface(
                Modifier.size(14.dp),
                shape = CircleShape,
                fill = when {
                    error -> colors.danger
                    active -> colors.accent
                    else -> colors.glassFillStrong
                }
            ) {}
        }
    }
}

@Composable
fun NumericPad(
    onDigit: (Char) -> Unit,
    onDelete: () -> Unit,
    enabled: Boolean
) {
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
        listOf(null, '0', null)
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { digit ->
                    when {
                        digit != null -> PadKey(
                            label = digit.toString(),
                            enabled = enabled,
                            onClick = { onDigit(digit) }
                        )
                        row.indexOf(digit) == 1 -> PadKey(
                            label = "",
                            enabled = enabled,
                            isDelete = true,
                            onClick = onDelete
                        )
                        else -> Spacer(Modifier.size(72.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PadKey(
    label: String,
    enabled: Boolean,
    isDelete: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalWalletColors.current
    Box(
        Modifier.size(72.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (isDelete) "删除" else label },
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(Modifier.matchParentSize(), shape = CircleShape) {}
        if (isDelete) {
            Icon(
                Icons.Rounded.Backspace,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(26.dp)
            )
        } else {
            Text(
                text = label,
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 26.sp)
            )
        }
    }
}

@Composable
fun PatternPad(
    error: Boolean,
    onComplete: (String) -> Unit,
    onIncomplete: () -> Unit,
    resetSignal: Int,
    modifier: Modifier = Modifier
) {
    val colors = LocalWalletColors.current
    val haptics = LocalHapticFeedback.current
    var selected by remember(resetSignal) { mutableStateOf<List<Int>>(emptyList()) }
    var pointer by remember(resetSignal) { mutableStateOf<Offset?>(null) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics { contentDescription = "手势解锁区域" }
            .pointerInput(resetSignal) {
                fun hit(position: Offset): Int? {
                    val cell = size.width / 3f
                    if (position.x < 0f || position.y < 0f ||
                        position.x > size.width || position.y > size.height
                    ) {
                        return null
                    }
                    val column = (position.x / cell).toInt().coerceIn(0, 2)
                    val row = (position.y / cell).toInt().coerceIn(0, 2)
                    val centerX = (column + 0.5f) * cell
                    val centerY = (row + 0.5f) * cell
                    val distance = hypot(position.x - centerX, position.y - centerY)
                    return if (distance <= cell * 0.30f) row * 3 + column else null
                }

                detectDragGestures(
                    onDragStart = { position ->
                        val hitIndex = hit(position)
                        selected = listOfNotNull(hitIndex)
                        pointer = position
                        if (hitIndex != null) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onDrag = { change, _ ->
                        pointer = change.position
                        val hitIndex = hit(change.position)
                        if (hitIndex != null && hitIndex !in selected) {
                            selected = selected + hitIndex
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onDragEnd = {
                        if (selected.size >= 4) {
                            onComplete(selected.joinToString("-"))
                        } else {
                            onIncomplete()
                        }
                        selected = emptyList()
                        pointer = null
                    },
                    onDragCancel = {
                        selected = emptyList()
                        pointer = null
                    }
                )
            }
    ) {
        val cell = size.width / 3f
        val dotRadius = cell * 0.16f
        val centers = (0..8).map { index ->
            Offset((index % 3 + 0.5f) * cell, (index / 3 + 0.5f) * cell)
        }
        val lineColor = if (error) colors.danger else colors.accent

        selected.zipWithNext().forEach { (from, to) ->
            drawLine(
                color = lineColor,
                start = centers[from],
                end = centers[to],
                strokeWidth = cell * 0.035f,
                cap = StrokeCap.Round
            )
        }
        val last = selected.lastOrNull()
        val current = pointer
        if (last != null && current != null) {
            drawLine(
                color = lineColor,
                start = centers[last],
                end = current,
                strokeWidth = cell * 0.035f,
                cap = StrokeCap.Round
            )
        }
        centers.forEachIndexed { index, center ->
            val active = index in selected
            drawCircle(
                color = when {
                    error && active -> colors.danger.copy(alpha = 0.22f)
                    active -> colors.accent.copy(alpha = 0.22f)
                    else -> colors.glassFillStrong
                },
                radius = dotRadius,
                center = center
            )
            drawCircle(
                color = if (error) colors.danger else colors.glassBorder,
                radius = dotRadius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = if (error) colors.danger else colors.accent,
                radius = dotRadius * 0.32f,
                center = center
            )
        }
    }
}
