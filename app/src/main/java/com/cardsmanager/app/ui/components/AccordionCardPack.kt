package com.cardsmanager.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.cardsmanager.app.ui.theme.rememberReduceMotion
import com.cardsmanager.app.ui.util.WalletHaptics
import java.io.File
import kotlin.math.abs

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
    onMove: (Int, Int) -> Unit = { _, _ -> },
    /** 长按但没有拖动：交给上层弹操作菜单，而不是当成一次排序拖动 */
    onRequestActions: (CardRecord) -> Unit = {}
) {
    val reduceMotion = rememberReduceMotion()
    val context = LocalContext.current
    // 没有展开的卡片就是全部合上，不再默认选中第一张
    val selectedId = cards.firstOrNull { it.id == expandedCardId }?.id
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val itemBounds = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    // 拖动时被拖的卡会撑成整卡，列表位置随之变化；落位必须按拖动开始那一刻的
    // 位置算，否则会拿被撑开的坐标去比较，落点整体偏移
    var frozenBounds by remember { mutableStateOf<Map<String, Pair<Float, Float>>?>(null) }
    // 松手后外部保存新顺序是异步的：这期间先按目标顺序继续摆位，等 cards 换过来再归位，
    // 否则松手瞬间其它卡片会先弹回原处、再跳到新位置
    var pendingOrder by remember { mutableStateOf<List<String>?>(null) }
    val currentIds = cards.map { it.id }

    fun select(id: String) {
        WalletHaptics.tick(context)
        onExpandedChange(id)
    }

    LaunchedEffect(cards, pendingOrder) {
        val pending = pendingOrder ?: return@LaunchedEffect
        if (cards.map { it.id } == pending) pendingOrder = null
    }

    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val cardHeight = maxWidth / WalletDimens.cardAspectRatio
        val cardHeightPx = with(density) { cardHeight.toPx() }
        val spacingPx = with(density) {
            if (stacked) -StackOverlap.toPx() else WalletSpacing.sm.toPx()
        }
        val gapPx = with(density) { (StackOverlap * 2).toPx() }

        // 与 Column 的排布规则完全一致：按给定顺序算出每张卡的 top，用来做让位位移。
        // 每张卡都按整卡高度排布——堆叠是一张压一张，不是把卡裁成一条切片，
        // 所以首页任何一张卡都能看到完整卡面，只有下沿被下一张盖住一小条
        fun topsFor(order: List<CardRecord>): Map<String, Float> {
            val tops = HashMap<String, Float>(order.size)
            var y = 0f
            order.forEachIndexed { idx, item ->
                tops[item.id] = y
                y += cardHeightPx + spacingPx
                if (stacked && item.id == selectedId && idx < order.lastIndex) y += gapPx
            }
            return tops
        }

        val baseTops = topsFor(cards)
        val draggingIndex = cards.indexOfFirst { it.id == draggingId }
        val frozen = frozenBounds
        // 拖动中实时判断被拖卡悬停在哪张卡的槽位上：按拖动开始时的位置算，
        // 不用让位后的坐标，避免动画互相喂、来回抖
        val dragTargetIndex by remember(cards, selectedId, frozen, draggingId) {
            derivedStateOf {
                val from = cards.indexOfFirst { it.id == draggingId }
                val snapshot = frozen
                if (from < 0 || snapshot == null) return@derivedStateOf -1
                val anchor = snapshot[draggingId] ?: return@derivedStateOf -1
                // 每张卡都是整卡，落位按整高中心算
                val center = anchor.first + anchor.second / 2f + dragOffset
                var best = Float.MAX_VALUE
                var target = from
                cards.forEachIndexed { index, other ->
                    val bounds = snapshot[other.id] ?: return@forEachIndexed
                    val otherCenter = bounds.first + bounds.second / 2f
                    val distance = abs(otherCenter - center)
                    if (distance < best) {
                        best = distance
                        target = index
                    }
                }
                target
            }
        }

        // 目标顺序：拖动中用悬停位置，松手后等外部写回期间用 pendingOrder
        val movingOrder: List<CardRecord> = when {
            draggingIndex >= 0 && dragTargetIndex >= 0 && dragTargetIndex != draggingIndex ->
                cards.toMutableList().apply { add(dragTargetIndex, removeAt(draggingIndex)) }

            pendingOrder != null && pendingOrder != currentIds -> {
                val byId = cards.associateBy { it.id }
                pendingOrder.orEmpty().mapNotNull { byId[it] }
                    .takeIf { it.size == cards.size } ?: cards
            }

            else -> cards
        }
        val targetTops = if (movingOrder === cards) baseTops else topsFor(movingOrder)
        val shifting = draggingId != null || (pendingOrder != null && pendingOrder != currentIds)

        // 拖着卡片跨过一张卡就轻点一下，靠线性马达的短促“咔哒”给边界感
        LaunchedEffect(draggingId, dragTargetIndex) {
            if (draggingId != null && dragTargetIndex >= 0 && dragTargetIndex != draggingIndex) {
                WalletHaptics.tick(context)
            }
        }

        fun endDrag(id: String, cancelled: Boolean) {
            val from = cards.indexOfFirst { it.id == id }
            val target = if (cancelled) from else dragTargetIndex
            if (!cancelled) WalletHaptics.drop(context)
            draggingId = null
            dragOffset = 0f
            frozenBounds = null
            if (!cancelled && from >= 0 && target in cards.indices && target != from) {
                val order = cards.toMutableList().apply { add(target, removeAt(from)) }
                pendingOrder = order.map { it.id }
                onMove(from, target)
            } else {
                pendingOrder = null
            }
        }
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
                    val stackIndex = when {
                        !stacked -> 0f
                        // 拖动中的卡必须画在所有卡最上面，给一个远高于列表长度的值
                        dragging -> DragZIndex
                        expanded -> cards.size + 1f
                        else -> (index + 1).toFloat()
                    }
                    // 每一格都是整卡高度：堆叠靠负间距一张压一张，不再把卡裁成切片，
                    // 所以没有「撑高」过程，也就不需要裁剪，3D 翻转的投影与阴影能画到自身矩形之外
                    val visibleHeight = cardHeight
                    // 其它卡片按目标顺序让位：位移 = 目标 top - 当前 top，弹簧过渡形成穿插
                    val shiftTarget = if (dragging) {
                        0f
                    } else {
                        (targetTops[card.id] ?: 0f) - (baseTops[card.id] ?: 0f)
                    }
                    val shift by animateFloatAsState(
                        targetValue = shiftTarget,
                        animationSpec = if (reduceMotion) {
                            snap()
                        } else {
                            // 让位要利落：刚度拉高、阻尼接近 1，收得快又不回弹
                            spring(dampingRatio = 0.9f, stiffness = 1200f)
                        },
                        label = "card-shift"
                    )
                    // 拿起时的放大也做成动画，别在按下瞬间跳一格
                    val holdScale by animateFloatAsState(
                        targetValue = if (dragging) 1.025f else 1f,
                        animationSpec = if (reduceMotion) {
                            snap()
                        } else {
                            spring(dampingRatio = 0.7f, stiffness = 900f)
                        },
                        label = "card-hold"
                    )
                    // 手势闭包只以 card.id 为 key，endDrag 每次重组都会重建，用 State 拿到最新那个
                    val endDragLatest = rememberUpdatedState { cancelled: Boolean ->
                        endDrag(card.id, cancelled)
                    }
                    // 长按后没拖动就松手：不是排序，而是弹这张卡的操作菜单
                    val requestActionsLatest = rememberUpdatedState {
                        onRequestActions(card)
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(visibleHeight)
                            .zIndex(stackIndex)
                            // 常驻的图形层：拖动时只改数值，避免链结构变化打断进行中的手势
                            .graphicsLayer {
                                translationY = when {
                                    dragging -> dragOffset
                                    shifting -> shift
                                    else -> 0f
                                }
                                scaleX = holdScale
                                scaleY = holdScale
                            }
                            .onGloballyPositioned { coordinates ->
                                itemBounds[card.id] = coordinates.positionInParent().y to
                                    coordinates.size.height.toFloat()
                            }
                    ) {
                        WalletCardFace(
                            card = card,
                            imageFile = imageFile,
                            expanded = expanded,
                            onFlip = { WalletHaptics.tick(context) },
                            lifted = dragging,
                            onSelect = { if (stacked) select(card.id) },
                            onCollapse = { if (stacked) onExpandedChange(null) },
                            onEdit = { onEdit(card) },
                            cardHeight = cardHeight,
                            collapseOnTap = stacked,
                            showPhoto = showPhoto,
                            // 堆叠状态下任何一张卡都能长按拖动排序，包括展开的那张
                            dragHandle = if (stacked) {
                                Modifier.pointerInput(card.id) {
                                    // 累计位移：按住不动直接松手是「操作」，动过才是「排序」
                                    var travel = 0f
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            travel = 0f
                                            draggingId = card.id
                                            frozenBounds = itemBounds.toMap()
                                            dragOffset = 0f
                                            pendingOrder = null
                                            WalletHaptics.pickUp(context)
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            travel += abs(amount.x) + abs(amount.y)
                                            dragOffset += amount.y
                                        },
                                        onDragEnd = {
                                            if (travel <= viewConfiguration.touchSlop) {
                                                // 没挪动：退回原位，改弹操作菜单
                                                endDragLatest.value(true)
                                                requestActionsLatest.value()
                                            } else {
                                                endDragLatest.value(false)
                                            }
                                        },
                                        onDragCancel = { endDragLatest.value(true) }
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
