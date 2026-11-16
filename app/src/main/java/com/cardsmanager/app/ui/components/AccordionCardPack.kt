package com.cardsmanager.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.ui.home.ExpandedCardPanel
import com.cardsmanager.app.ui.theme.WalletDimens
import androidx.compose.ui.graphics.Color
import java.io.File

@Composable
fun AccordionCardPack(
    cards: List<CardRecord>,
    imageFile: (String?) -> File?,
    expandedCardId: String?,
    onExpandedChange: (String?) -> Unit,
    onCopy: (CardRecord) -> Unit,
    onEdit: (CardRecord) -> Unit,
    onDelete: (CardRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedId = cards.firstOrNull { it.id == expandedCardId }?.id ?: cards.firstOrNull()?.id
    var flipped by remember(selectedId) { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    fun select(id: String) {
        flipped = false
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onExpandedChange(id)
    }
    fun flip() {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        flipped = !flipped
    }
    Column(modifier.testTag("card_stack"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        cards.forEachIndexed { index, card ->
            key(card.id) {
                val expanded = card.id == selectedId
                val viewportHeight by animateDpAsState(
                    if (expanded) WalletDimens.cardHeight else WalletDimens.cardPeek,
                    animationSpec = tween(280), label = "card-viewport"
                )
                Column {
                    Box(Modifier.fillMaxWidth().height(viewportHeight).clipToBounds()) {
                        WalletCardFace(
                            card, imageFile, expanded && flipped,
                            onFlip = { if (expanded) flip() else select(card.id) },
                            modifier = Modifier.fillMaxWidth()
                                .wrapContentHeight(Alignment.Top, unbounded = true)
                                .requiredHeight(WalletDimens.cardHeight)
                        )
                        if (expanded) {
                            val nextId = cards[(index + 1) % cards.size].id
                            Box(
                                Modifier.align(Alignment.BottomCenter).size(72.dp, WalletDimens.touchTarget)
                                    .pointerInput(card.id, nextId) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false,
                                                pass = PointerEventPass.Initial)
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
                                                        horizontal > viewConfiguration.touchSlop) break
                                                    dragging = distance > viewConfiguration.touchSlop
                                                }
                                                if (dragging) change.consume()
                                            }
                                            if (released && dragging && distance >= 60.dp.toPx()) select(nextId)
                                        }
                                    }
                                    .clickable(role = Role.Button, onClickLabel = "下一张卡片") { select(nextId) }
                                    .semantics { contentDescription = "下拉切换下一张卡片" },
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                GlassSurface(Modifier.padding(bottom = 6.dp).size(44.dp, 12.dp), shape = CircleShape, fill = Color.Black.copy(alpha = 0.25f)) {
                                    Box(Modifier.align(Alignment.Center).size(24.dp, 3.dp)
                                        .background(Color.White.copy(alpha = 0.55f), CircleShape))
                                }
                            }
                        }
                    }
                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically(tween(280)) + fadeIn(tween(280)),
                        exit = shrinkVertically(tween(280)) + fadeOut(tween(280))
                    ) {
                        ExpandedCardPanel(card = card, onBarcode = { flip() },
                            onCopy = { onCopy(card) }, onEdit = { onEdit(card) }, onDelete = { onDelete(card) },
                            modifier = Modifier.padding(top = 10.dp))
                    }
                }
            }
        }
    }
}
