package com.cardsmanager.app.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletSpacing
import java.io.File
import kotlin.math.abs

/** 堆叠时下面一张卡压住上面一张的高度：每张卡画完整卡面，只重叠边缘。 */
private val StackOverlap = 16.dp

@Composable
fun AccordionCardPack(
    cards: List<CardRecord>,
    imageFile: (String?) -> File?,
    expandedCardId: String?,
    onExpandedChange: (String?) -> Unit,
    onEdit: (CardRecord) -> Unit,
    modifier: Modifier = Modifier,
    stacked: Boolean = true,
    showPhoto: Boolean = true,
    onMove: (Int, Int) -> Unit = { _, _ -> }
) {
    val haptics = LocalHapticFeedback.current
    // 没有展开的卡片就是全部合上，不再默认选中第一张
    val selectedId = cards.firstOrNull { it.id == expandedCardId }?.id
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val itemBounds = remember { mutableStateMapOf<String, Pair<Float, Float>>() }

    fun select(id: String) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onExpandedChange(id)
    }

    fun toggle(id: String) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onExpandedChange(if (selectedId == id) null else id)
    }

    // 拖动期间不改动列表，松手时按最近的中心点决定落位，避免布局跳动
    fun finishDrag(id: String) {
        val anchor = itemBounds[id]
        val fromIndex = cards.indexOfFirst { it.id == id }
        val offset = dragOffset
        draggingId = null
        dragOffset = 0f
        if (anchor == null || fromIndex < 0) return
        val targetCenter = anchor.first + anchor.second / 2f + offset
        var target = fromIndex
        var best = Float.MAX_VALUE
        cards.forEachIndexed { index, other ->
            val bounds = itemBounds[other.id] ?: return@forEachIndexed
            val distance = abs(bounds.first + bounds.second / 2f - targetCenter)
            if (distance < best) {
                best = distance
                target = index
            }
        }
        if (target != fromIndex) onMove(fromIndex, target)
    }

    BoxWithConstraints(modifier) {
        val cardHeight = maxWidth / WalletDimens.cardAspectRatio
        Column(
            Modifier.fillMaxWidth().testTag("card_stack"),
            // 堆叠就是卡片的堆叠：每张都是完整卡面，下一张只压住上一张的边缘
            verticalArrangement = if (stacked) {
                Arrangement.spacedBy(-StackOverlap)
            } else {
                Arrangement.spacedBy(WalletSpacing.sm)
            }
        ) {
            cards.forEachIndexed { index, card ->
                key(card.id) {
                    val expanded = if (stacked) card.id == selectedId else true
                    val dragging = draggingId == card.id
                    val stackIndex = when {
                        !stacked -> 0f
                        dragging -> cards.size + 2f
                        expanded -> cards.size + 1f
                        else -> (index + 1).toFloat()
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .requiredHeight(cardHeight)
                            .zIndex(stackIndex)
                            .onGloballyPositioned { coordinates ->
                                itemBounds[card.id] = coordinates.positionInParent().y to
                                    coordinates.size.height.toFloat()
                            }
                            // 常驻的图形层：拖动时只改数值，避免链结构变化打断进行中的手势
                            .graphicsLayer {
                                translationY = if (dragging) dragOffset else 0f
                                val lift = if (dragging) 1.02f else 1f
                                scaleX = lift
                                scaleY = lift
                            }
                    ) {
                        WalletCardFace(
                            card = card,
                            imageFile = imageFile,
                            expanded = expanded,
                            onFlip = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            onSelect = { if (stacked) select(card.id) },
                            onCollapse = { if (stacked) onExpandedChange(null) },
                            onEdit = { onEdit(card) },
                            cardHeight = cardHeight,
                            collapseOnTap = stacked,
                            showPhoto = showPhoto,
                            // 照片卡没有文字层，堆叠时补一个名称标签，方便认出是哪张
                            stackLabel = if (stacked && card.frontImage != null) card.name else null,
                            dragHandle = if (stacked && !expanded) {
                                Modifier.pointerInput(card.id) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            draggingId = card.id
                                            dragOffset = 0f
                                            haptics.performHapticFeedback(
                                                HapticFeedbackType.LongPress
                                            )
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragOffset += amount.y
                                        },
                                        onDragEnd = { finishDrag(card.id) },
                                        onDragCancel = {
                                            draggingId = null
                                            dragOffset = 0f
                                        }
                                    )
                                }
                            } else {
                                Modifier
                            },
                            modifier = Modifier.fillMaxWidth().requiredHeight(cardHeight)
                        )
                        if (stacked && expanded && cards.size > 1) {
                            NextCardHandle(
                                nextId = cards[(index + 1) % cards.size].id,
                                onSelect = ::select,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NextCardHandle(
    nextId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWalletColors.current
    Box(
        modifier = modifier
            .size(72.dp, WalletDimens.touchTarget)
            .pointerInput(nextId) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    var distance = 0f
                    var dragging = false
                    var released = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (dragging) change.consume()
                            released = true
                            break
                        }
                        if (event.changes.size != 1 || change.isConsumed) break
                        distance = change.position.y - down.position.y
                        val horizontal = abs(change.position.x - down.position.x)
                        if (!dragging) {
                            if (distance < -viewConfiguration.touchSlop ||
                                horizontal > viewConfiguration.touchSlop
                            ) {
                                break
                            }
                            dragging = distance > viewConfiguration.touchSlop
                        }
                        if (dragging) change.consume()
                    }
                    if (released && dragging && distance >= 60.dp.toPx()) {
                        onSelect(nextId)
                    }
                }
            }
            .clickable(
                role = Role.Button,
                onClickLabel = "下一张卡片"
            ) { onSelect(nextId) }
            .semantics { contentDescription = "下拉或轻点切换下一张卡片" },
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            Modifier
                .padding(bottom = WalletSpacing.xs)
                .size(WalletSpacing.xxl, WalletSpacing.xxs)
                .background(colors.textTertiary, CircleShape)
        )
    }
}
