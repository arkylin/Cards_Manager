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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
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
import com.cardsmanager.app.ui.components.GlassSurface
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
    modifier: Modifier = Modifier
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

    WalletBackdrop {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .heightIn(min = maxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp)
                    .padding(top = 32.dp, bottom = 28.dp)
                    .testTag("lock_screen"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
            GlassSurface(
                modifier = Modifier.size(78.dp),
                shape = WalletShapes.circle,
                fill = colors.accentSoft,
                elevation = 10.dp
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Spacer(Modifier.height(WalletSpacing.lg))
            Text(
                text = "卡包",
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

            when (lockType) {
                LockType.PIN -> {
                    PinDots(count = pinLength.coerceAtLeast(1), filled = pin.length, error = error != null)
                    Spacer(Modifier.height(26.dp))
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

            if (biometricEnabled) {
                Spacer(Modifier.height(WalletSpacing.xl))
                BiometricAction(enabled = !submitting, onClick = onBiometric)
            }
            }
        }
    }
}

@Composable
private fun BiometricAction(enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalWalletColors.current
    GlassSurface(
        modifier = Modifier.height(48.dp),
        shape = WalletShapes.circle,
        fill = colors.glassFillStrong,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp),
        interactive = true,
        onClick = onClick,
        onClickLabel = "使用指纹解锁",
        enabled = enabled,
        elevation = 6.dp
    ) {
        Row(
            modifier = Modifier.height(48.dp).padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Rounded.Fingerprint,
                contentDescription = null,
                tint = if (enabled) colors.textPrimary else colors.textTertiary,
                modifier = Modifier.size(21.dp)
            )
            Text(
                "指纹解锁",
                color = if (enabled) colors.textPrimary else colors.textTertiary,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}
