package com.cardsmanager.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletSpacing
import com.cardsmanager.app.ui.theme.palette
import com.cardsmanager.app.ui.theme.rememberReduceMotion
import java.io.File
import kotlin.math.abs

/** 折叠状态露出的名称条高度：名称 + 类别 + 右侧编辑按钮都要完整可见。 */
private val CollapsedRowHeight = 80.dp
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
    val reduceMotion = rememberReduceMotion()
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
        val itemPeek = if (stacked) CollapsedRowHeight.coerceAtMost(cardHeight) else cardHeight
        val stackSpacing = -StackOverlap

        Column(
            Modifier.fillMaxWidth().testTag("card_stack"),
            verticalArrangement = if (stacked) {
                Arrangement.spacedBy(stackSpacing)
            } else {
                Arrangement.spacedBy(WalletSpacing.sm)
            }
        ) {
            cards.forEachIndexed { index, card ->
                key(card.id) {
                    val expanded = if (stacked) card.id == selectedId else true
                    val viewportHeight by animateDpAsState(
                        targetValue = if (stacked && !expanded) itemPeek else cardHeight,
                        animationSpec = if (reduceMotion) {
                            snap()
                        } else {
                            spring(dampingRatio = 0.86f, stiffness = 360f)
                        },
                        label = "card-viewport"
                    )
                    val dragging = draggingId == card.id
                    // 收起动画落到名称条高度后才换成名称行，展开时立刻交还给卡面，
                    // 这样"从堆里滑出来"的裁剪动画仍然成立。
                    val showingRow = stacked && !expanded &&
                        viewportHeight <= itemPeek + 0.5.dp
                    val stackIndex = if (stacked) {
                        if (expanded) (cards.size + 1).toFloat() else (index + 1).toFloat()
                    } else {
                        0f
                    }
                    // 高度撑开过程中保持裁剪，卡片内容随露出的面积一点点显出来；
                    // 撑满后放开裁剪，让 3D 翻转的透视投影和阴影能画到自身矩形之外。
                    val settled = !stacked || viewportHeight >= cardHeight - 0.5.dp

                    Column(
                        Modifier
                            .zIndex(if (dragging) cards.size + 2f else stackIndex)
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
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(if (stacked) viewportHeight else cardHeight)
                                .then(if (settled || showingRow) Modifier else Modifier.clipToBounds())
                        ) {
                            if (showingRow) {
                                StackedCardRow(
                                    card = card,
                                    onOpen = { toggle(card.id) },
                                    onEdit = { onEdit(card) },
                                    dragModifier = Modifier.pointerInput(card.id) {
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
                                )
                            } else {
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
                                    stackLabel = if (stacked && expanded && card.frontImage != null) {
                                        card.name
                                    } else {
                                        null
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                        // 顶部锚定：撑开时卡片向下延展，内容不会跟着高度变化被推来推去
                                        .wrapContentHeight(Alignment.Top, unbounded = true)
                                        .requiredHeight(cardHeight)
                                )
                            }
                            if (stacked && expanded && cards.size > 1) {
                                NextCardHandle(
                                    nextId = cards[(index + 1) % cards.size].id,
                                    onSelect = ::select,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                        }
                    }
                    if (stacked && expanded && index < cards.lastIndex) {
                        Spacer(Modifier.height(StackOverlap * 2))
                    }
                }
            }
        }
    }
}

/** 折叠态：完整露出名称、类别和右侧编辑按钮，长按可拖动排序。 */
@Composable
private fun StackedCardRow(
    card: CardRecord,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    dragModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    val palette = card.theme.palette()
    val shape = RoundedCornerShape(WalletDimens.cardRadius)
    Row(
        modifier
            .fillMaxWidth()
            .height(CollapsedRowHeight)
            .clip(shape)
            .background(Brush.linearGradient(palette.gradient))
            .border(WalletDimens.hairline, palette.border, shape)
            .clickable(role = Role.Button, onClickLabel = "展开卡片", onClick = onOpen)
            .then(dragModifier)
            .testTag("card_row_${card.id}")
            .semantics(mergeDescendants = true) {
                contentDescription = "卡片 ${card.name}，轻点展开，长按拖动排序"
            }
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WalletSpacing.sm)
    ) {
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = card.name.ifBlank { "未命名卡片" },
                color = palette.onCard,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = card.category.label,
                color = palette.onCardSecondary,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .background(palette.badgeFill, CircleShape)
                    .border(WalletDimens.hairline, palette.border, CircleShape)
                    .padding(horizontal = 9.dp, vertical = 2.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(WalletDimens.touchTarget)
                .testTag("card_row_edit")
                .clickable(role = Role.Button, onClickLabel = "编辑卡片", onClick = onEdit)
                .semantics { contentDescription = "编辑卡片" },
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(34.dp)
                    .background(
                        if (palette.isLight) {
                            Color.White.copy(alpha = 0.72f)
                        } else {
                            Color.Black.copy(alpha = 0.32f)
                        },
                        CircleShape
                    )
                    .border(WalletDimens.hairline, palette.border, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = palette.onCard,
                    modifier = Modifier.size(17.dp)
                )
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

