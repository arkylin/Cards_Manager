package com.cardsmanager.app.ui.form

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CardMembership
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardsmanager.app.model.CardCategory
import com.cardsmanager.app.model.CardDraft
import com.cardsmanager.app.model.CardTheme
import com.cardsmanager.app.model.ImageSlot
import com.cardsmanager.app.ui.theme.WalletAccent
import com.cardsmanager.app.ui.theme.WalletAccentButton
import com.cardsmanager.app.ui.theme.WalletDanger
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletDivider
import com.cardsmanager.app.ui.theme.WalletScrim
import com.cardsmanager.app.ui.theme.WalletSurface
import com.cardsmanager.app.ui.theme.WalletSurfaceHigh
import com.cardsmanager.app.ui.theme.WalletTextSecondary
import com.cardsmanager.app.ui.theme.palette
import com.cardsmanager.app.ui.util.rememberCardImage
import java.io.File

@Composable
fun CardFormScreen(
    draft: CardDraft,
    imageFile: (String?) -> File?,
    saving: Boolean,
    importing: Boolean,
    onDraftChange: (CardDraft) -> Unit,
    onPickGallery: (ImageSlot) -> Unit,
    onOpenCamera: (ImageSlot) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit
) {
    val title = if (draft.isEditing) "编辑卡片" else "添加卡片"
    val canSave = !saving && !importing
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = WalletDimens.screenPadding)) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)
                .size(40.dp).background(WalletSurfaceHigh, CircleShape)) {
                Icon(Icons.Rounded.ArrowBackIosNew, "返回", Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurface)
            }
            Text(title, Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onSave, enabled = canSave, modifier = Modifier.align(Alignment.CenterEnd),
                colors = ButtonDefaults.textButtonColors(contentColor = WalletAccent)) {
                Text("保存", style = MaterialTheme.typography.labelLarge)
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = WalletDimens.screenPadding).padding(top = 16.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 30.sp, lineHeight = 36.sp),
                fontWeight = FontWeight.Bold)
            FormCardPreview(draft, imageFile)
            FormSectionTitle("卡片信息")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(WalletSurface)) {
                FormTextField("名称", draft.name, "例如：星巴克会员卡", Modifier.testTag("form_name"),
                    error = draft.nameError) { value ->
                    onDraftChange(draft.copy(name = value,
                        nameError = if (value.isNotBlank()) null else draft.nameError))
                }
                HorizontalDivider(color = WalletDivider)
                Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("类别", Modifier.padding(horizontal = 16.dp), color = WalletTextSecondary,
                        style = MaterialTheme.typography.bodyMedium)
                    Row(Modifier.selectableGroup().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CardCategory.entries.forEach { category ->
                            val selected = draft.category == category
                            Box(Modifier.clip(CircleShape)
                                .background(if (selected) WalletAccent.copy(alpha = 0.25f) else WalletSurfaceHigh)
                                .selectable(selected, role = Role.RadioButton,
                                    onClick = { onDraftChange(draft.copy(category = category)) })
                                .padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text(category.label, style = MaterialTheme.typography.bodyMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else WalletTextSecondary)
                            }
                        }
                    }
                }
                HorizontalDivider(color = WalletDivider)
                FormTextField("卡号", draft.cardNumber, "卡号或会员编号") {
                    onDraftChange(draft.copy(cardNumber = it))
                }
                HorizontalDivider(color = WalletDivider)
                FormTextField("持有人", draft.holder, "持卡人姓名") {
                    onDraftChange(draft.copy(holder = it))
                }
                HorizontalDivider(color = WalletDivider)
                FormTextField("有效期", draft.validUntil, "例如 2027-12-31 或 永久") {
                    onDraftChange(draft.copy(validUntil = it))
                }
                HorizontalDivider(color = WalletDivider)
                FormTextField("备注", draft.notes, "添加备注信息", multiline = true) {
                    onDraftChange(draft.copy(notes = it))
                }
            }
            FormSectionTitle("卡片图片")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(WalletSurface)) {
                ImageSlot.entries.forEachIndexed { index, slot ->
                    val front = slot == ImageSlot.FRONT
                    val label = if (front) "正面" else "背面"
                    val bitmap = rememberCardImage(imageFile(if (front) draft.frontImage else draft.backImage), 240)
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.width(64.dp).height(44.dp).clip(RoundedCornerShape(8.dp))
                            .background(Brush.linearGradient(draft.theme.palette().gradient)), Alignment.Center) {
                            if (bitmap != null) Image(bitmap, "卡片${label}缩略图", Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop)
                            else Icon(formCategoryIcon(draft.category), null, tint = draft.theme.palette().onCard)
                        }
                        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { onOpenCamera(slot) }, enabled = !importing,
                            modifier = Modifier.testTag(if (front) "form_camera_front" else "form_camera_back"),
                            shape = CircleShape, colors = ButtonDefaults.textButtonColors(
                                containerColor = WalletSurfaceHigh, contentColor = MaterialTheme.colorScheme.onSurface)) {
                            Icon(Icons.Rounded.AddAPhoto, null, Modifier.size(16.dp))
                            Text("拍照", Modifier.padding(start = 4.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                        TextButton(onClick = { onPickGallery(slot) }, enabled = !importing,
                            modifier = Modifier.testTag(if (front) "form_gallery_front" else "form_gallery_back"),
                            shape = CircleShape, colors = ButtonDefaults.textButtonColors(
                                containerColor = WalletSurfaceHigh, contentColor = MaterialTheme.colorScheme.onSurface)) {
                            Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(16.dp))
                            Text("相册", Modifier.padding(start = 4.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (index == 0) HorizontalDivider(color = WalletDivider)
                }
            }
            if (importing) LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp),
                color = WalletAccent, trackColor = WalletSurfaceHigh)
            FormSectionTitle("卡面主题")
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
                CardTheme.entries.forEach { theme ->
                    val selected = draft.theme == theme
                    Box(Modifier.size(48.dp).selectable(selected, role = Role.RadioButton,
                        onClick = { onDraftChange(draft.copy(theme = theme)) })
                        .semantics { contentDescription = theme.label }, Alignment.Center) {
                        Box(Modifier.size(40.dp).clip(CircleShape)
                            .background(Brush.linearGradient(theme.palette().gradient))
                            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onPrimary, CircleShape)
                                else Modifier), Alignment.Center) {
                            if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(54.dp).testTag("form_save")
                .semantics { contentDescription = "保存卡片" }
                .clip(RoundedCornerShape(16.dp))
                .background(if (canSave) Brush.linearGradient(listOf(WalletAccentButton, CardTheme.VIOLET.palette().gradient[1]))
                    else Brush.linearGradient(listOf(WalletSurfaceHigh, WalletSurfaceHigh)))
                .clickable(enabled = canSave, role = Role.Button, onClick = onSave), Alignment.Center) {
                if (saving) CircularProgressIndicator(Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                else Text("保存卡片", style = MaterialTheme.typography.labelLarge,
                    color = if (canSave) MaterialTheme.colorScheme.onPrimary else WalletTextSecondary)
            }
        }
    }
}

