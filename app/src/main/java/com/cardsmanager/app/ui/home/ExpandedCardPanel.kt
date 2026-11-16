package com.cardsmanager.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.ui.components.GlassSurface
import com.cardsmanager.app.ui.theme.WalletDanger
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletDivider
import com.cardsmanager.app.ui.theme.WalletTextPrimary
import com.cardsmanager.app.ui.theme.WalletTextSecondary

@Composable
fun ExpandedCardPanel(
    card: CardRecord,
    onBarcode: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val info = listOf("类别" to card.category.label, "卡号" to card.cardNumber,
        "持有人" to card.holder, "有效期" to card.validUntil, "备注" to card.notes)
        .mapNotNull { (label, value) -> value?.takeIf { it.isNotBlank() }?.let { label to it } }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassSurface(Modifier.fillMaxWidth().height(WalletDimens.actionBarHeight)) {
            Row(Modifier.fillMaxWidth().align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically) {
                val actions = listOf(
                    Triple("条码", Icons.Rounded.QrCode, onBarcode),
                    Triple("复制卡号", Icons.Rounded.ContentCopy, onCopy),
                    Triple("编辑", Icons.Rounded.Edit, onEdit),
                    Triple("删除", Icons.Rounded.Delete, onDelete)
                )
                val tags = listOf("action_barcode", "action_copy", "action_edit", "action_delete")
                actions.forEachIndexed { index, (label, icon, action) ->
                    val tint = when {
                        index == 3 -> WalletDanger
                        index < 2 && card.cardNumber.isNullOrBlank() -> WalletTextSecondary
                        else -> WalletTextPrimary
                    }
                    Column(Modifier.weight(1f).height(WalletDimens.touchTarget).testTag(tags[index])
                        .clickable(role = Role.Button, onClickLabel = label, onClick = action),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                        Icon(icon, null, Modifier.size(22.dp), tint = tint)
                        Text(label, color = tint, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        GlassSurface(Modifier.fillMaxWidth()) {
            SelectionContainer {
                Column(Modifier.fillMaxWidth()) {
                    if (info.isEmpty()) Text("暂无更多信息", Modifier.padding(16.dp),
                        color = WalletTextSecondary, style = MaterialTheme.typography.bodyMedium)
                    info.forEachIndexed { index, (label, value) ->
                        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = WalletDivider)
                        if (label == "备注") {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(label, color = WalletTextSecondary, style = MaterialTheme.typography.bodyMedium)
                                Text(value, color = WalletTextPrimary,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp))
                            }
                        } else {
                            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text(label, Modifier.width(56.dp), color = WalletTextSecondary,
                                    style = MaterialTheme.typography.bodyMedium)
                                Text(value, Modifier.weight(1f), color = WalletTextPrimary,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp))
                            }
                        }
                    }
                }
            }
        }
    }
}
