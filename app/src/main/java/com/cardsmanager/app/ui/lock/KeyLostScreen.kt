package com.cardsmanager.app.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.ui.components.GlassSurface
import com.cardsmanager.app.ui.components.WalletBackdrop
import com.cardsmanager.app.ui.components.WalletDialog
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletShapes
import com.cardsmanager.app.ui.theme.WalletSpacing
import com.cardsmanager.app.ui.theme.WalletDimens

@Composable
fun KeyLostScreen(
    onReset: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWalletColors.current
    var confirmReset by remember { mutableStateOf(false) }

    WalletBackdrop {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = WalletSpacing.xl, vertical = WalletSpacing.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(80.dp).background(colors.dangerSoft, WalletShapes.circle),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = colors.danger,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(Modifier.height(WalletSpacing.xl))
                Text(
                    text = "无法解密本地数据",
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.headlineLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(WalletSpacing.sm))
                Text(
                    text = "本地安全密钥已失效或丢失，现有卡片与照片无法恢复。你可以重置本地数据后重新开始。",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(WalletSpacing.xl))
                GlassSurface(
                    modifier = Modifier.fillMaxWidth().height(WalletDimens.primaryActionHeight),
                    shape = WalletShapes.toolbar,
                    fill = colors.surface,
                    interactive = true,
                    onClick = { confirmReset = true },
                    onClickLabel = "重置本地数据",
                    elevation = 0.dp
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "重置本地数据",
                            color = colors.danger,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                Spacer(Modifier.height(WalletSpacing.sm))
                GlassSurface(
                    modifier = Modifier.fillMaxWidth().height(WalletDimens.primaryActionHeight),
                    shape = WalletShapes.toolbar,
                    fill = colors.surface,
                    interactive = true,
                    onClick = onExit,
                    onClickLabel = "退出应用",
                    elevation = 0.dp
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "退出应用",
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }

    if (confirmReset) {
        WalletDialog(
            title = "重置本地数据？",
            message = "所有卡片、卡面照片与设置都会从本机删除，且无法恢复。",
            confirmText = "重置",
            onConfirm = {
                confirmReset = false
                onReset()
            },
            onDismiss = { confirmReset = false },
            destructive = true
        )
    }
}
