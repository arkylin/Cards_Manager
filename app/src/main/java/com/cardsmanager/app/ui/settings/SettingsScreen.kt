package com.cardsmanager.app.ui.settings

import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import android.app.Activity
import com.cardsmanager.app.data.WalletExporter
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.security.BiometricHelper
import com.cardsmanager.app.security.CryptoManager
import com.cardsmanager.app.security.LockType
import com.cardsmanager.app.settings.LockTimeout
import com.cardsmanager.app.settings.SettingsStore
import com.cardsmanager.app.settings.ThemeMode
import com.cardsmanager.app.settings.ThemeStyle
import com.cardsmanager.app.ui.components.GlassSurface
import com.cardsmanager.app.ui.lock.SecretSetupScreen
import com.cardsmanager.app.ui.theme.LocalWalletColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    settings: SettingsStore,
    crypto: CryptoManager,
    exporter: WalletExporter,
    cards: List<CardRecord>,
    onBack: () -> Unit,
    onLockChanged: () -> Unit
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

    val lockType = remember(securityVersion) { crypto.lockType() }
    val biometricEnabled = remember(securityVersion) { crypto.isBiometricEnabled() }
    val activity = context.findActivity()
    val biometric = remember(activity, crypto) { activity?.let { BiometricHelper(it, crypto) } }
    val canBiometric = biometric?.canAuthenticate() == true

    fun refreshSecurity() {
        securityVersion++
        onLockChanged()
    }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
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

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 32.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clickable(role = Role.Button, onClick = onBack)
                    .semantics { contentDescription = "返回" }
            ) {
                GlassSurface(Modifier.size(40.dp), shape = CircleShape) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.ArrowBackIosNew,
                            contentDescription = null,
                            tint = colors.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Text("设置", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(40.dp))
        }
        Spacer(Modifier.height(20.dp))

        SectionTitle("外观", Icons.Rounded.Palette)
        GlassSurface(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("模式", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoicePill("跟随系统", settings.themeMode == ThemeMode.SYSTEM) {
                        settings.updateThemeMode(ThemeMode.SYSTEM)
                    }
                    ChoicePill("浅色", settings.themeMode == ThemeMode.LIGHT) {
                        settings.updateThemeMode(ThemeMode.LIGHT)
                    }
                    ChoicePill("深色", settings.themeMode == ThemeMode.DARK) {
                        settings.updateThemeMode(ThemeMode.DARK)
                    }
                }
                HorizontalDivider(color = colors.divider)
                Text("风格", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoicePill("玻璃", settings.themeStyle == ThemeStyle.GLASS) {
                        settings.updateThemeStyle(ThemeStyle.GLASS)
                    }
                    ChoicePill("极简", settings.themeStyle == ThemeStyle.MINIMAL) {
                        settings.updateThemeStyle(ThemeStyle.MINIMAL)
                    }
                    ChoicePill("暖阳", settings.themeStyle == ThemeStyle.WARM) {
                        settings.updateThemeStyle(ThemeStyle.WARM)
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionTitle("安全", Icons.Rounded.Lock)
        GlassSurface(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingRow(
                    title = "应用锁",
                    value = when (lockType) {
                        LockType.NONE -> "未开启"
                        LockType.PIN -> "PIN（${crypto.pinLength()} 位）"
                        LockType.PASSWORD -> "密码"
                        LockType.PATTERN -> "手势"
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoicePill(if (lockType == LockType.NONE) "设置应用锁" else "修改凭据", true) {
                        showSetup = true
                    }
                    if (lockType != LockType.NONE) {
                        ChoicePill("关闭应用锁", false) { confirmDisable = true }
                    }
                }
                if (canBiometric) {
                    HorizontalDivider(color = colors.divider)
                    SettingRow(
                        title = "指纹解锁",
                        value = if (biometricEnabled) "已开启" else "未开启"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoicePill(if (biometricEnabled) "关闭指纹" else "开启指纹", false) {
                            if (lockType == LockType.NONE) {
                                toast("请先设置应用锁")
                            } else if (biometricEnabled) {
                                crypto.disableBiometric()
                                refreshSecurity()
                            } else {
                                biometric?.enable { ok ->
                                    if (ok) {
                                        refreshSecurity()
                                        toast("指纹解锁已开启")
                                    } else {
                                        toast("指纹启用失败")
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = colors.divider)
                Text("自动锁定", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LockTimeout.entries.forEach { timeout ->
                        ChoicePill(timeout.label, settings.lockTimeout == timeout) {
                            settings.updateLockTimeout(timeout)
                        }
                    }
                }
                Text(
                    "凭据不会以明文保存。忘记 PIN / 密码 / 手势后，本地数据无法解密。",
                    color = colors.textTertiary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionTitle("数据", Icons.Rounded.FileDownload)
        GlassSurface(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "导出会解密卡面照片；请妥善保管导出文件。",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoicePill("导出明文 ZIP", true) { showPlainWarning = true }
                    ChoicePill("加密导出 ZIP", false) { showPasswordDialog = true }
                }
                if (exporting) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = colors.accent,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.size(10.dp))
                        Text("正在导出…", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionTitle("关于", Icons.Rounded.Info)
        GlassSurface(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingRow("版本", "1.0.0")
                SettingRow("本地存储", "AES-256-GCM 加密")
                SettingRow("网络权限", "无（已禁用）")
            }
        }
    }

    if (confirmDisable) {
        AlertDialog(
            onDismissRequest = { confirmDisable = false },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("关闭应用锁？", style = MaterialTheme.typography.titleLarge) },
            text = { Text("关闭后仍会保留本地加密，但打开应用不再需要凭据。", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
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
                }) { Text("关闭", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisable = false }) {
                    Text("取消", color = colors.textSecondary)
                }
            }
        )
    }

    if (showPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("加密导出", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("设置 ZIP 文件的加密密码（至少 6 位）。", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it.take(64) },
                        singleLine = true,
                        label = { Text("密码") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = exportFieldColors(colors.glassFill, colors.accent, colors.glassBorder, colors.textPrimary)
                    )
                    OutlinedTextField(
                        value = passwordConfirm,
                        onValueChange = { passwordConfirm = it.take(64) },
                        singleLine = true,
                        label = { Text("确认密码") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = exportFieldColors(colors.glassFill, colors.accent, colors.glassBorder, colors.textPrimary)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = password.length >= 6 && password == passwordConfirm,
                    onClick = {
                        pendingPassword = password.toCharArray()
                        password = ""
                        passwordConfirm = ""
                        showPasswordDialog = false
                        startEncryptedExport()
                    }
                ) { Text("导出", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = {
                    password = ""
                    passwordConfirm = ""
                    showPasswordDialog = false
                }) { Text("取消", color = colors.textSecondary) }
            }
        )
    }

    if (showPlainWarning) {
        AlertDialog(
            onDismissRequest = { showPlainWarning = false },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("导出明文 ZIP？", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "明文 ZIP 不含加密，保存到下载目录后可被其他应用或电脑读取。需要保密时请使用加密导出。",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showPlainWarning = false
                    startPlainExport()
                }) { Text("仍要导出", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showPlainWarning = false }) {
                    Text("取消", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SectionTitle(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    val colors = LocalWalletColors.current
    Row(
        Modifier.padding(start = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
        Text(title, color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun SettingRow(title: String, value: String) {
    val colors = LocalWalletColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.weight(1f))
        Text(value, color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ChoicePill(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalWalletColors.current
    Box(
        Modifier
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label }
    ) {
        GlassSurface(
            Modifier.height(36.dp),
            shape = CircleShape,
            fill = if (selected) colors.accentButton else colors.glassFill
        ) {
            Box(
                Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = if (selected) colors.onAccent else colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun exportFieldColors(
    container: androidx.compose.ui.graphics.Color,
    focus: androidx.compose.ui.graphics.Color,
    border: androidx.compose.ui.graphics.Color,
    text: androidx.compose.ui.graphics.Color
) = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = container,
    unfocusedContainerColor = container,
    focusedBorderColor = focus,
    unfocusedBorderColor = border,
    cursorColor = focus,
    focusedTextColor = text,
    unfocusedTextColor = text
)

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
