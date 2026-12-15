@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cardsmanager.app.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.security.LockType
import com.cardsmanager.app.ui.components.PrimaryActionButton
import com.cardsmanager.app.ui.components.ScrollEdgeScrim
import com.cardsmanager.app.ui.components.SegmentedControl
import com.cardsmanager.app.ui.components.WalletBackdrop
import com.cardsmanager.app.ui.components.WalletTextField
import com.cardsmanager.app.ui.components.WalletToolbar
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletSpacing
import com.cardsmanager.app.ui.theme.WalletDimens

@Composable
fun SecretSetupScreen(
    initialType: LockType,
    onCancel: () -> Unit,
    onComplete: (LockType, CharArray) -> Unit,
    modifier: Modifier = Modifier,
    submitting: Boolean = false
) {
    val colors = LocalWalletColors.current
    var type by remember { mutableStateOf(if (initialType == LockType.NONE) LockType.PIN else initialType) }
    var step by remember { mutableIntStateOf(1) }
    var first by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var resetSignal by remember { mutableIntStateOf(0) }
    val setupScrollState = rememberScrollState()
    val density = LocalDensity.current
    val toolbarTitle by remember(setupScrollState, density) {
        derivedStateOf {
            if (setupScrollState.value > with(density) { 72.dp.roundToPx() }) {
                if (step == 1) "设置应用锁" else "确认凭据"
            } else {
                null
            }
        }
    }

    fun submitIfComplete() {
        if (input.length != 6 || type != LockType.PIN) return
        if (step == 1) {
            first = input
            input = ""
            error = null
            step = 2
        } else if (input == first) {
            val secret = input.toCharArray()
            onComplete(type, secret)
            input = ""
        } else {
            error = "两次输入不一致，请重新设置"
            first = ""
            input = ""
            step = 1
        }
    }

    LaunchedEffect(input, step, type) {
        submitIfComplete()
    }

    WalletBackdrop(
        backdropActive = !setupScrollState.isScrollInProgress,
        overlay = {
            // 上层遮罩盖住状态栏高度，滚动内容从它下面穿过，状态栏和工具栏连成一片
            ScrollEdgeScrim(
                Modifier.align(Alignment.TopCenter).statusBarsPadding()
            )
            WalletToolbar(
                onBack = onCancel,
                title = toolbarTitle,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = WalletDimens.screenPadding)
            )
        }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().testTag("secret_setup")) {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .verticalScroll(setupScrollState)
                    .heightIn(min = maxHeight)
                    .padding(horizontal = WalletSpacing.xl)
                    .padding(top = WalletDimens.toolbarHeight + WalletSpacing.xl, bottom = WalletSpacing.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (step == 1) "设置应用锁" else "确认凭据",
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.displayLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(WalletSpacing.xs))
                Text(
                    text = when {
                        step == 2 -> "再次输入同一凭据，确认后立即生效。"
                        type == LockType.PIN -> "设置 6 位数字 PIN。"
                        type == LockType.PASSWORD -> "设置至少 6 位密码。"
                        else -> "绘制至少连接 4 个点的手势。"
                    },
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(WalletSpacing.sm))
                Text(
                    "凭据不会以明文保存；忘记后将无法解密本地数据。",
                    color = colors.textTertiary,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(WalletSpacing.xl))

                if (step == 1) {
                    SegmentedControl<LockType>(
                        options = listOf(
                            LockType.PIN to "PIN",
                            LockType.PASSWORD to "密码",
                            LockType.PATTERN to "手势"
                        ),
                        selected = type,
                        onSelect = { candidate ->
                            type = candidate
                            first = ""
                            input = ""
                            error = null
                            resetSignal++
                        }
                    )
                    Spacer(Modifier.height(WalletSpacing.xl))
                }

                when (type) {
                    LockType.PIN -> {
                        PinDots(count = 6, filled = input.length, error = error != null)
                        Spacer(Modifier.height(WalletSpacing.xl))
                        NumericPad(
                            onDigit = { digit -> if (!submitting && input.length < 6) input += digit },
                            onDelete = { if (!submitting) input = input.dropLast(1) },
                            enabled = !submitting
                        )
                    }

                    LockType.PASSWORD -> {
                        WalletTextField(
                            label = if (step == 1) "密码" else "再次输入密码",
                            value = input,
                            placeholder = "至少 6 位",
                            onValueChange = { input = it.take(32) },
                            modifier = Modifier.fillMaxWidth().testTag("setup_password"),
                            enabled = !submitting,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            keyboardActions = KeyboardActions(onDone = {
                                if (input.length >= 6 && !submitting) {
                                    if (step == 1) {
                                        first = input
                                        input = ""
                                        step = 2
                                        error = null
                                    } else if (input == first) {
                                        onComplete(type, input.toCharArray())
                                        input = ""
                                    } else {
                                        error = "两次输入不一致，请重新设置"
                                        first = ""
                                        input = ""
                                        step = 1
                                    }
                                }
                            })
                        )
                        Spacer(Modifier.height(WalletSpacing.md))
                        PrimaryActionButton(
                            text = if (step == 1) "下一步" else "确认密码",
                            enabled = input.length >= 6 && !submitting,
                            onClick = {
                                if (step == 1) {
                                    first = input
                                    input = ""
                                    step = 2
                                    error = null
                                } else if (input == first) {
                                    onComplete(type, input.toCharArray())
                                    input = ""
                                } else {
                                    error = "两次输入不一致，请重新设置"
                                    first = ""
                                    input = ""
                                    step = 1
                                }
                            },
                            modifier = Modifier.testTag("setup_confirm")
                        )
                    }

                    LockType.PATTERN -> {
                        PatternPad(
                            error = error != null,
                            onComplete = { pattern ->
                                if (step == 1) {
                                    first = pattern
                                    step = 2
                                    error = null
                                } else if (pattern == first) {
                                    onComplete(type, pattern.toCharArray())
                                } else {
                                    error = "两次手势不一致，请重新设置"
                                    first = ""
                                    step = 1
                                }
                                resetSignal++
                            },
                            onIncomplete = { resetSignal++ },
                            resetSignal = resetSignal
                        )
                        Spacer(Modifier.height(WalletSpacing.xs))
                        Text(
                            "至少连接 4 个点",
                            color = colors.textTertiary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    LockType.NONE -> Unit
                }

                val errorText = error
                if (errorText != null) {
                    Spacer(Modifier.height(WalletSpacing.md))
                    Text(
                        errorText,
                        color = colors.danger,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
                if (submitting) {
                    Spacer(Modifier.height(WalletSpacing.md))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = colors.accent, strokeWidth = 2.dp)
                        Text("正在保存凭据…", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

        }
    }
}
