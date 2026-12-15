@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cardsmanager.app.ui.form

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.model.CardCategory
import com.cardsmanager.app.model.CardDraft
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.model.CardTheme
import com.cardsmanager.app.model.ImageSlot
import com.cardsmanager.app.ui.components.CardViewerTarget
import com.cardsmanager.app.ui.components.LocalCardViewerHost
import com.cardsmanager.app.ui.components.ChoiceChip
import com.cardsmanager.app.ui.components.GroupedSurface
import com.cardsmanager.app.ui.components.ListDivider
import com.cardsmanager.app.ui.components.ScrollEdgeScrim
import com.cardsmanager.app.ui.components.SectionHeader
import com.cardsmanager.app.ui.components.WalletBackdrop
import com.cardsmanager.app.ui.components.WalletDialog
import com.cardsmanager.app.ui.components.WalletTextField
import com.cardsmanager.app.ui.components.WalletToolbar
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletShapes
import com.cardsmanager.app.ui.theme.WalletSpacing
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.rememberReduceMotion
import com.cardsmanager.app.ui.theme.palette
import com.cardsmanager.app.ui.util.rememberCardImage
import java.io.File
import kotlinx.coroutines.delay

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
    onSave: () -> Unit,
    onCropImage: (ImageSlot) -> Unit = {},
    onRecognizeImage: (ImageSlot) -> Unit = {},
    onDelete: (() -> Unit)? = null
) {
    val colors = LocalWalletColors.current
    val context = LocalContext.current
    var confirmDelete by remember(draft.id) { mutableStateOf(false) }
    val title = if (draft.isEditing) "编辑卡片" else "添加卡片"
    val supporting = if (draft.isEditing) {
        "修改会立即写回本机加密存储。"
    } else {
        "拍摄或导入卡面，再把常用信息保存在本机。"
    }
    val canSave = !saving && !importing
    val viewerHost = LocalCardViewerHost.current
    val formScrollState = rememberScrollState()
    val density = LocalDensity.current
    val nameFocusRequester = remember { FocusRequester() }
    val nameBringIntoViewRequester = remember { BringIntoViewRequester() }
    val toolbarTitle by remember(formScrollState, density) {
        derivedStateOf {
            if (formScrollState.value > with(density) { 72.dp.roundToPx() }) title else null
        }
    }

    LaunchedEffect(draft.nameError) {
        if (draft.nameError != null) {
            runCatching { nameFocusRequester.requestFocus() }
            delay(90)
            runCatching { nameBringIntoViewRequester.bringIntoView() }
            delay(100)
            val toolbarClearance = with(density) { 72.dp.roundToPx() }
            formScrollState.animateScrollTo(
                (formScrollState.value - toolbarClearance).coerceAtLeast(0)
            )
        }
    }

    WalletBackdrop(
        backdropActive = !formScrollState.isScrollInProgress,
        overlay = {
            // 上层遮罩盖住状态栏高度，滚动内容从它下面穿过，状态栏和工具栏连成一片
            ScrollEdgeScrim(Modifier.align(Alignment.TopCenter))
            WalletToolbar(
                onBack = onBack,
                title = toolbarTitle,
                actionText = if (saving) "保存中" else "保存",
                onAction = onSave,
                actionEnabled = canSave,
                actionTestTag = "form_save",
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = WalletSpacing.lg)
            )
        }
    ) {
        Box(Modifier.fillMaxSize().imePadding()) {
            Column(
                Modifier
                    .fillMaxSize()
                    // 内容从状态栏下方开始：否则滚动时文字会钻到透明状态栏底下
                    .statusBarsPadding()
                    .verticalScroll(formScrollState)
                    .padding(horizontal = WalletSpacing.lg)
            ) {
                Spacer(Modifier.height(64.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.displayLarge,
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(WalletSpacing.xs))
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(WalletSpacing.xl))

                FormCardPreviewPager(draft, imageFile)

                Spacer(Modifier.height(WalletSpacing.xl))
                SectionHeader("卡片图片", supporting = "正面用于卡面展示，背面也会一并加密。")
                GroupedSurface(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth()) {
                        ImageSlot.entries.forEachIndexed { index, slot ->
                            if (index > 0) ListDivider(startPadding = 16)
                            ImageSlotRow(
                                slot = slot,
                                draft = draft,
                                imageFile = imageFile,
                                importing = importing,
                                onOpenCamera = onOpenCamera,
                                onPickGallery = onPickGallery,
                                onCropImage = onCropImage,
                                onRecognizeImage = onRecognizeImage,
                                onPreview = { slot ->
                                    val pageLabel = if (slot == ImageSlot.FRONT) "正面" else "背面"
                                    viewerHost?.show(
                                        CardViewerTarget(
                                            title = if (draft.name.isBlank()) {
                                                "${pageLabel}预览"
                                            } else {
                                                "${draft.name} · $pageLabel"
                                            },
                                            frontFile = imageFile(draft.frontImage),
                                            frontCrop = draft.frontCrop,
                                            backFile = imageFile(draft.backImage),
                                            backCrop = draft.backCrop,
                                            initialSide = slot
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
                if (importing) {
                    Spacer(Modifier.height(WalletSpacing.sm))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                        color = colors.accent,
                        trackColor = colors.divider
                    )
                }

                Spacer(Modifier.height(WalletSpacing.xxl))
                SectionHeader("卡片信息")
                Column(verticalArrangement = Arrangement.spacedBy(WalletSpacing.md)) {
                    WalletTextField(
                        label = "名称",
                        value = draft.name,
                        placeholder = "例如：星巴克会员卡",
                        onValueChange = { value ->
                            onDraftChange(
                                draft.copy(
                                    name = value,
                                    nameError = if (value.isNotBlank()) null else draft.nameError
                                )
                            )
                        },
                        modifier = Modifier.testTag("form_name"),
                        error = draft.nameError,
                        focusRequester = nameFocusRequester,
                        bringIntoViewRequester = nameBringIntoViewRequester
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(WalletSpacing.xs)) {
                        Text(
                            "类别",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CardCategory.entries.forEach { category ->
                                ChoiceChip(
                                    label = category.label,
                                    selected = draft.category == category,
                                    onClick = { onDraftChange(draft.copy(category = category)) }
                                )
                            }
                        }
                    }

                    WalletTextField(
                        label = draft.category.issuerLabel,
                        value = draft.issuer,
                        placeholder = when (draft.category) {
                            CardCategory.PAYMENT,
                            CardCategory.CREDIT,
                            CardCategory.DEBIT -> "例如：招商银行"

                            CardCategory.TICKET -> "例如：城市地铁运营公司"
                            CardCategory.ID -> "例如：市公安局"
                            else -> "例如：品牌或运营方"
                        },
                        onValueChange = { onDraftChange(draft.copy(issuer = it)) },
                        modifier = Modifier.testTag("form_issuer")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(WalletSpacing.xs)) {
                        WalletTextField(
                            label = "排序",
                            value = draft.sortOrder.toString(),
                            placeholder = "数字越小越靠前",
                            onValueChange = { value ->
                                val digits = value.filter { it.isDigit() }.take(4)
                                onDraftChange(draft.copy(sortOrder = digits.toIntOrNull() ?: 0))
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.testTag("form_sort_order")
                        )
                        Text(
                            "越小越靠前；排序值相同的卡片按名称拼音排列。长按卡堆里的卡片也能直接拖动。",
                            color = colors.textTertiary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    WalletTextField(
                        label = "卡号",
                        value = draft.cardNumber,
                        placeholder = "卡号或会员编号",
                        onValueChange = { onDraftChange(draft.copy(cardNumber = it)) }
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(WalletSpacing.xs)) {
                        Text(
                            "条码类型",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .selectableGroup()
                                .testTag("form_barcode_format"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BarcodeFormatOption.entries.forEach { option ->
                                ChoiceChip(
                                    label = option.label,
                                    selected = draft.barcodeFormat == option.value,
                                    onClick = {
                                        onDraftChange(draft.copy(barcodeFormat = option.value))
                                    },
                                    modifier = Modifier.testTag(option.testTag)
                                )
                            }
                        }
                        Text(
                            "自动按类别选择：票务类用二维码，其余用 Code 128。",
                            color = colors.textTertiary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    WalletTextField(
                        label = "持有人",
                        value = draft.holder,
                        placeholder = "持卡人姓名",
                        onValueChange = { onDraftChange(draft.copy(holder = it)) }
                    )
                    WalletTextField(
                        label = "有效期",
                        value = draft.validUntil,
                        placeholder = "例如 2027-12-31 或永久",
                        onValueChange = { onDraftChange(draft.copy(validUntil = it)) }
                    )
                    WalletTextField(
                        label = "备注",
                        value = draft.notes,
                        placeholder = "添加门店、用途或其他说明",
                        onValueChange = { onDraftChange(draft.copy(notes = it)) },
                        multiline = true
                    )
                }

                Spacer(Modifier.height(WalletSpacing.xxl))
                SectionHeader("卡面主题")
                GroupedSurface(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectableGroup()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 14.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CardTheme.entries.forEach { theme ->
                            ThemeSwatch(
                                theme = theme,
                                selected = draft.theme == theme,
                                onClick = { onDraftChange(draft.copy(theme = theme)) }
                            )
                        }
                    }
                }

                if (draft.isEditing && (draft.cardNumber.isNotBlank() || onDelete != null)) {
                    Spacer(Modifier.height(WalletSpacing.xxl))
                    SectionHeader("管理")
                    GroupedSurface(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()) {
                            if (draft.cardNumber.isNotBlank()) {
                                ManagementRow(
                                    icon = Icons.Rounded.ContentCopy,
                                    title = "复制卡号",
                                    testTag = "form_copy_number",
                                    onClick = {
                                        val clipboard = context.getSystemService(
                                            Context.CLIPBOARD_SERVICE
                                        ) as ClipboardManager
                                        clipboard.setPrimaryClip(
                                            ClipData.newPlainText(
                                                "卡号",
                                                draft.cardNumber.trim()
                                            )
                                        )
                                        Toast.makeText(
                                            context,
                                            "卡号已复制",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                )
                            }
                            if (draft.cardNumber.isNotBlank() && onDelete != null) {
                                ListDivider(startPadding = 16)
                            }
                            if (onDelete != null) {
                                ManagementRow(
                                    icon = Icons.Rounded.Delete,
                                    title = "删除卡片",
                                    testTag = "form_delete",
                                    destructive = true,
                                    onClick = { confirmDelete = true }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(WalletSpacing.xxl))
                Text(
                    text = "所有字段都可以稍后修改。保存后卡片会立即加入手风琴卡堆。",
                    color = colors.textTertiary,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(WalletSpacing.xxl))
            }
        }

    }

    if (confirmDelete && onDelete != null) {
        WalletDialog(
            title = "删除这张卡片？",
            message = "删除后将同时移除本机保存的卡面照片，且无法恢复。",
            confirmText = "删除",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

private enum class BarcodeFormatOption(
    val value: String?,
    val label: String,
    val testTag: String
) {
    AUTO(null, "自动", "form_barcode_auto"),
    CODE_128(CardRecord.BARCODE_FORMAT_CODE_128, "条形码", "form_barcode_code128"),
    QR_CODE(CardRecord.BARCODE_FORMAT_QR_CODE, "二维码", "form_barcode_qr")
}

@Composable
private fun ImageSlotRow(
    slot: ImageSlot,
    draft: CardDraft,
    imageFile: (String?) -> File?,
    importing: Boolean,
    onOpenCamera: (ImageSlot) -> Unit,
    onPickGallery: (ImageSlot) -> Unit,
    onCropImage: (ImageSlot) -> Unit,
    onRecognizeImage: (ImageSlot) -> Unit,
    onPreview: (ImageSlot) -> Unit
) {
    val colors = LocalWalletColors.current
    val front = slot == ImageSlot.FRONT
    val label = if (front) "正面" else "背面"
    val imageName = if (front) draft.frontImage else draft.backImage
    val bitmap = rememberCardImage(
        imageFile(imageName), 640, if (front) draft.frontCrop else draft.backCrop
    )
    Column(Modifier.fillMaxWidth()) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .width(62.dp)
                .aspectRatio(WalletDimens.cardAspectRatio)
                .clip(WalletShapes.small)
                .background(colors.surfacePressed)
                .border(1.dp, colors.divider, WalletShapes.small)
                .clickable(
                    enabled = bitmap != null,
                    role = Role.Button,
                    onClickLabel = "预览$label"
                ) { onPreview(slot) }
                .testTag(if (front) "form_preview_front" else "form_preview_back")
                .semantics { contentDescription = "预览${label}卡面" },
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "${label}卡面预览",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.High
                )
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .size(18.dp)
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.ZoomIn,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = if (front) Icons.Rounded.AddAPhoto else Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(label, color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (imageName == null) "未添加" else "已加密保存",
                color = if (imageName == null) colors.textTertiary else colors.success,
                style = MaterialTheme.typography.bodySmall
            )
        }
        PhotoAction(
            icon = Icons.Rounded.AddAPhoto,
            contentDescription = if (front) "拍摄正面" else "拍摄背面",
            testTag = if (front) "form_camera_front" else "form_camera_back",
            enabled = !importing,
            onClick = { onOpenCamera(slot) }
        )
        PhotoAction(
            icon = Icons.Rounded.PhotoLibrary,
            contentDescription = if (front) "从相册选择正面" else "从相册选择背面",
            testTag = if (front) "form_gallery_front" else "form_gallery_back",
            enabled = !importing,
            onClick = { onPickGallery(slot) }
        )
    }
    if (imageName != null) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = WalletSpacing.sm)
                .padding(bottom = WalletSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(WalletSpacing.xs, Alignment.End)
        ) {
            PhotoAction(
                icon = Icons.Rounded.Crop,
                contentDescription = "裁切${label}",
                testTag = if (front) "form_crop_front" else "form_crop_back",
                enabled = !importing,
                onClick = { onCropImage(slot) },
                label = "裁切"
            )
            PhotoAction(
                icon = Icons.Rounded.DocumentScanner,
                contentDescription = "识别${label}",
                testTag = if (front) "form_ocr_front" else "form_ocr_back",
                enabled = !importing,
                onClick = { onRecognizeImage(slot) },
                label = "识别"
            )
        }
    }
    }
}

@Composable
private fun PhotoAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    enabled: Boolean,
    onClick: () -> Unit,
    label: String? = null
) {
    val colors = LocalWalletColors.current
    val reduceMotion = rememberReduceMotion()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduceMotion) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 700f),
        label = "photo-action"
    )
    Box(
        modifier = Modifier
            .heightIn(min = WalletDimens.touchTarget)
            .then(if (label == null) Modifier.width(WalletDimens.touchTarget) else Modifier)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            )
            .testTag(testTag)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier
                .then(if (label == null) Modifier.size(40.dp) else Modifier.heightIn(min = WalletDimens.touchTarget))
                .clip(WalletShapes.field)
                .background(if (pressed || focused) colors.accentSoft else colors.fieldFill)
                .border(
                    if (focused) 2.dp else 0.dp,
                    if (focused) colors.accent else Color.Transparent,
                    WalletShapes.field
                )
                .padding(horizontal = if (label == null) 0.dp else WalletSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(WalletSpacing.xs, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) colors.accent else colors.textTertiary,
                modifier = Modifier.size(18.dp)
            )
            if (label != null) {
                Text(label, color = if (enabled) colors.accent else colors.textTertiary,
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun ThemeSwatch(
    theme: CardTheme,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalWalletColors.current
    val palette = theme.palette()
    Box(
        modifier = Modifier
            .width(58.dp)
            .heightIn(min = 64.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
            .semantics {
                contentDescription = theme.label
                stateDescription = if (selected) "已选择" else "未选择"
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(palette.gradient))
                    .border(WalletDimens.hairline, colors.divider, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = palette.onCard,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                theme.label,
                color = if (selected) colors.accent else colors.textSecondary,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun ManagementRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    testTag: String,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalWalletColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag(testTag)
            .clickable(role = Role.Button, onClickLabel = title, onClick = onClick)
            .semantics { contentDescription = title }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (destructive) colors.danger else colors.accent,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            color = if (destructive) colors.danger else colors.textPrimary,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FormCardPreviewPager(draft: CardDraft, imageFile: (String?) -> File?) {
    val colors = LocalWalletColors.current
    val pagerState = rememberPagerState(pageCount = { 2 })
    Column(Modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth().testTag("form_preview_pager"),
            pageSpacing = WalletSpacing.sm
        ) { page ->
            FormCardPreview(draft, imageFile, front = page == 0)
        }
        Spacer(Modifier.height(WalletSpacing.xs))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(2) { index ->
                Box(
                    Modifier
                        .size(6.dp)
                        .background(
                            if (pagerState.currentPage == index) colors.accent else colors.divider,
                            CircleShape
                        )
                )
                if (index == 0) Spacer(Modifier.width(6.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (pagerState.currentPage == 0) "正面" else "背面",
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelSmall
            )
        }
        Text(
            text = "左右滑动查看正反面",
            color = colors.textTertiary,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
        )
    }
}

@Composable
private fun FormCardPreview(
    draft: CardDraft,
    imageFile: (String?) -> File?,
    front: Boolean
) {
    val palette = draft.theme.palette()
    val imageName = if (front) draft.frontImage else draft.backImage
    val image = rememberCardImage(
        imageFile(imageName),
        1600,
        if (front) draft.frontCrop else draft.backCrop
    )
    val shape = WalletShapes.card
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(WalletDimens.cardAspectRatio)
            .clip(shape)
            .background(Brush.linearGradient(palette.gradient))
            .border(WalletDimens.hairline, palette.border, shape)
            .testTag(if (front) "form_preview_front" else "form_preview_back")
    ) {
        if (image != null) {
            Image(
                image,
                if (front) "卡片正面预览" else "卡片背面预览",
                Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High
            )
        } else {
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(WalletSpacing.xs)
            ) {
                Text(
                    text = if (front) draft.name.ifBlank { "卡片名称" } else "未添加背面",
                    color = palette.onCard,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (front) "填写卡号后显示尾号" else "可在上方添加背面照片",
                    color = palette.onCardSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
