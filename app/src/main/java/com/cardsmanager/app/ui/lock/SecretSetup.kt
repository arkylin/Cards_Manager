package com.cardsmanager.app.ui.lock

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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardsmanager.app.security.LockType
import com.cardsmanager.app.ui.components.GlassSurface
import com.cardsmanager.app.ui.theme.LocalWalletColors

@Composable
fun SecretSetupScreen(
    initialType: LockType,
    onCancel: () -> Unit,
    onComplete: (LockType, CharArray) -> Unit,
    submitting: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalWalletColors.current
    var type by remember { mutableStateOf(if (initialType == LockType.NONE) LockType.PIN else initialType) }
    var step by remember { mutableIntStateOf(1) }
    var first by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var resetSignal by remember { mutableIntStateOf(0) }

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 12.dp, bottom = 32.dp)
            .testTag("secret_setup"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clickable(role = Role.Button, onClick = onCancel)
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
            Text(
                text = if (step == 1) "设置应用锁" else "确认凭据",
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(40.dp))
        }

        Spacer(Modifier.height(24.dp))
        Text(
            text = when {
                step == 2 -> "再次输入以确认"
                type == LockType.PIN -> "设置 6 位数字 PIN"
                type == LockType.PASSWORD -> "设置密码（至少 6 位）"
                else -> "绘制解锁手势（至少 4 点）"
            },
            color = colors.textPrimary,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "凭据不会以明文保存；忘记后将无法解密本地数据",
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))

        if (step == 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    LockType.PIN to "PIN",
                    LockType.PASSWORD to "密码",
                    LockType.PATTERN to "手势"
                ).forEach { (candidate, label) ->
                    TypePill(
                        label = label,
                        selected = type == candidate,
                        onClick = {
                            type = candidate
                            first = ""
                            input = ""
                            error = null
                            resetSignal++
                        }
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        when (type) {
            LockType.PIN -> {
                PinDots(count = 6, filled = input.length, error = error != null)
                Spacer(Modifier.height(24.dp))
                NumericPad(
                    onDigit = { digit -> if (!submitting && input.length < 6) input += digit },
                    onDelete = { if (!submitting) input = input.dropLast(1) },
                    enabled = !submitting
                )
            }

            LockType.PASSWORD -> {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(32) },
                    modifier = Modifier.fillMaxWidth().testTag("setup_password"),
                    singleLine = true,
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
                Spacer(Modifier.height(16.dp))
                PrimaryPill(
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
                    }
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
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "至少连接 4 个点",
                    color = colors.textTertiary,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            LockType.NONE -> Unit
        }

        val errorText = error
        if (errorText != null) {
            Spacer(Modifier.height(16.dp))
            Text(errorText, color = colors.danger, style = MaterialTheme.typography.bodyMedium)
        }
        if (submitting) {
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = colors.accent,
                strokeWidth = 2.dp
            )
        }
    }
}

@Composable
private fun TypePill(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalWalletColors.current
    Box(
        Modifier
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label }
    ) {
        GlassSurface(
            Modifier.height(40.dp),
            shape = CircleShape,
            fill = if (selected) colors.accent.copy(alpha = 0.35f) else colors.glassFill
        ) {
            Box(
                Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (selected) colors.textPrimary else colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun PrimaryPill(text: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalWalletColors.current
    GlassSurface(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag("setup_confirm"),
        shape = MaterialTheme.shapes.large,
        fill = if (enabled) colors.accentButton else colors.glassFill
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = if (enabled) colors.onAccent else colors.textTertiary,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp)
            )
        }
    }
}
