@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.cardsmanager.app.ui.settings

import android.content.Intent
import android.content.pm.PackageInfo
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import com.cardsmanager.app.settings.SettingsStore
import com.cardsmanager.app.ui.components.ListDivider
import com.cardsmanager.app.ui.components.SectionHeader
import com.cardsmanager.app.ui.components.SegmentedControl
import com.cardsmanager.app.ui.components.WalletDialog
import com.cardsmanager.app.ui.components.WalletSwitch
import com.cardsmanager.app.ui.components.WalletTextField
import com.cardsmanager.app.ui.components.GroupedSurface
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletShapes
import com.cardsmanager.app.ui.theme.WalletSpacing
import com.cardsmanager.app.update.ApkInstaller
import com.cardsmanager.app.update.DownloadProgress
import com.cardsmanager.app.update.UpdateChecker
import com.cardsmanager.app.update.UpdateInfo
import com.cardsmanager.app.update.UpdateSource
import kotlinx.coroutines.launch

/**
 * 内置的 OTA 检测区：选择更新源、手动检查、下载并交给系统安装。
 */
@Composable
fun UpdateSettingsSection(
    settings: SettingsStore,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalWalletColors.current
    val scope = rememberCoroutineScope()
    val checker = remember { UpdateChecker() }
    val installer = remember { ApkInstaller(context) }

    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<DownloadProgress?>(null) }
    var available by remember { mutableStateOf<UpdateInfo?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val packageInfo: PackageInfo? = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.getOrNull()
    }
    val currentVersionName = packageInfo?.versionName.orEmpty().ifBlank { "—" }
    val currentVersionCode = packageInfo?.let {
        PackageInfoCompat.getLongVersionCode(it).toInt()
    } ?: 0

    fun check() {
        if (checking) return
        checking = true
        message = null
        scope.launch {
            runCatching {
                checker.check(settings.updateSource, settings.customUpdateUrl, currentVersionCode)
            }.onSuccess { info ->
                settings.markUpdateChecked()
                if (info == null) {
                    message = "已是最新版本"
                    available = null
                } else {
                    available = info
                    settings.clearSkippedUpdate()
                }
            }.onFailure { error ->
                message = "检测失败：${error.message ?: "网络不可用"}；可打开发布页手动下载"
            }
            checking = false
        }
    }

    fun startDownload(info: UpdateInfo) {
        if (downloading) return
        // 先确认安装权限，再下载几十兆的包，避免白等一场
        if (!installer.canInstallPackages()) {
            available = null
            message = "请先允许本应用安装未知来源应用，然后重新检查更新"
            installer.openInstallPermissionSettings()
            return
        }
        available = null
        // 上次已经下完、只是在系统安装器上取消了：直接把那份包再交给安装器
        installer.existingDownload("CardsManager-${info.versionName}.apk")?.let { cached ->
            progress = null
            message = "正在打开安装器…"
            if (!installer.install(cached)) {
                message = "无法启动安装器，请手动到设置中允许安装未知来源应用"
            }
            return
        }
        downloading = true
        progress = null
        message = null
        scope.launch {
            runCatching {
                // info.downloadUrl 在解析发版信息时已按更新源处理过
                val url = info.downloadUrl
                val fileName = "CardsManager-${info.versionName}.apk"
                installer.download(url, fileName) { snapshot -> progress = snapshot }
            }.onSuccess { file ->
                message = "正在打开安装器…"
                if (!installer.install(file)) {
                    message = "无法启动安装器，请手动到设置中允许安装未知来源应用"
                }
            }.onFailure { error ->
                message = "下载失败：${error.message ?: "请更换更新源重试"}"
            }
            downloading = false
        }
    }

    fun openReleasePage() {
        val url = checker.releasePageUrl(settings.updateSource)
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            message = "没有可用的浏览器，可手动访问 $url"
        }
    }

    SectionHeader(
        "更新",
        supporting = "卡片数据始终留在本地；安装包下载到应用缓存，装好后自动删除。"
    )
    GroupedSurface(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(WalletSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(WalletSpacing.sm)
            ) {
                Box(
                    Modifier.size(WalletSpacing.xxl)
                        .background(colors.accentSoft, WalletShapes.small),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(WalletDimens.iconSize)
                    )
                }
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(WalletSpacing.xxs)
                ) {
                    Text(
                        "当前版本 $currentVersionName",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        message ?: "检测到新版本时可下载安装",
                        color = if (message?.startsWith("检测失败") == true ||
                            message?.startsWith("下载失败") == true
                        ) {
                            MaterialTheme.colorScheme.error
                        } else {
                            colors.textSecondary
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Box(
                    Modifier
                        .testTag("settings_check_update")
                        .clickable(enabled = !checking && !downloading, role = Role.Button) { check() }
                        .padding(horizontal = WalletSpacing.sm, vertical = WalletSpacing.xs)
                        .semantics {
                            contentDescription = "检查更新"
                            role = Role.Button
                        }
                ) {
                    Text(
                        when {
                            checking -> "检测中…"
                            downloading -> "下载中…"
                            else -> "检查更新"
                        },
                        color = if (checking || downloading) colors.textTertiary else colors.accent,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            if (downloading) {
                // 速度、已下载量、剩余时间都在这里：几十兆的包走代理要几十秒，
                // 只有一根进度条看不出是卡住了还是在慢慢走
                val snapshot = progress
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = WalletSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(WalletSpacing.xxs)
                ) {
                    LinearProgressIndicator(
                        progress = { snapshot?.fraction ?: 0f },
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.accent
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            snapshot?.headline ?: "正在连接更新源…",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        if (snapshot != null) {
                            Text(
                                snapshot.detail,
                                color = colors.textTertiary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(WalletSpacing.xs))
            }

            ListDivider(startPadding = 16)

            Row(
                Modifier
                    .fillMaxWidth()
                    .testTag("settings_open_release")
                    .clickable(role = Role.Button) { openReleasePage() }
                    .semantics { contentDescription = "打开发布页" }
                    .padding(WalletSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(WalletSpacing.sm)
            ) {
                Box(
                    Modifier.size(WalletSpacing.xxl)
                        .background(colors.fieldFill, WalletShapes.small),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(WalletDimens.iconSize)
                    )
                }
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(WalletSpacing.xxs)
                ) {
                    Text(
                        "打开发布页",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        "OTA 取不到最新版本时，去浏览器手动下载 APK",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(WalletDimens.iconSize)
                )
            }

            ListDivider(startPadding = 16)

            Column(
                Modifier.padding(WalletSpacing.md),
                verticalArrangement = Arrangement.spacedBy(WalletSpacing.sm)
            ) {
                Text("更新源", color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                Text(
                    "国内网络建议选择代理或镜像；检测失败时可以换一个源重试。",
                    color = colors.textTertiary,
                    style = MaterialTheme.typography.bodySmall
                )
                UpdateSource.entries.forEach { source ->
                    UpdateSourceRow(
                        source = source,
                        selected = settings.updateSource == source,
                        onClick = { settings.updateUpdateSource(source) },
                        testTag = "update_source_${source.name}"
                    )
                }
                if (settings.updateSource == UpdateSource.CUSTOM) {
                    WalletTextField(
                        label = "自定义地址",
                        value = settings.customUpdateUrl,
                        placeholder = "https://example.com/releases/latest.json",
                        onValueChange = { settings.updateCustomUpdateUrl(it.trim()) }
                    )
                }
            }

            ListDivider(startPadding = 16)

            Row(
                Modifier.fillMaxWidth().padding(WalletSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(WalletSpacing.sm)
            ) {
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(WalletSpacing.xxs)
                ) {
                    Text("启动时检查更新", color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "打开应用后静默检测一次，不会自动下载安装",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                WalletSwitch(
                    checked = settings.autoCheckUpdate,
                    onCheckedChange = settings::updateAutoCheckUpdate,
                    contentDescription = "启动时检查更新",
                    modifier = Modifier.testTag("settings_auto_update")
                )
            }
        }
    }
    Spacer(Modifier.height(WalletSpacing.xs))
    Text(
        "第三方代理仅转发 GitHub 的发布信息与安装包，不接触本机卡片数据。",
        color = colors.textTertiary,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(horizontal = WalletSpacing.xxs)
    )

    val info = available
    if (info != null) {
        // 发版说明可能很长，只取开头几行，避免对话框被整段说明撑满屏
        val summary = info.notes.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith(">") }
            .take(5)
            .joinToString("\n")
        // 不要叫 message：会和上面展示在行内的 message 状态重名，读起来容易搞混
        // 已下好的包存在时就只是重新拉起安装器，按钮文案也跟着改
        val cachedPackage = remember(info.versionName) {
            installer.existingDownload("CardsManager-${info.versionName}.apk")
        }
        val dialogMessage = buildString {
            if (info.sizeLabel.isNotBlank()) append(info.sizeLabel)
            if (summary.isNotBlank()) {
                if (isNotEmpty()) append("\n\n")
                append(summary)
            }
            if (isEmpty()) append("是否下载并安装？")
        }
        WalletDialog(
            title = "发现新版本 ${info.versionName}",
            message = dialogMessage,
            confirmText = if (cachedPackage != null) "继续安装" else "下载并安装",
            confirmEnabled = !downloading,
            onConfirm = { startDownload(info) },
            onDismiss = {
                if (!downloading) {
                    settings.skipUpdateVersion(info.versionCode)
                    available = null
                }
            }
        )
    }
}

@Composable
private fun UpdateSourceRow(
    source: UpdateSource,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = LocalWalletColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                contentDescription = source.label
                role = Role.RadioButton
            }
            .padding(vertical = WalletSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WalletSpacing.sm)
    ) {
        Box(
            Modifier
                .size(22.dp)
                .background(
                    if (selected) colors.accent else colors.surfaceHigh,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.onAccent,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                source.label,
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                source.summary,
                color = colors.textTertiary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
