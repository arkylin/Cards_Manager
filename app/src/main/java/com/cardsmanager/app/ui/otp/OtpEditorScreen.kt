@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cardsmanager.app.ui.otp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardsmanager.app.model.OtpDraft
import com.cardsmanager.app.otp.Base32
import com.cardsmanager.app.otp.OtpAlgorithm
import com.cardsmanager.app.otp.Totp
import com.cardsmanager.app.ui.components.GroupedSurface
import com.cardsmanager.app.ui.components.PrimaryActionButton
import com.cardsmanager.app.ui.components.ScrollEdgeScrim
import com.cardsmanager.app.ui.components.SectionHeader
import com.cardsmanager.app.ui.components.SegmentedControl
import com.cardsmanager.app.ui.components.WalletBackdrop
import com.cardsmanager.app.ui.components.WalletDialog
import com.cardsmanager.app.ui.components.WalletTextField
import com.cardsmanager.app.ui.components.WalletToolbar
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletSpacing

@Composable
fun OtpEditorScreen(
    draft: OtpDraft,
    saving: Boolean,
    onDraftChange: (OtpDraft) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onPaste: () -> Unit,
    onScan: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val colors = LocalWalletColors.current
    val now = rememberOtpClock()
    var confirmDelete by remember(draft.id) { mutableStateOf(false) }
    val isEditing = draft.createdAt > 0L
    val title = if (isEditing) "编辑验证码" else "添加验证码"
    val supporting = if (isEditing) {
        "修改密钥或参数后，动态码会按新设置重新计算。"
    } else {
        "粘贴 2FA 链接、扫描二维码，或手动填写密钥。"
    }
    val formScrollState = rememberScrollState()
    val density = LocalDensity.current
    val toolbarTitle by remember(formScrollState, density) {
        derivedStateOf {
            if (formScrollState.value > with(density) { 72.dp.roundToPx() }) title else null
        }
    }

    LaunchedEffect(draft.id) {
        formScrollState.scrollTo(0)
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
                actionEnabled = !saving,
                actionTestTag = "otp_save",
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
                Text(title, style = MaterialTheme.typography.displayLarge, color = colors.textPrimary)
                Spacer(Modifier.height(WalletSpacing.xs))
                Text(supporting, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)

                Spacer(Modifier.height(WalletSpacing.lg))
                Row(horizontalArrangement = Arrangement.spacedBy(WalletSpacing.xs)) {
                    ImportPill(
                        icon = Icons.Rounded.ContentPaste,
                        label = "粘贴链接",
                        testTag = "otp_paste",
                        onClick = onPaste
                    )
                    ImportPill(
                        icon = Icons.Rounded.QrCodeScanner,
                        label = "扫描二维码",
                        testTag = "otp_scan",
                        onClick = onScan
                    )
                }

                Spacer(Modifier.height(WalletSpacing.xl))
                SectionHeader("动态码预览")
                OtpPreviewPanel(draft = draft, now = now)

                Spacer(Modifier.height(WalletSpacing.xl))
                SectionHeader("账户")
                Column(verticalArrangement = Arrangement.spacedBy(WalletSpacing.md)) {
                    WalletTextField(
                        label = "服务名",
                        value = draft.issuer,
                        placeholder = "例如 GitHub",
                        onValueChange = { value ->
                            onDraftChange(
                                draft.copy(
                                    issuer = value.take(64),
                                    nameError = if (value.isNotBlank() || draft.accountName.isNotBlank()) {
                                        null
                                    } else {
                                        draft.nameError
                                    }
                                )
                            )
                        },
                        leadingIcon = Icons.Rounded.Storefront,
                        error = if (draft.issuer.isBlank()) draft.nameError else null,
                        modifier = Modifier.testTag("otp_issuer")
                    )
                    WalletTextField(
                        label = "账号",
                        value = draft.accountName,
                        placeholder = "例如 alice@example.com",
                        onValueChange = { value ->
                            onDraftChange(
                                draft.copy(
                                    accountName = value.take(96),
                                    nameError = if (value.isNotBlank() || draft.issuer.isNotBlank()) {
                                        null
                                    } else {
                                        draft.nameError
                                    }
                                )
                            )
                        },
                        leadingIcon = Icons.Rounded.Person,
                        modifier = Modifier.testTag("otp_account")
                    )
                }

                Spacer(Modifier.height(WalletSpacing.xl))
                SectionHeader(
                    title = "密钥",
                    supporting = "Base32 字符，通常 16–32 位；可从网站的二次验证设置里复制。"
                )
                WalletTextField(
                    label = "共享密钥",
                    value = draft.secret,
                    placeholder = "例如 JBSWY3DPEHPK3PXP",
                    onValueChange = { value ->
                        onDraftChange(
                            draft.copy(
                                secret = value.uppercase().take(128),
                                secretError = null
                            )
                        )
                    },
                    leadingIcon = Icons.Rounded.Key,
                    error = draft.secretError,
                    modifier = Modifier.testTag("otp_secret")
                )

                Spacer(Modifier.height(WalletSpacing.xl))
                SectionHeader("算法")
                SegmentedControl(
                    options = OtpAlgorithm.entries.map { it to it.label },
                    selected = draft.algorithm,
                    onSelect = { onDraftChange(draft.copy(algorithm = it)) }
                )

                Spacer(Modifier.height(WalletSpacing.md))
                SectionHeader("位数")
                SegmentedControl(
                    options = listOf(6 to "6 位", 8 to "8 位"),
                    selected = draft.digits,
                    onSelect = { onDraftChange(draft.copy(digits = it)) }
                )

                Spacer(Modifier.height(WalletSpacing.md))
                SectionHeader("刷新周期")
                SegmentedControl(
                    options = listOf(30 to "30 秒", 60 to "60 秒"),
                    selected = draft.period,
                    onSelect = { onDraftChange(draft.copy(period = it)) }
                )

                Spacer(Modifier.height(WalletSpacing.xl))
                PrimaryActionButton(
                    text = if (saving) "保存中…" else "保存",
                    icon = Icons.Rounded.Check,
                    enabled = !saving,
                    onClick = onSave,
                    modifier = Modifier.testTag("otp_save_primary")
                )

                if (onDelete != null) {
                    Spacer(Modifier.height(WalletSpacing.xxl))
                    SectionHeader("管理")
                    GroupedSurface(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = "删除验证码",
                                    onClick = { confirmDelete = true }
                                )
                                .padding(horizontal = WalletSpacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(WalletSpacing.sm)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = colors.danger,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "删除验证码",
                                color = colors.danger,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }

                Spacer(Modifier.height(WalletSpacing.xxl))
                Text(
                    text = "密钥只会写入本机加密存储，不会上传。",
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
            title = "删除这个验证码？",
            message = "删除后密钥会从本机移除，且无法恢复。",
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

@Composable
private fun ImportPill(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = LocalWalletColors.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(if (pressed) colors.surfacePressed else colors.surface)
            .border(WalletDimens.hairline, colors.divider, CircleShape)
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick
            )
            .semantics { contentDescription = label }
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(17.dp)
            )
            Text(label, color = colors.textPrimary, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun OtpPreviewPanel(draft: OtpDraft, now: Long) {
    val colors = LocalWalletColors.current
    val period = draft.period.coerceAtLeast(1)
    val secret = remember(draft.secret) {
        Base32.decode(draft.secret)?.takeIf { it.size >= Totp.MIN_SECRET_BYTES }
    }
    val counter = Totp.counterFor(now, period)
    val code = remember(secret, draft.algorithm, draft.digits, period, counter) {
        secret?.let { Totp.hotp(it, counter, draft.digits, draft.algorithm) }
    }
    val remaining = ((Totp.millisRemaining(now, period) + 999L) / 1000L).toInt().coerceAtLeast(0)
    val progress = Totp.progress(now, period)

    GroupedSurface(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 88.dp)
                .padding(horizontal = WalletSpacing.md, vertical = WalletSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (code != null) "当前动态码" else "等待有效密钥",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(WalletSpacing.xxs))
                Text(
                    text = code?.let(Totp::formatCode) ?: "••• •••",
                    color = if (code != null) colors.textPrimary else colors.textTertiary,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 30.sp,
                        lineHeight = 36.sp,
                        letterSpacing = 2.sp
                    ),
                    maxLines = 1
                )
                Spacer(Modifier.height(WalletSpacing.xxs))
                Text(
                    text = "${draft.algorithm.label} · ${draft.digits} 位 · ${period} 秒",
                    color = colors.textTertiary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            OtpCountdownRing(progress = progress, remaining = remaining)
        }
    }
}
