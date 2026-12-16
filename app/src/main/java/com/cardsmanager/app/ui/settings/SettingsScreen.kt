@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cardsmanager.app.ui.settings

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.data.BackupImportMode
import com.cardsmanager.app.data.BackupImportOutcome
import com.cardsmanager.app.data.WalletExporter
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.security.BiometricHelper
import com.cardsmanager.app.security.AppLockGate
import com.cardsmanager.app.security.CryptoManager
import com.cardsmanager.app.security.LockType
import com.cardsmanager.app.settings.CardBackDisplay
import com.cardsmanager.app.settings.CardFaceMode
import com.cardsmanager.app.settings.CardSliceHeight
import com.cardsmanager.app.settings.ExpandedTapAction
import com.cardsmanager.app.settings.LockTimeout
import com.cardsmanager.app.settings.SettingsStore
import com.cardsmanager.app.settings.ThemeMode
import com.cardsmanager.app.settings.ThemeStyle
import com.cardsmanager.app.settings.LauncherIconController
import com.cardsmanager.app.settings.toLauncherIcon
import com.cardsmanager.app.ui.components.AppMark
import com.cardsmanager.app.ui.components.ChoiceChip
import com.cardsmanager.app.ui.components.GroupedSurface
import com.cardsmanager.app.ui.components.ListDivider
import com.cardsmanager.app.ui.components.ScrollEdgeScrim
import com.cardsmanager.app.ui.components.TrashDialog
import com.cardsmanager.app.ui.components.SectionHeader
import com.cardsmanager.app.ui.components.SegmentedControl
import com.cardsmanager.app.ui.components.WalletBackdrop
import com.cardsmanager.app.ui.components.WalletDialog
import com.cardsmanager.app.ui.components.WalletSwitch
import com.cardsmanager.app.ui.components.WalletTextField
import com.cardsmanager.app.ui.components.WalletToolbar
import com.cardsmanager.app.ui.lock.SecretSetupScreen
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletShapes
import com.cardsmanager.app.ui.theme.WalletSpacing
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.rememberReduceMotion
import com.cardsmanager.app.ui.theme.walletColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    settings: SettingsStore,
    crypto: CryptoManager,
    exporter: WalletExporter,
    cards: List<CardRecord>,
    onInspectBackup: suspend (Uri) -> Boolean,
    onImportBackup: suspend (Uri, CharArray?, BackupImportMode) -> BackupImportOutcome,
    onBack: () -> Unit,
    onLockChanged: () -> Unit,
    trashedCards: List<CardRecord> = emptyList(),
    onRestoreCard: (CardRecord) -> Unit = {},
    onPurgeCard: (CardRecord) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalWalletColors.current
    var securityVersion by remember { mutableIntStateOf(0) }
    var showSetup by remember { mutableStateOf(false) }
    var settingLock by remember { mutableStateOf(false) }
    var confirmDisable by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showPlainWarning by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var passwordConfirm by remember { mutableStateOf("") }
    var exporting by remember { mutableStateOf(false) }
    var pendingPassword by remember { mutableStateOf<CharArray?>(null) }
    var importUri by remember { mutableStateOf<Uri?>(null) }
    var importEncrypted by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importPassword by remember { mutableStateOf("") }
    var importMode by remember { mutableStateOf(BackupImportMode.MERGE) }
    var importError by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var inspectingImport by remember { mutableStateOf(false) }
    var showTrash by remember { mutableStateOf(false) }
    var purgeCandidate by remember { mutableStateOf<CardRecord?>(null) }
    val settingsScrollState = rememberScrollState()
    val density = LocalDensity.current
    val toolbarTitle by remember(settingsScrollState, density) {
        derivedStateOf {
            if (settingsScrollState.value > with(density) { 72.dp.roundToPx() }) "设置" else null
        }
    }

    val lockType = remember(securityVersion) { crypto.lockType() }
    val biometricEnabled = remember(securityVersion) { crypto.isBiometricEnabled() }
    val activity = context.findActivity()
    val biometric = remember(activity, crypto) { activity?.let { BiometricHelper(it, crypto) } }
    val canBiometric = biometric?.canAuthenticate() == true
    val appVersion = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty().ifBlank { "1.0.1" }
    }
    val lockStatus = when (lockType) {
        LockType.NONE -> "未开启"
        LockType.PIN -> "PIN（${crypto.pinLength()} 位）"
        LockType.PASSWORD -> "密码"
        LockType.PATTERN -> "手势"
    }

    fun refreshSecurity() {
        securityVersion++
        onLockChanged()
    }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun selectStyle(style: ThemeStyle) {
        settings.updateThemeStyle(style)
        if (!LauncherIconController.apply(context, style.toLauncherIcon())) {
            toast("图标设置保存失败")
        }
    }

    fun resetImportDialog() {
        importUri = null
        importEncrypted = false
        importPassword = ""
        importMode = BackupImportMode.MERGE
        importError = null
        showImportDialog = false
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            AppLockGate.suppressAutoLockUntil = System.currentTimeMillis() + 10 * 60 * 1000L
            AppLockGate.lastStoppedAt = 0
            scope.launch {
                inspectingImport = true
                val encrypted = try {
                    onInspectBackup(uri)
                } catch (_: Throwable) {
                    false
                }
                inspectingImport = false
                importUri = uri
                importEncrypted = encrypted
                importPassword = ""
                importMode = BackupImportMode.MERGE
                importError = null
                showImportDialog = true
            }
        }
    }

    fun openImportPicker() {
        AppLockGate.suppressAutoLockUntil = System.currentTimeMillis() + 10 * 60 * 1000L
        importLauncher.launch(arrayOf("*/*"))
    }

    fun startImport() {
        val uri = importUri ?: return
        if (importing) return
        scope.launch {
            importing = true
            importError = null
            val outcome = try {
                onImportBackup(
                    uri,
                    if (importEncrypted) importPassword.toCharArray() else null,
                    importMode
                )
            } catch (t: Throwable) {
                BackupImportOutcome.Failed(t.message ?: "导入失败，请重试")
            }
            importing = false
            when (outcome) {
                is BackupImportOutcome.Success -> {
                    val summary = outcome.summary
                    val message = buildString {
                        append("导入完成：")
                        if (importMode == BackupImportMode.REPLACE) {
                            append("恢复 ${summary.added} 张卡片")
                        } else {
                            append("新增 ${summary.added} 张、更新 ${summary.updated} 张")
                        }
                        append("，图片 ${summary.images} 张")
                        if (summary.missingImages > 0) {
                            append("，${summary.missingImages} 张缺失")
                        }
                        if (summary.skipped > 0) {
                            append("，跳过 ${summary.skipped} 条")
                        }
                    }
                    resetImportDialog()
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }

                BackupImportOutcome.PasswordRequired -> {
                    importEncrypted = true
                    importError = "此备份需要密码"
                }

                BackupImportOutcome.WrongPassword -> {
                    importPassword = ""
                    importError = "密码错误，或备份文件已损坏"
                }

                is BackupImportOutcome.Failed -> {
                    importError = outcome.message
                }
            }
        }
    }

    fun startPlainExport() {
        scope.launch {
            exporting = true
            val name = exporter.exportPlainToDownloads(cards)
            exporting = false
            toast(if (name != null) "已保存到 下载/卡包/$name" else "导出失败")
        }
    }

    fun startEncryptedExport() {
        scope.launch {
            exporting = true
            val passwordChars = pendingPassword ?: return@launch
            val name = exporter.exportEncryptedToDownloads(cards, passwordChars)
            pendingPassword = null
            exporting = false
            toast(if (name != null) "已保存到 下载/卡包/$name" else "导出失败")
        }
    }

    if (showSetup) {
        SecretSetupScreen(
            initialType = if (lockType == LockType.NONE) LockType.PIN else lockType,
            onCancel = { showSetup = false },
            submitting = settingLock,
            onComplete = { type, secret ->
                settingLock = true
                scope.launch {
                    val ok = withContext(Dispatchers.Default) { crypto.setupLock(type, secret) }
                    settingLock = false
                    if (ok) {
                        showSetup = false
                        refreshSecurity()
                        toast("应用锁已设置")
                    } else {
                        toast("设置失败，请重试")
                    }
                }
            }
        )
        return
    }

    WalletBackdrop(
        backdropActive = !settingsScrollState.isScrollInProgress,
        overlay = {
            // 上层遮罩盖住状态栏高度，滚动内容从它下面穿过，状态栏和工具栏连成一片
            ScrollEdgeScrim(Modifier.align(Alignment.TopCenter))
            WalletToolbar(
                onBack = onBack,
                title = toolbarTitle,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = WalletSpacing.lg)
            )
        }
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    // 内容从状态栏下方开始：否则滚动时文字会钻到透明状态栏底下
                    .statusBarsPadding()
                    .verticalScroll(settingsScrollState)
                    .padding(horizontal = WalletSpacing.lg)
            ) {
                Spacer(Modifier.height(64.dp))
                Text("设置", style = MaterialTheme.typography.displayLarge, color = colors.textPrimary)
                Spacer(Modifier.height(WalletSpacing.xs))
                Text(
                    "外观、安全和本地备份都只影响这台设备。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(WalletSpacing.xxl))

                SectionHeader("外观")
                GroupedSurface(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(WalletSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(WalletSpacing.md)
                    ) {
                        Text("模式", color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                        SegmentedControl(
                            options = listOf(
                                ThemeMode.SYSTEM to "跟随系统",
                                ThemeMode.LIGHT to "浅色",
                                ThemeMode.DARK to "深色"
                            ),
                            selected = settings.themeMode,
                            onSelect = settings::updateThemeMode
                        )
                        ListDivider(startPadding = 0)
                        Text("风格", color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                        // 六套风格两行排开：分段的横向控件塞不下六项
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ThemeStyle.entries.chunked(3).forEach { row ->
                                Row(
                                    Modifier.fillMaxWidth().selectableGroup(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    row.forEach { style ->
                                        StyleChip(
                                            style = style,
                                            selected = settings.themeStyle == style,
                                            onClick = { selectStyle(style) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(3 - row.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        ListDivider(startPadding = 0)
                        Text("卡面", color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                        SegmentedControl(
                            options = listOf(
                                CardFaceMode.PHOTO to "卡面照片",
                                CardFaceMode.COLOR to "只显示配色"
                            ),
                            selected = settings.cardFaceMode,
                            onSelect = settings::updateCardFaceMode
                        )
                        Text(
                            "选「只显示配色」后首页卡片只画主题渐变，照片仍可在卡片里查看",
                            color = colors.textTertiary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        ListDivider(startPadding = 0)
                        Text("卡片背面", color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                        SegmentedControl(
                            options = CardBackDisplay.entries.map { it to it.label },
                            selected = settings.cardBackDisplay,
                            onSelect = settings::updateCardBackDisplay,
                            modifier = Modifier.testTag("settings_card_back")
                        )
                        Text(
                            "自动：票务类显示条码，其它卡片有背面照片时显示背面；没卡号时退回背面照片，没背面照片时退回条码",
                            color = colors.textTertiary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        ListDivider(startPadding = 0)
                        Text("应用图标", color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "六套风格各有一个桌面图标，系统指纹弹窗里的图标也跟着换",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ThemeStyle.entries.chunked(3).forEach { row ->
                                Row(
                                    Modifier.fillMaxWidth().selectableGroup(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    row.forEach { style ->
                                        LauncherIconOption(
                                            style = style,
                                            selected = settings.themeStyle == style,
                                            onClick = { selectStyle(style) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(3 - row.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        ListDivider(startPadding = 0)
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(WalletSpacing.sm)
                        ) {
                            Box(
                                Modifier.size(WalletSpacing.xxl)
                                    .background(colors.accentSoft, WalletShapes.small),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Layers,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(WalletDimens.iconSize)
                                )
                            }
                            Column(
                                Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(WalletSpacing.xxs)
                            ) {
                                Text("卡片堆叠", color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "开启手风琴堆叠；关闭后平铺显示",
                                    color = colors.textSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            WalletSwitch(
                                checked = settings.stackCards,
                                onCheckedChange = settings::updateStackCards,
                                contentDescription = "卡片堆叠",
                                modifier = Modifier.testTag("settings_stack_cards")
                            )
                        }
                        ListDivider(startPadding = 0)
                        Column(verticalArrangement = Arrangement.spacedBy(WalletSpacing.xs)) {
                            Text(
                                "堆叠长度",
                                color = if (settings.stackCards) colors.textPrimary else colors.textTertiary,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                "未展开的卡露出的高度；选「整卡」则每张都完整显示，卡片多时调小更省纵向空间",
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            SegmentedControl(
                                options = CardSliceHeight.entries.map { it to it.label },
                                selected = settings.cardSliceHeight,
                                onSelect = settings::updateCardSliceHeight,
                                enabled = settings.stackCards,
                                modifier = Modifier.testTag("settings_slice_height")
                            )
                        }
                        ListDivider(startPadding = 0)
                        Column(verticalArrangement = Arrangement.spacedBy(WalletSpacing.xs)) {
                            Text(
                                "再次轻点已展开的卡",
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                "轻点先把卡片展开（置顶），再点一下就做这里选的动作；收起改点底部把手下拉下一张",
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            SegmentedControl(
                                options = ExpandedTapAction.entries.map { it to it.label },
                                selected = settings.expandedTapAction,
                                onSelect = settings::updateExpandedTapAction,
                                modifier = Modifier.testTag("settings_expanded_tap")
                            )
                        }
                    }
                }
                Spacer(Modifier.height(WalletSpacing.xs))
                Text("桌面图标会在退出应用后更新。", color = colors.textTertiary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = WalletSpacing.xxs))

                Spacer(Modifier.height(WalletSpacing.xl))
                SectionHeader("安全")
                GroupedSurface(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth()) {
                        SettingsValueRow(
                            icon = Icons.Rounded.Lock,
                            title = "应用锁",
                            value = lockStatus
                        )
                        ListDivider(startPadding = 16)
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActionPill(
                                text = if (lockType == LockType.NONE) "设置应用锁" else "修改凭据",
                                onClick = { showSetup = true },
                                prominent = true
                            )
                            if (lockType != LockType.NONE) {
                                ActionPill(
                                    text = "关闭应用锁",
                                    onClick = { confirmDisable = true },
                                    destructive = true
                                )
                            }
                        }
                        ListDivider(startPadding = 16)
                        // 这一行一直显示：指纹不可用时把系统给的原因写在这里，
                        // 而不是整行消失让人以为功能没了
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Fingerprint,
                                contentDescription = null,
                                tint = colors.textTertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("指纹解锁", color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    when {
                                        lockType == LockType.NONE -> "先设置应用锁"
                                        !canBiometric ->
                                            biometric?.availabilityHint() ?: "系统当前不可用指纹"
                                        biometricEnabled -> "已开启"
                                        else -> "未开启"
                                    },
                                    color = colors.textSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            WalletSwitch(
                                checked = biometricEnabled,
                                enabled = lockType != LockType.NONE && canBiometric,
                                contentDescription = "指纹解锁",
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        val helper = biometric
                                        if (helper == null) {
                                            toast("此设备不支持指纹解锁")
                                        } else {
                                            helper.enable { outcome ->
                                                // 失败时旧密钥和状态可能已经被清掉，刷完再提示
                                                refreshSecurity()
                                                toast(outcome.message ?: "指纹解锁已开启")
                                            }
                                        }
                                    } else {
                                        crypto.disableBiometric()
                                        refreshSecurity()
                                    }
                                }
                            )
                        }
                        ListDivider(startPadding = 16)
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("自动锁定", color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LockTimeout.entries.forEach { timeout ->
                                    ChoiceChip(
                                        label = timeout.label,
                                        selected = settings.lockTimeout == timeout,
                                        onClick = { settings.updateLockTimeout(timeout) }
                                    )
                                }
                            }
                            Text(
                                "凭据不会以明文保存。忘记 PIN、密码或手势后，本地数据无法解密。",
                                color = colors.textTertiary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                Spacer(Modifier.height(WalletSpacing.xl))
                SectionHeader("数据", supporting = "支持明文或加密 ZIP 备份；导入前请确认文件来源可信。")
                GroupedSurface(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth()) {
                        SettingsActionRow(
                            icon = Icons.Rounded.FileUpload,
                            title = "从 ZIP 导入",
                            subtitle = "恢复卡片和图片，可合并或替换",
                            onClick = { openImportPicker() }
                        )
                        ListDivider(startPadding = 16)
                        SettingsActionRow(
                            icon = Icons.Rounded.FileDownload,
                            title = "导出明文 ZIP",
                            subtitle = "便于备份，其他应用可以读取",
                            onClick = { showPlainWarning = true }
                        )
                        ListDivider(startPadding = 16)
                        SettingsActionRow(
                            icon = Icons.Rounded.Shield,
                            title = "加密导出 ZIP",
                            subtitle = "使用单独设置的密码保护备份",
                            onClick = { showPasswordDialog = true }
                        )
                        ListDivider(startPadding = 16)
                        SettingsActionRow(
                            icon = Icons.Rounded.DeleteOutline,
                            title = "回收站",
                            subtitle = if (trashedCards.isEmpty()) {
                                "还没有移入垃圾桶的卡片"
                            } else {
                                "${trashedCards.size} 张卡片，可恢复或彻底删除"
                            },
                            onClick = { showTrash = true },
                            modifier = Modifier.testTag("settings_trash")
                        )
                        if (importing || inspectingImport) {
                            ListDivider(startPadding = 16)
                            Row(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(Modifier.size(18.dp), color = colors.accent, strokeWidth = 2.dp)
                                Text(
                                    if (inspectingImport) "正在检查备份文件…" else "正在恢复备份…",
                                    color = colors.textSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        if (exporting) {
                            ListDivider(startPadding = 16)
                            Row(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(Modifier.size(18.dp), color = colors.accent, strokeWidth = 2.dp)
                                Text("正在准备导出文件…", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(WalletSpacing.xl))
                UpdateSettingsSection(settings)

                Spacer(Modifier.height(WalletSpacing.xl))
                SectionHeader("关于")
                GroupedSurface(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth()) {
                        SettingsValueRow("版本", appVersion, icon = Icons.Rounded.Palette)
                        ListDivider(startPadding = 16)
                        SettingsValueRow("本地存储", "AES-256-GCM 加密", icon = Icons.Rounded.Shield)
                        ListDivider(startPadding = 16)
                        SettingsValueRow("网络", "仅用于版本更新", icon = Icons.Rounded.Lock)
                    }
                }
                Spacer(Modifier.height(WalletSpacing.xxxl))
            }

        }
    }

    if (confirmDisable) {
        WalletDialog(
            title = "关闭应用锁？",
            message = "关闭后仍会保留本地加密，但打开应用不再需要凭据。",
            confirmText = "关闭",
            onConfirm = {
                confirmDisable = false
                scope.launch {
                    val ok = withContext(Dispatchers.Default) { crypto.disableLock() }
                    if (ok) {
                        refreshSecurity()
                        toast("应用锁已关闭")
                    } else {
                        toast("关闭失败")
                    }
                }
            },
            onDismiss = { confirmDisable = false },
            destructive = true
        )
    }

    if (showPasswordDialog) {
        WalletDialog(
            title = "加密导出",
            message = "为 ZIP 文件设置至少 6 位密码。此密码不会保存。",
            confirmText = "导出",
            confirmEnabled = password.length >= 6 && password == passwordConfirm,
            onConfirm = {
                pendingPassword = password.toCharArray()
                password = ""
                passwordConfirm = ""
                showPasswordDialog = false
                startEncryptedExport()
            },
            onDismiss = {
                password = ""
                passwordConfirm = ""
                showPasswordDialog = false
            }
        ) {
            WalletTextField(
                label = "密码",
                value = password,
                placeholder = "至少 6 位",
                onValueChange = { password = it.take(64) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )
            WalletTextField(
                label = "确认密码",
                value = passwordConfirm,
                placeholder = "再次输入",
                onValueChange = { passwordConfirm = it.take(64) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )
        }
    }

    if (showPlainWarning) {
        WalletDialog(
            title = "导出明文 ZIP？",
            message = "明文 ZIP 不含加密，保存到下载目录后可被其他应用或电脑读取。需要保密时请使用加密导出。",
            confirmText = "仍要导出",
            onConfirm = {
                showPlainWarning = false
                startPlainExport()
            },
            onDismiss = { showPlainWarning = false },
            destructive = true
        )
    }

    if (showTrash) {
        TrashDialog(
            cards = trashedCards,
            onRestore = { card -> onRestoreCard(card) },
            onPurge = { card -> purgeCandidate = card },
            onDismiss = { showTrash = false }
        )
    }

    purgeCandidate?.let { card ->
        WalletDialog(
            title = "彻底删除？",
            message = "「${card.name}」和它的卡面照片会从本机永久删除，回收站里也找不回来。",
            confirmText = "彻底删除",
            destructive = true,
            onConfirm = {
                onPurgeCard(card)
                purgeCandidate = null
            },
            onDismiss = { purgeCandidate = null }
        )
    }

    if (showImportDialog) {
        WalletDialog(
            title = "导入备份",
            message = if (importEncrypted) {
                "此备份已加密。请输入导出时设置的密码，并选择恢复方式。"
            } else {
                "选择如何恢复备份中的卡片和图片。"
            },
            confirmText = if (importing) "正在导入…" else "导入",
            confirmEnabled = !importing && (!importEncrypted || importPassword.isNotEmpty()),
            destructive = importMode == BackupImportMode.REPLACE,
            onConfirm = { startImport() },
            onDismiss = { if (!importing) resetImportDialog() }
        ) {
            Text("恢复方式", color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
            SegmentedControl(
                options = listOf(
                    BackupImportMode.MERGE to "合并",
                    BackupImportMode.REPLACE to "替换"
                ),
                selected = importMode,
                enabled = !importing,
                onSelect = { mode ->
                    importMode = mode
                    importError = null
                }
            )
            Text(
                if (importMode == BackupImportMode.MERGE) {
                    "保留现有卡片；同一 ID 的卡片会使用备份内容更新。"
                } else {
                    "当前卡包会被备份内容替换，此操作不可撤销。"
                },
                color = if (importMode == BackupImportMode.REPLACE) colors.danger else colors.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            if (importEncrypted) {
                WalletTextField(
                    label = "备份密码",
                    value = importPassword,
                    placeholder = "输入加密导出时设置的密码",
                    onValueChange = {
                        importPassword = it.take(128)
                        importError = null
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
            }
            if (!importError.isNullOrBlank()) {
                Text(
                    importError.orEmpty(),
                    color = colors.danger,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (importing) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = colors.accent, strokeWidth = 2.dp)
                    Text("正在恢复卡片和图片…", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun SettingsValueRow(
    title: String,
    value: String,
    icon: ImageVector? = null
) {
    val colors = LocalWalletColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(title, color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWalletColors.current
    val source = remember { MutableInteractionSource() }
    val reduceMotion = rememberReduceMotion()
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.99f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 700f),
        label = "settings-action"
    )
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .background(if (focused) colors.accentSoft else Color.Transparent)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClickLabel = title,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(colors.accentSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ActionPill(
    text: String,
    onClick: () -> Unit,
    prominent: Boolean = false,
    destructive: Boolean = false
) {
    val colors = LocalWalletColors.current
    val source = remember { MutableInteractionSource() }
    val reduceMotion = rememberReduceMotion()
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 700f),
        label = "settings-pill"
    )
    val tint = when {
        destructive -> colors.danger
        prominent -> colors.accent
        else -> colors.textPrimary
    }
    Box(
        modifier = Modifier
            .heightIn(min = WalletDimens.touchTarget)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(if (prominent) colors.accentSoft else colors.fieldFill)
            .border(
                if (focused) 2.dp else 0.dp,
                when {
                    focused -> colors.accent
                    else -> Color.Transparent
                },
                CircleShape
            )
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClickLabel = text,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = tint, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun StyleChip(
    style: ThemeStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWalletColors.current
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(WalletShapes.small)
            .background(if (selected) colors.accentSoft else colors.fieldFill)
            .border(
                width = if (selected) 1.5.dp else WalletDimens.hairline,
                color = if (selected) colors.accent else Color.Transparent,
                shape = WalletShapes.small
            )
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag("style_${style.name.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 小色点直接给出这套风格的强调色，比纯文字更好挑
            Box(
                Modifier
                    .size(10.dp)
                    .background(
                        walletColors(dark = colors.dark, style = style).accent,
                        WalletShapes.circle
                    )
            )
            Text(
                style.label,
                color = if (selected) colors.accent else colors.textPrimary,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LauncherIconOption(
    style: ThemeStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWalletColors.current
    val label = style.label
    Column(
        modifier.clip(WalletShapes.field)
            .background(if (selected) colors.accentSoft else colors.surface)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = WalletSpacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(WalletSpacing.xs)
    ) {
        AppMark(icon = style.toLauncherIcon(), size = WalletDimens.toolbarHeight)
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(WalletSpacing.xxs)) {
            Text(label, color = if (selected) colors.accent else colors.textPrimary,
                style = MaterialTheme.typography.labelMedium)
            Box(Modifier.size(WalletSpacing.md)) {
                if (selected) Icon(Icons.Rounded.Check, null, tint = colors.accent,
                    modifier = Modifier.fillMaxSize())
            }
        }
    }
}

private fun Context.findActivity(): android.app.Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is android.app.Activity) return current
        current = current.baseContext
    }
    return null
}
