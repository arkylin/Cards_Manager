package com.cardsmanager.app.ui.lock

import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.material.icons.automirrored.rounded.Backspace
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletSpacing
import com.cardsmanager.app.ui.theme.rememberReduceMotion
import kotlin.math.hypot

@Composable
fun PinDots(count: Int, filled: Int, error: Boolean) {
    val colors = LocalWalletColors.current
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = if (error) {
                "凭据错误，已输入 $filled 位，共 $count 位"
            } else {
                "已输入 $filled 位，共 $count 位"
            }
        },
        horizontalArrangement = Arrangement.spacedBy(WalletSpacing.md)
    ) {
        repeat(count) { index ->
            val active = index < filled
            Box(
                Modifier
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            error -> colors.danger
                            active -> colors.accent
                            else -> colors.surface
                        }
                    )
                    .then(
                        if (!active && !error) Modifier.border(
                            WalletDimens.hairline,
                            colors.textSecondary,
                            CircleShape
                        )
                        else Modifier
                    )
            )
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
        listOf('0')
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        rows.forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                if (rowIndex == rows.lastIndex) {
                    Spacer(Modifier.size(72.dp))
                    PadKey(
                        label = "0",
                        enabled = enabled,
                        onClick = { onDigit('0') }
                    )
                    PadKey(
                        label = "",
                        enabled = enabled,
                        isDelete = true,
                        onClick = onDelete
                    )
                } else {
                    row.forEach { digit ->
                        PadKey(
                            label = digit.toString(),
                            enabled = enabled,
                            onClick = { onDigit(digit) }
                        )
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
    val reduceMotion = rememberReduceMotion()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduceMotion) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 760f),
        label = "pad-key"
    )
    Box(
        Modifier.size(72.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (enabled) 1f else 0.45f }
            .clip(CircleShape)
            .background(if (pressed || focused) colors.accentSoft else colors.surface)
            .border(if (focused) 2.dp else WalletDimens.hairline,
                if (focused) colors.accent else colors.divider, CircleShape)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClickLabel = if (isDelete) "删除" else label,
                onClick = onClick
            )
            .semantics {
                contentDescription = if (isDelete) "删除" else label
            },
        contentAlignment = Alignment.Center
    ) {
        if (isDelete) {
            Icon(
                Icons.AutoMirrored.Rounded.Backspace,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(26.dp)
            )
        } else {
            Text(
                text = label,
                color = colors.textPrimary,
                style = MaterialTheme.typography.displaySmall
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
            .semantics {
                contentDescription = "手势解锁区域，已选择 ${selected.size} 个点"
                stateDescription = if (selected.isEmpty()) "尚未选择点位" else selected.joinToString("，") { "点 ${it + 1}" }
                customActions = (0..8).map { index ->
                    androidx.compose.ui.semantics.CustomAccessibilityAction(
                        label = "选择点 ${index + 1}"
                    ) {
                        if (index !in selected) selected = selected + index
                        true
                    }
                } + listOf(
                    androidx.compose.ui.semantics.CustomAccessibilityAction(label = "清除手势") {
                        selected = emptyList()
                        pointer = null
                        true
                    },
                    androidx.compose.ui.semantics.CustomAccessibilityAction(label = "提交手势") {
                        if (selected.size >= 4) {
                            onComplete(selected.joinToString("-"))
                        } else {
                            onIncomplete()
                        }
                        selected = emptyList()
                        pointer = null
                        true
                    }
                )
            }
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
                    error && active -> colors.dangerSoft
                    active -> colors.accentSoft
                    else -> colors.surface
                },
                radius = dotRadius,
                center = center
            )
            drawCircle(
                color = if (error) colors.danger else colors.divider,
                radius = dotRadius,
                center = center,
                style = Stroke(width = WalletDimens.hairline.toPx())
            )
            drawCircle(
                color = if (error) colors.danger else colors.accent,
                radius = dotRadius * 0.32f,
                center = center
            )
        }
    }
}
