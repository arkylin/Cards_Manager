package com.cardsmanager.app.ui.otp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardsmanager.app.model.OtpAccount
import com.cardsmanager.app.otp.Base32
import com.cardsmanager.app.otp.Totp
import com.cardsmanager.app.ui.components.GroupedSurface
import com.cardsmanager.app.ui.components.ListDivider
import com.cardsmanager.app.ui.components.PrimaryActionButton
import com.cardsmanager.app.ui.components.WalletBackdrop
import com.cardsmanager.app.ui.components.WalletIconButton
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletSpacing

@Composable
fun OtpScreen(
    accounts: List<OtpAccount>,
    loading: Boolean,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    onEdit: (OtpAccount) -> Unit,
    onCopy: (String) -> Unit
) {
    val colors = LocalWalletColors.current
    val now = rememberOtpClock()
    val scrollState = rememberScrollState()

    WalletBackdrop(
        backdropActive = !scrollState.isScrollInProgress,
        overlay = {
            Row(
                Modifier.align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(end = WalletSpacing.lg, top = WalletSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(WalletSpacing.xs)
            ) {
                WalletIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "设置",
                    onClick = onSettings
                )
                WalletIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "添加验证码",
                    onClick = onAdd,
                    enabled = !loading,
                    modifier = Modifier.testTag("otp_add")
                )
            }
        }
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            OtpHeader(accountCount = accounts.size)
            when {
                loading -> LoadingOtp(Modifier.fillMaxWidth().weight(1f))
                accounts.isEmpty() -> EmptyOtp(
                    onAdd = onAdd,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    scrollState = scrollState
                )
                else -> Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(scrollState)
                        .padding(horizontal = WalletSpacing.lg)
                        .padding(bottom = WalletSpacing.xl),
                    verticalArrangement = Arrangement.spacedBy(WalletSpacing.md)
                ) {
                    GroupedSurface(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()) {
                            accounts.forEachIndexed { index, account ->
                                if (index > 0) ListDivider()
                                OtpRow(
                                    account = account,
                                    now = now,
                                    onCopy = onCopy,
                                    onEdit = { onEdit(account) }
                                )
                            }
                        }
                    }
                    Text(
                        text = "验证码在本机离线生成，不会上传任何服务器。",
                        color = colors.textTertiary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OtpHeader(accountCount: Int) {
    val colors = LocalWalletColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = WalletSpacing.lg)
            .padding(top = WalletSpacing.lg, bottom = WalletSpacing.md)
    ) {
        Text(
            text = "验证码",
            style = MaterialTheme.typography.displayLarge,
            color = colors.textPrimary,
            modifier = Modifier
                .padding(end = WalletDimens.touchTarget * 2 + WalletSpacing.xs)
                .semantics { heading() }
        )
        Spacer(Modifier.height(WalletSpacing.xs))
        Text(
            text = "共 $accountCount 个账户 · 本地加密",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun LoadingOtp(modifier: Modifier = Modifier) {
    val colors = LocalWalletColors.current
    Column(
        modifier = modifier.padding(bottom = 88.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            color = colors.accent,
            strokeWidth = 2.dp
        )
        Spacer(Modifier.height(WalletSpacing.md))
        Text("正在读取本地验证码…", color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun EmptyOtp(
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState()
) {
    val colors = LocalWalletColors.current
    BoxWithConstraints(modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .heightIn(min = maxHeight)
                .padding(horizontal = WalletSpacing.xl)
                .padding(vertical = WalletSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier
                    .size(76.dp)
                    .background(colors.accentSoft, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Password,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(Modifier.height(WalletSpacing.xl))
            Text(
                text = "还没有验证码",
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(WalletSpacing.xs))
            Text(
                text = "添加 2FA 账户后，这里会显示每 30 秒刷新的动态码",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(WalletSpacing.lg))
            PrimaryActionButton(
                text = "添加验证码",
                onClick = onAdd,
                modifier = Modifier.testTag("otp_add_first")
            )
            Spacer(Modifier.height(WalletSpacing.md))
            Text(
                text = "密钥与本机加密存储绑定",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textTertiary
            )
        }
    }
}

@Composable
private fun OtpRow(
    account: OtpAccount,
    now: Long,
    onCopy: (String) -> Unit,
    onEdit: () -> Unit
) {
    val colors = LocalWalletColors.current
    val source = remember(account.id) { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val period = account.period.coerceAtLeast(1)
    val counter = Totp.counterFor(now, period)
    val code = remember(account.secret, account.algorithm, account.digits, account.period, counter) {
        Base32.decode(account.secret)
            ?.takeIf { it.size >= Totp.MIN_SECRET_BYTES }
            ?.let { secret -> Totp.hotp(secret, counter, account.digits, account.algorithm) }
    }
    val remaining = ((Totp.millisRemaining(now, period) + 999L) / 1000L).toInt().coerceAtLeast(0)
    val progress = Totp.progress(now, period)

    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = WalletDimens.otpCodeRowHeight)
            .background(if (focused) colors.accentSoft else Color.Transparent)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = code != null,
                role = Role.Button,
                onClickLabel = "复制验证码",
                onClick = { code?.let(onCopy) }
            )
            .padding(start = WalletSpacing.md, end = WalletSpacing.xs, top = WalletSpacing.sm, bottom = WalletSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = account.title,
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            account.subtitle?.let { subtitle ->
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(WalletSpacing.xxs))
            Text(
                text = code?.let(Totp::formatCode) ?: "••• •••",
                color = if (code != null) colors.textPrimary else colors.textTertiary,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    letterSpacing = 2.sp
                ),
                maxLines = 1
            )
        }
        OtpCountdownRing(
            progress = progress,
            remaining = remaining,
            modifier = Modifier.padding(start = WalletSpacing.xs)
        )
        Box(
            Modifier
                .size(WalletDimens.touchTarget)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "编辑 ${account.title}",
                    onClick = onEdit
                )
                .semantics { contentDescription = "编辑 ${account.title}" },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun OtpCountdownRing(
    progress: Float,
    remaining: Int,
    modifier: Modifier = Modifier,
    diameter: androidx.compose.ui.unit.Dp = WalletDimens.otpRingSize
) {
    val colors = LocalWalletColors.current
    val tint = when {
        remaining <= 5 -> colors.danger
        remaining <= 10 -> colors.warning
        else -> colors.accent
    }
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 3.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = colors.divider,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )
            drawArc(
                color = tint,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Text(
            text = remaining.toString(),
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.semantics { contentDescription = "剩余 $remaining 秒" }
        )
    }
}
