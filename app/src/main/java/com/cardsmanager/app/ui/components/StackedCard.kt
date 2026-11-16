package com.cardsmanager.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.palette
import java.io.File

@Composable
fun StackedCard(
    card: CardRecord,
    imageFile: (String?) -> File?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = card.theme.palette()
    val shape = RoundedCornerShape(WalletDimens.cardRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "card-press")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(WalletDimens.cardHeight)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
            .testTag("card_${card.id}")
            .semantics(mergeDescendants = true) { contentDescription = "卡片 ${card.name}" }
    ) {
        CardBackground(card, imageFile)
        Icon(
            imageVector = card.category.icon,
            contentDescription = null,
            tint = palette.onCard.copy(alpha = 0.10f),
            modifier = Modifier.align(Alignment.BottomEnd)
                .padding(WalletDimens.itemSpacing).size(120.dp)
        )
        Column(
            modifier = Modifier.align(Alignment.TopStart)
                .padding(WalletDimens.screenPadding)
                .fillMaxWidth().padding(end = 58.dp)
        ) {
            Text(
                text = card.name,
                style = MaterialTheme.typography.titleLarge,
                color = palette.onCard,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = card.category.label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.onCard,
                modifier = Modifier.padding(top = WalletDimens.itemSpacing)
                    .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(WalletDimens.controlRadius))
                    .padding(horizontal = WalletDimens.itemSpacing, vertical = 4.dp)
            )
        }
        CardThumbnail(
            card,
            Modifier.align(Alignment.TopEnd).padding(WalletDimens.screenPadding)
        )
        card.maskedNumber?.let { number ->
            Text(
                text = number,
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.5.sp),
                color = palette.onCardSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart)
                    .padding(WalletDimens.screenPadding)
                    .fillMaxWidth().padding(end = 58.dp)
            )
        }
    }
}
