package com.cardsmanager.app.ui.detail

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CardMembership
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardsmanager.app.model.CardCategory
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.ui.theme.WalletDanger
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletDivider
import com.cardsmanager.app.ui.theme.WalletScrim
import com.cardsmanager.app.ui.theme.WalletSurface
import com.cardsmanager.app.ui.theme.WalletSurfaceHigh
import com.cardsmanager.app.ui.theme.WalletTextSecondary
import com.cardsmanager.app.ui.theme.WalletTextTertiary
import com.cardsmanager.app.ui.theme.palette
import com.cardsmanager.app.ui.util.rememberCardImage
import java.io.File

@Composable
fun CardDetailScreen(
    card: CardRecord,
    imageFile: (String?) -> File?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var showBack by rememberSaveable(card.id) { mutableStateOf(false) }
    var showDelete by rememberSaveable(card.id) { mutableStateOf(false) }
    val angle by animateFloatAsState(if (showBack) 180f else 0f,
        animationSpec = tween(420, easing = FastOutSlowInEasing), label = "card-flip")
    val backVisible = angle >= 90f
    val palette = card.theme.palette()
    val frontImage = rememberCardImage(imageFile(card.frontImage), 1440)
    val backImage = rememberCardImage(imageFile(card.backImage), 1440)
    val image = if (backVisible) backImage else frontImage
    val categoryIcon = when (card.category) {
        CardCategory.MEMBERSHIP -> Icons.Rounded.CardMembership
        CardCategory.TICKET -> Icons.Rounded.ConfirmationNumber
        CardCategory.PAYMENT -> Icons.Rounded.CreditCard
        CardCategory.ID -> Icons.Rounded.Badge
        CardCategory.OTHER -> Icons.Rounded.Style
    }
    val info = listOf(
        "类别" to card.category.label,
        "卡号" to card.cardNumber,
        "持有人" to card.holder,
        "有效期" to card.validUntil,
        "备注" to card.notes
    ).mapNotNull { (label, value) -> value?.takeIf { it.isNotBlank() }?.let { label to it } }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = WalletDimens.screenPadding)) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)
                .size(40.dp).background(WalletSurfaceHigh, CircleShape)) {
                Icon(Icons.Rounded.ArrowBackIosNew, "返回", Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurface)
            }
            Text("卡片详情", Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = onEdit, modifier = Modifier.align(Alignment.CenterEnd)
                .testTag("detail_edit").size(40.dp).background(WalletSurfaceHigh, CircleShape)) {
                Icon(Icons.Rounded.Edit, "编辑卡片", Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurface)
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = WalletDimens.screenPadding).padding(top = 24.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.fillMaxWidth().height(300.dp).testTag("detail_card")
                .semantics { stateDescription = if (backVisible) "背面" else "正面" }
                .clickable(role = Role.Button, onClickLabel = "翻转卡片") { showBack = !showBack }
                .graphicsLayer { rotationY = angle; cameraDistance = 12 * density }
                .clip(RoundedCornerShape(WalletDimens.cardRadius))) {
                Box(Modifier.fillMaxSize().graphicsLayer { rotationY = if (backVisible) 180f else 0f }
                    .background(Brush.linearGradient(palette.gradient))) {
                    if (image != null) Image(image, if (backVisible) "卡片背面" else "卡片正面",
                        Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    if (backVisible) {
                        if (image == null) Column(Modifier.align(Alignment.Center).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Icon(categoryIcon, null, Modifier.size(56.dp), tint = palette.onCardSecondary)
                            Text("背面照片未添加", color = palette.onCard,
                                style = MaterialTheme.typography.titleMedium)
                        }
                    } else {
                        Box(Modifier.fillMaxSize().background(
                            Brush.verticalGradient(listOf(Color.Transparent, WalletScrim))))
                        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(card.category.label, Modifier.background(WalletScrim, CircleShape)
                                    .padding(horizontal = 12.dp, vertical = 6.dp), color = palette.onCard,
                                    style = MaterialTheme.typography.labelMedium)
                                Icon(categoryIcon, null, Modifier.size(30.dp), tint = palette.onCardSecondary)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(card.name, color = palette.onCard, style = MaterialTheme.typography.headlineMedium,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                card.maskedNumber?.let { number ->
                                    Text(number, color = palette.onCardSecondary, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
            Text("轻点卡片翻面", Modifier.align(Alignment.CenterHorizontally),
                color = WalletTextTertiary, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp))
            Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(20.dp))
                .background(WalletSurface)) {
                if (info.isEmpty()) Text("暂无更多信息", Modifier.padding(20.dp),
                    color = WalletTextSecondary, style = MaterialTheme.typography.bodyMedium)
                info.forEachIndexed { index, (label, value) ->
                    if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = WalletDivider)
                    if (label == "备注") Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(label, color = WalletTextSecondary, style = MaterialTheme.typography.bodyMedium)
                        Text(value, color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp))
                    } else Row(Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(label, Modifier.width(56.dp), color = WalletTextSecondary,
                            style = MaterialTheme.typography.bodyMedium)
                        Text(value, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp))
                    }
                }
            }
            TextButton(onClick = { showDelete = true },
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("detail_delete")
                    .semantics { contentDescription = "删除卡片" },
                colors = ButtonDefaults.textButtonColors(contentColor = WalletDanger)) {
                Icon(Icons.Rounded.Delete, null, Modifier.size(20.dp))
                Text("删除卡片", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    if (showDelete) AlertDialog(
        onDismissRequest = { showDelete = false },
        containerColor = WalletSurface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = WalletTextSecondary,
        title = { Text("删除这张卡片？", style = MaterialTheme.typography.titleLarge) },
        text = { Text("删除后将同时移除本机保存的卡面照片，且无法恢复。", style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = { showDelete = false; onDelete() },
                colors = ButtonDefaults.textButtonColors(contentColor = WalletDanger)) { Text("删除") }
        },
        dismissButton = { TextButton(onClick = { showDelete = false }) { Text("取消") } }
    )
}
