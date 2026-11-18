@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cardsmanager.app.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.security.LockType
import com.cardsmanager.app.security.AppLockGate
import com.cardsmanager.app.ui.components.PrimaryActionButton
import com.cardsmanager.app.ui.components.WalletBackdrop
import com.cardsmanager.app.ui.components.WalletTextField
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletShapes
import com.cardsmanager.app.ui.theme.WalletSpacing

@Composable
fun LockScreen(
    lockType: LockType,
    pinLength: Int,
    biometricEnabled: Boolean,
    submitting: Boolean,
    error: String?,
    onSecret: (CharArray) -> Unit,
    onBiometric: () -> Unit,
    modifier: Modifier = Modifier,
    autoPromptSessionId: Int = -1
) {
    val colors = LocalWalletColors.current
    var pin by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var resetSignal by remember { mutableIntStateOf(0) }
    fun submitPassword() {
        if (password.isNotEmpty() && !submitting) {
            val secret = password.toCharArray()
            password = ""
            onSecret(secret)
        }
    }

    LaunchedEffect(pin, submitting) {
        if (pin.length == pinLength && pinLength > 0 && !submitting) {
            val secret = pin.toCharArray()
            pin = ""
            onSecret(secret)
        }
    }

    LaunchedEffect(autoPromptSessionId, biometricEnabled) {
        if (biometricEnabled && autoPromptSessionId != -1 &&
            AppLockGate.biometricAutoPrompt.shouldPrompt(autoPromptSessionId)) {
            AppLockGate.biometricAutoPrompt.markPrompted(autoPromptSessionId)
            onBiometric()
        }
    }

    WalletBackdrop {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = WalletSpacing.xl)
                    .padding(vertical = WalletSpacing.xxl)
                    .testTag("lock_screen"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
            Box(
                modifier = Modifier.size(72.dp).background(colors.surface, WalletShapes.circle),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Spacer(Modifier.height(WalletSpacing.lg))
            Text(
                text = "解锁卡包",
                color = colors.textPrimary,
                style = MaterialTheme.typography.displayMedium
            )
            Spacer(Modifier.height(WalletSpacing.xs))
            Text(
                text = when (lockType) {
                    LockType.PIN -> "输入 $pinLength 位 PIN 解锁"
                    LockType.PASSWORD -> "输入密码解锁"
                    LockType.PATTERN -> "绘制手势解锁"
                    LockType.NONE -> ""
                },
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(WalletSpacing.xl))

            if (biometricEnabled) {
                BiometricAction(enabled = !submitting, onClick = onBiometric)
                Spacer(Modifier.height(WalletSpacing.xl))
            }

            when (lockType) {
                LockType.PIN -> {
                    PinDots(count = pinLength.coerceAtLeast(1), filled = pin.length, error = error != null)
                    Spacer(Modifier.height(WalletSpacing.xl))
                    NumericPad(
                        onDigit = { digit ->
                            if (!submitting && pin.length < pinLength) pin += digit
                        },
                        onDelete = { if (!submitting) pin = pin.dropLast(1) },
                        enabled = !submitting
                    )
                }

                LockType.PASSWORD -> {
                    WalletTextField(
                        label = "密码",
                        value = password,
                        placeholder = "输入密码",
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth().testTag("lock_password"),
                        enabled = !submitting,
                        leadingIcon = Icons.Rounded.Lock,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        keyboardActions = KeyboardActions(onDone = { submitPassword() })
                    )
                    Spacer(Modifier.height(WalletSpacing.lg))
                    PrimaryActionButton(
                        text = "解锁",
                        enabled = password.isNotEmpty() && !submitting,
                        onClick = { submitPassword() }
                    )
                }

                LockType.PATTERN -> {
                    PatternPad(
                        error = error != null,
                        onComplete = { pattern ->
                            if (!submitting) {
                                onSecret(pattern.toCharArray())
                                resetSignal++
                            }
                        },
                        onIncomplete = { resetSignal++ },
                        resetSignal = resetSignal
                    )
                    Spacer(Modifier.height(WalletSpacing.xs))
                    Text(
                        "至少连接 4 个点，松开即可",
                        color = colors.textTertiary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                LockType.NONE -> Unit
            }

            if (error != null) {
                Spacer(Modifier.height(WalletSpacing.md))
                Text(
                    text = error,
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
                    Text("正在验证…", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }

            }
        }
    }
}

@Composable
private fun BiometricAction(enabled: Boolean, onClick: () -> Unit) {
    PrimaryActionButton(
        text = "使用指纹解锁",
        icon = Icons.Rounded.Fingerprint,
        modifier = Modifier.testTag("lock_biometric"),
        onClick = onClick,
        enabled = enabled
    )
}
