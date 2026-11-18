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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.model.CardCategory
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.ui.theme.palette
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
            .background(Color.White.copy(alpha = 0.12f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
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
internal fun BoxScope.CardBackground(card: CardRecord, imageFile: (String?) -> File?) {
    val palette = card.theme.palette()
    val image = rememberCardImage(imageFile(card.frontImage), maxEdge = 720)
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
                contentScale = ContentScale.Crop
            )
        }
        Box(
            Modifier.matchParentSize().drawWithCache {
                val glow = Brush.radialGradient(
                    colors = listOf(palette.glow.copy(alpha = 0.42f), Color.Transparent),
                    center = Offset(size.width, 0f),
                    radius = size.width * 0.90f
                )
                val legibility = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color.Transparent,
                        0.40f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.66f)
                    )
                )
                val topScrim = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color.Black.copy(alpha = 0.38f),
                        0.32f to Color.Black.copy(alpha = 0.18f),
                        0.56f to Color.Transparent
                    )
                )
                val sheen = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = if (image != null) 0.10f else 0.08f), Color.Transparent),
                    start = Offset.Zero,
                    end = Offset(size.width * 0.8f, size.height * 0.7f)
                )
                onDrawBehind {
                    drawRect(glow)
                    drawRect(sheen)
                    drawRect(topScrim)
                    drawRect(legibility)
                }
            }
        )
    }
}
