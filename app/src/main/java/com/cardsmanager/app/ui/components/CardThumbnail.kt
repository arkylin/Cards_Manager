package com.cardsmanager.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CardMembership
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.model.CardCategory
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.ui.theme.palette
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.util.rememberCardImage
import java.io.File

internal val CardCategory.icon: ImageVector
    get() = when (this) {
        CardCategory.MEMBERSHIP -> Icons.Rounded.CardMembership
        CardCategory.TICKET -> Icons.Rounded.ConfirmationNumber
        CardCategory.PAYMENT -> Icons.Rounded.CreditCard
        CardCategory.ID -> Icons.Rounded.Badge
        CardCategory.OTHER -> Icons.Rounded.Style
    }

@Composable
fun CardThumbnail(card: CardRecord, modifier: Modifier = Modifier) {
    val palette = card.theme.palette()
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(palette.avatarFill)
            .border(WalletDimens.hairline, palette.border, CircleShape)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        if (card.name.isBlank()) {
            Icon(card.category.icon, contentDescription = null, tint = palette.onCard)
        } else {
            val firstCharacter = String(Character.toChars(card.name.codePointAt(0)))
            Text(firstCharacter, style = MaterialTheme.typography.titleLarge, color = palette.onCard)
        }
    }
}

@Composable
internal fun BoxScope.CardBackground(
    card: CardRecord,
    imageFile: (String?) -> File?,
    showPhoto: Boolean = true,
    // 按卡片实际显示宽度解码即可，没必要为了 100dp 的切片解一张 1600px 的大图
    maxEdge: Int = 1600
) {
    val palette = card.theme.palette()
    // 关掉卡面照片时连解码都跳过，几十张卡滚动也不会反复读图
    val image = if (showPhoto) {
        rememberCardImage(imageFile(card.frontImage), maxEdge = maxEdge, crop = card.frontCrop)
    } else {
        null
    }
    Box(
        Modifier
            .matchParentSize()
            .background(Brush.linearGradient(palette.gradient))
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High
            )
            val scrim = if (palette.isLight) {
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color.Transparent,
                        0.68f to Color.Transparent,
                        1f to Color.White.copy(alpha = 0.55f)
                    )
                )
            } else {
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color.Transparent,
                        0.68f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.55f)
                    )
                )
            }
            Box(Modifier.matchParentSize().background(scrim))
        }
    }
}
