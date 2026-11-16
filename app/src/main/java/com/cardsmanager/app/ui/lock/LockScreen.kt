package com.cardsmanager.app.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardsmanager.app.security.LockType
import com.cardsmanager.app.ui.components.GlassSurface
import com.cardsmanager.app.ui.theme.LocalWalletColors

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

    LaunchedEffect(pin, submitting) {
        if (pin.length == pinLength && pinLength > 0 && !submitting) {
            val secret = pin.toCharArray()
            pin = ""
            onSecret(secret)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp)
            .padding(top = 48.dp, bottom = 32.dp)
            .testTag("lock_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GlassSurface(Modifier.size(84.dp), shape = CircleShape) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.AccountBalanceWallet,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = "卡包",
            color = colors.textPrimary,
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 30.sp),
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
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
        Spacer(Modifier.height(28.dp))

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
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth().testTag("lock_password"),
                    singleLine = true,
                    enabled = !submitting,
                    label = { Text("密码") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.glassFill,
                        unfocusedContainerColor = colors.glassFill,
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.glassBorder,
                        cursorColor = colors.accent,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    )
                )
                Spacer(Modifier.height(18.dp))
                UnlockButton(
                    enabled = password.isNotEmpty() && !submitting,
                    onClick = {
                        val secret = password.toCharArray()
                        password = ""
                        onSecret(secret)
                    }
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
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "至少连接 4 个点，松开即可",
                    color = colors.textTertiary,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            LockType.NONE -> Unit
        }

        if (error != null) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = error,
                color = colors.danger,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }
        if (submitting) {
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(26.dp),
                color = colors.accent,
                strokeWidth = 2.dp
            )
        }

        if (biometricEnabled) {
            Spacer(Modifier.height(28.dp))
            Box(
                Modifier
                    .size(56.dp)
                    .clickable(enabled = !submitting, role = Role.Button, onClick = onBiometric)
                    .semantics { contentDescription = "指纹解锁" }
                    .testTag("lock_biometric"),
                contentAlignment = Alignment.Center
            ) {
                GlassSurface(
                    Modifier.size(56.dp),
                    shape = CircleShape,
                    fill = colors.glassFillStrong
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            tint = colors.textPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text(
            text = "本地数据已加密存储",
            color = colors.textTertiary,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun UnlockButton(enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalWalletColors.current
    GlassSurface(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "解锁" }
            .testTag("lock_unlock"),
        shape = MaterialTheme.shapes.large,
        fill = if (enabled) colors.accentButton else colors.glassFill
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "解锁",
                color = if (enabled) colors.onAccent else colors.textTertiary,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
