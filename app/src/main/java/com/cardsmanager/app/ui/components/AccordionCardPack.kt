package com.cardsmanager.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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
import com.cardsmanager.app.ui.theme.rememberReduceMotion
import java.io.File

@Composable
fun AccordionCardPack(
    cards: List<CardRecord>,
    imageFile: (String?) -> File?,
    expandedCardId: String?,
    onExpandedChange: (String?) -> Unit,
    onEdit: (CardRecord) -> Unit,
    modifier: Modifier = Modifier,
    stacked: Boolean = true
) {
    val reduceMotion = rememberReduceMotion()
    val haptics = LocalHapticFeedback.current
    val selectedId = cards.firstOrNull { it.id == expandedCardId }?.id ?: cards.firstOrNull()?.id

    fun select(id: String) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onExpandedChange(id)
    }

    BoxWithConstraints(modifier) {
        val cardHeight = maxWidth / WalletDimens.cardAspectRatio
        val collapsedRowHeight = 64.dp
        val overlap = 16.dp
        val stackSpacing = -overlap
        val itemPeek = if (stacked) collapsedRowHeight.coerceAtMost(cardHeight) else cardHeight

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
                    val lastCard = stacked && index == cards.lastIndex
                    val fullHeight = expanded || lastCard
                    val viewportHeight by animateDpAsState(
                        targetValue = if (stacked && !fullHeight) itemPeek else cardHeight,
                        animationSpec = if (reduceMotion) {
                            snap()
                        } else {
                            spring(dampingRatio = 0.86f, stiffness = 360f)
                        },
                        label = "card-viewport"
                    )
                    val stackIndex = if (stacked) {
                        if (expanded) (cards.size + 1).toFloat() else (index + 1).toFloat()
                    } else {
                        0f
                    }
                    // 撑开进度：折叠态 0、完全展开 1。卡面显形跟着这个进度走，
                    // 这样视觉顺序是"卡片从堆里往上滑出来"，而不是先显示再被顶开。
                    val revealTarget = if (!stacked || fullHeight) 1f else 0f
                    val reveal by animateFloatAsState(
                        targetValue = revealTarget,
                        animationSpec = if (reduceMotion) {
                            snap()
                        } else {
                            // 比高度动画略快一点收尾，滑出的末尾不会显得拖沓
                            tween(durationMillis = 220, easing = FastOutSlowInEasing)
                        },
                        label = "card-reveal"
                    )

                    Column(Modifier.zIndex(stackIndex)) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(if (stacked) viewportHeight else cardHeight)
                                // 折叠时靠裁剪只露出顶部名称行；展开后卡片要做 3D 翻转，
                                // 透视投影与阴影都会溢出自身矩形，继续裁剪会出现硬边、卡片边角被切。
                                .then(if (fullHeight) Modifier else Modifier.clipToBounds())
                        ) {
                            WalletCardFace(
                                card = card,
                                imageFile = imageFile,
                                expanded = expanded,
                                onFlip = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                onSelect = { if (stacked) select(card.id) },
                                onEdit = { onEdit(card) },
                                cardHeight = cardHeight,
                                reveal = reveal,
                                stackLabel = if (stacked && fullHeight && card.frontImage != null) card.name else null,
                                modifier = Modifier.fillMaxWidth()
                                    // 顶部锚定：撑开时卡片向下延展，内容不会跟着高度变化被推来推去
                                    .wrapContentHeight(Alignment.Top, unbounded = true)
                                    .requiredHeight(cardHeight)
                            )
                            if (stacked && !fullHeight && card.frontImage != null) {
                                StackCardName(
                                    name = card.name,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 12.dp, top = 10.dp)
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
                        Spacer(Modifier.height(overlap * 2))
                    }
                }
            }
        }
    }
}

@Composable
private fun StackCardName(name: String, modifier: Modifier = Modifier) {
    val colors = LocalWalletColors.current
    Text(
        text = name.ifBlank { "未命名卡片" },
        color = colors.textPrimary,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface.copy(alpha = 0.90f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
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
                        val horizontal = kotlin.math.abs(change.position.x - down.position.x)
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
