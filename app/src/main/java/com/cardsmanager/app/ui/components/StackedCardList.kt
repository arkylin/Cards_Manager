package com.cardsmanager.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.ui.theme.WalletDimens
import java.io.File

@Composable
fun StackedCardList(
    cards: List<CardRecord>,
    imageFile: (String?) -> File?,
    onCardClick: (CardRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val stackHeight = if (cards.isEmpty()) 0.dp else {
        WalletDimens.cardHeight + WalletDimens.cardPeek * (cards.size - 1)
    }
    Box(modifier.verticalScroll(rememberScrollState())) {
        Box(
            Modifier.padding(
                start = WalletDimens.screenPadding,
                end = WalletDimens.screenPadding,
                top = WalletDimens.itemSpacing,
                bottom = WalletDimens.sectionSpacing
            ).fillMaxWidth().height(stackHeight)
        ) {
            cards.forEachIndexed { index, card ->
                key(card.id) {
                    StackedCard(
                        card = card,
                        imageFile = imageFile,
                        onClick = { onCardClick(card) },
                        modifier = Modifier.offset(y = WalletDimens.cardPeek * index)
                            .zIndex((cards.size - index).toFloat())
                    )
                }
            }
        }
    }
}