@Composable
private fun FormSectionTitle(title: String) {
    Text(title, Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun FormTextField(
    label: String,
    value: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    multiline: Boolean = false,
    onValueChange: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = WalletTextSecondary, style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(value = value, onValueChange = onValueChange,
            modifier = modifier.fillMaxWidth(), singleLine = !multiline, minLines = if (multiline) 3 else 1,
            placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium) },
            textStyle = MaterialTheme.typography.bodyLarge,
            keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Text),
            isError = error != null, shape = RoundedCornerShape(WalletDimens.controlRadius),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = WalletSurfaceHigh, unfocusedContainerColor = WalletSurfaceHigh,
                errorContainerColor = WalletSurfaceHigh, focusedBorderColor = WalletDivider,
                unfocusedBorderColor = WalletDivider, errorBorderColor = WalletDanger,
                cursorColor = WalletAccent, errorCursorColor = WalletAccent,
                focusedPlaceholderColor = WalletTextSecondary, unfocusedPlaceholderColor = WalletTextSecondary))
        if (error != null) Text(error, color = WalletDanger, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun FormCardPreview(draft: CardDraft, imageFile: (String?) -> File?) {
    val palette = draft.theme.palette()
    val image = rememberCardImage(imageFile(draft.frontImage), 720)
    Box(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(WalletDimens.cardRadius))
        .background(Brush.linearGradient(palette.gradient))) {
        if (image != null) Image(image, "卡片正面预览", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, WalletScrim))))
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text(draft.category.label, Modifier.background(WalletScrim, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp), color = palette.onCard,
                    style = MaterialTheme.typography.labelMedium)
                Icon(formCategoryIcon(draft.category), null, tint = palette.onCardSecondary)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(draft.name.ifBlank { "卡片名称" }, color = palette.onCard,
                    style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (draft.cardNumber.isNotBlank()) Text("•••• ${draft.cardNumber.trim().takeLast(4)}",
                    color = palette.onCardSecondary, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private fun formCategoryIcon(category: CardCategory) = when (category) {
    CardCategory.MEMBERSHIP -> Icons.Rounded.CardMembership
    CardCategory.TICKET -> Icons.Rounded.ConfirmationNumber
    CardCategory.PAYMENT -> Icons.Rounded.CreditCard
    CardCategory.ID -> Icons.Rounded.Badge
    CardCategory.OTHER -> Icons.Rounded.Style
}
