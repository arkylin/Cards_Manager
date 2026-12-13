package com.cardsmanager.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens

/** 底部主导航的两个入口。 */
enum class WalletTab(val label: String, val icon: ImageVector, val testTag: String) {
    CARDS("卡包", Icons.Rounded.AccountBalanceWallet, "tab_cards"),
    OTP("验证码", Icons.Rounded.Password, "tab_otp")
}

@Composable
fun WalletTabBar(
    selected: WalletTab,
    onSelect: (WalletTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWalletColors.current
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surface)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(WalletDimens.hairline)
                .background(colors.divider)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .height(WalletDimens.tabBarHeight)
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            WalletTab.entries.forEach { tab ->
                TabItem(
                    tab = tab,
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TabItem(
    tab: WalletTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWalletColors.current
    val source = remember(tab) { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val tint by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.textTertiary,
        animationSpec = tween(140),
        label = "tab-tint"
    )
    val iconBackground by animateColorAsState(
        targetValue = if (selected) colors.accentSoft else Color.Transparent,
        animationSpec = tween(140),
        label = "tab-icon-background"
    )
    Column(
        modifier
            .heightIn(min = WalletDimens.touchTarget)
            .selectable(
                selected = selected,
                interactionSource = source,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics {
                contentDescription = tab.label
                stateDescription = if (selected) "已选择" else "未选择"
            }
            .testTag(tab.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier
                .size(30.dp)
                .background(iconBackground, CircleShape)
                .then(
                    if (focused) {
                        Modifier.background(colors.accentSoft, CircleShape)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label,
            color = tint,
            style = MaterialTheme.typography.labelSmall
        )
    }
}
