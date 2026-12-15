package com.cardsmanager.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletSpacing
import com.cardsmanager.app.ui.theme.rememberReduceMotion
import java.io.File
import kotlin.math.abs

/** 未置顶的卡片默认露出的真实卡面高度，用户可在设置里改成 80 / 120dp。 */
val DefaultSliceHeight = 100.dp

/** 下一张卡压住上一张的高度，制造层叠感。 */
private val StackOverlap = 16.dp

/** 拖动中的卡片层级：必须高于列表里所有卡片（含置顶那张）。 */
private const val DragZIndex = 1000f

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
    sliceHeight: Dp = DefaultSliceHeight,
    onMove: (Int, Int) -> Unit = { _, _ -> }
) {
    val reduceMotion = rememberReduceMotion()
    val haptics = LocalHapticFeedback.current
    // 没有展开的卡片就是全部合上，不再默认选中第一张
    val selectedId = cards.firstOrNull { it.id == expandedCardId }?.id
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val itemBounds = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    // 拖动时被拖的卡会撑成整卡，列表位置随之变化；落位必须按拖动开始那一刻的
    // 位置算，否则会拿被撑开的坐标去比较，落点整体偏移
    var frozenBounds by remember { mutableStateOf<Map<String, Pair<Float, Float>>?>(null) }

    fun select(id: String) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onExpandedChange(id)
    }

    // 拖动手势的 pointerInput 只以 card.id 为 key，闭包会一直持有建立那一刻的 selectedId；
    // 拖动展开的卡片时那还是 null，落位就会按折叠高度算中心、整体偏上。用 State 让它读到当前值
    val currentSelectedId = rememberUpdatedState(selectedId)

    // 拖动期间不改动列表，松手时按最近的中心点决定落位，避免布局跳动
    fun finishDrag(id: String, peekPx: Float) {
        val snapshot = frozenBounds ?: itemBounds
        val anchor = snapshot[id] ?: itemBounds[id]
        val fromIndex = cards.indexOfFirst { it.id == id }
        val offset = dragOffset
        draggingId = null
        dragOffset = 0f
        frozenBounds = null
        if (anchor == null || fromIndex < 0) return
        // 被拖的卡拖动时一定撑成整卡；冻结的是拖动前的高度，展开过的卡要按整高算中心
        val targetCenter = visibleCenter(anchor, peekPx, expanded = id == currentSelectedId.value) + offset
        var target = fromIndex
        var best = Float.MAX_VALUE
        cards.forEachIndexed { index, other ->
            val bounds = snapshot[other.id] ?: itemBounds[other.id] ?: return@forEachIndexed
            val center = visibleCenter(bounds, peekPx, expanded = other.id == currentSelectedId.value)
            val distance = abs(center - targetCenter)
            if (distance < best) {
                best = distance
                target = index
            }
        }
        if (target != fromIndex) onMove(fromIndex, target)
    }

    BoxWithConstraints(modifier) {
        val cardHeight = maxWidth / WalletDimens.cardAspectRatio
        val peekPx = with(LocalDensity.current) { sliceHeight.toPx() }
        // 折叠项在列里占的高度 = 露出的切片 + 被下一张压住的部分
        val collapsedHeight = sliceHeight + StackOverlap
        Column(
            Modifier.fillMaxWidth().testTag("card_stack"),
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
                    // 最后一张下面没有卡压着，少算一层重叠高度，露出高度才和别的切片一致
                    val collapsed = if (index == cards.lastIndex) sliceHeight else collapsedHeight
                    val stackHeight by animateDpAsState(
                        targetValue = if (stacked && !expanded) collapsed else cardHeight,
                        animationSpec = if (reduceMotion) {
                            snap()
                        } else {
                            spring(dampingRatio = 0.86f, stiffness = 360f)
                        },
                        label = "card-viewport"
                    )
                    val stackIndex = when {
                        !stacked -> 0f
                        // 拖动中的卡必须画在所有卡最上面，给一个远高于列表长度的值
                        dragging -> DragZIndex
                        expanded -> cards.size + 1f
                        else -> (index + 1).toFloat()
                    }
                    // 拖动中把卡片撑成整卡，手指拿起来的是完整卡片而不是一条切片
                    val visibleHeight = if (dragging) cardHeight else stackHeight
                    // 高度还没撑满时保持裁剪：只露出上方一条卡面，随高度长高一点点显出来；
                    // 撑满后放开裁剪，让 3D 翻转的透视投影和阴影能画到自身矩形之外。
                    val settled = dragging || !stacked || stackHeight >= cardHeight - 0.5.dp
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(visibleHeight)
                            .zIndex(stackIndex)
                            // 常驻的图形层：拖动时只改数值，避免链结构变化打断进行中的手势
                            .graphicsLayer {
                                translationY = if (dragging) dragOffset else 0f
                                val lift = if (dragging) 1.02f else 1f
                                scaleX = lift
                                scaleY = lift
                            }
                            // 裁剪必须在位移内侧：挂在位移外面时卡片会被自己的切片框剪掉，
                            // 拖出去就只剩一条边，看起来像被下面的卡盖住了
                            .then(if (settled) Modifier else Modifier.clipToBounds())
                            .onGloballyPositioned { coordinates ->
                                itemBounds[card.id] = coordinates.positionInParent().y to
                                    coordinates.size.height.toFloat()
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
                            // 照片卡没有文字层，折叠切片补一个名称标签，方便认出是哪张；
                            // 配色模式下文字层已经显示名称，不再叠一层白标签
                            stackLabel = if (stacked && showPhoto && card.frontImage != null) {
                                card.name
                            } else {
                                null
                            },
                            // 堆叠状态下任何一张卡都能长按拖动排序，包括展开的那张
                            dragHandle = if (stacked) {
                                Modifier.pointerInput(card.id) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            draggingId = card.id
                                            frozenBounds = itemBounds.toMap()
                                            dragOffset = 0f
                                            haptics.performHapticFeedback(
                                                HapticFeedbackType.LongPress
                                            )
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragOffset += amount.y
                                        },
                                        onDragEnd = { finishDrag(card.id, peekPx) },
                                        onDragCancel = {
                                            draggingId = null
                                            frozenBounds = null
                                            dragOffset = 0f
                                        }
                                    )
                                }
                            } else {
                                Modifier
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                // 顶部锚定：切片始终显示卡面上方，展开时向下长高
                                .wrapContentHeight(Alignment.Top, unbounded = true)
                                .requiredHeight(cardHeight)
                        )
                        if (stacked && expanded && cards.size > 1) {
                            NextCardHandle(
                                nextId = cards[(index + 1) % cards.size].id,
                                onSelect = ::select,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                    // 置顶卡下面留出空隙，别让后面那张盖住它的下边缘
                    if (stacked && expanded && index < cards.lastIndex) {
                        Spacer(Modifier.height(StackOverlap * 2))
                    }
                }
            }
        }
    }
}

/** 折叠项只露上方一条切片，落位按「看得见的那部分」的中心算，别用被裁掉的高度的中心。 */
private fun visibleCenter(bounds: Pair<Float, Float>, peekPx: Float, expanded: Boolean): Float =
    bounds.first + (if (expanded) bounds.second else minOf(bounds.second, peekPx)) / 2f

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
