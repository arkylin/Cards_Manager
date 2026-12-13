package com.cardsmanager.app.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

object WalletSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 40.dp
    val huge = 48.dp
}

object WalletRadius {
    val small = 10.dp
    val field = 14.dp
    val group = 14.dp
    val card = 20.dp
    val glass = 16.dp
    val toolbar = 16.dp
    val dialog = 16.dp
}

object WalletDimens {
    val screenPadding = WalletSpacing.md
    val titlePadding = WalletSpacing.lg
    val sectionSpacing = WalletSpacing.xxl
    val itemSpacing = WalletSpacing.sm
    val touchTarget = 48.dp

    const val cardAspectRatio = 1.586f
    val cardHeight = 202.dp
    val cardPeek = 70.dp
    val cardStep = cardHeight - cardPeek
    val cardRadius = WalletRadius.card

    val controlRadius = WalletRadius.field
    val glassRadius = WalletRadius.glass
    val actionBarHeight = 68.dp
    val barcodePanelHeight = 132.dp
    val emptyStateSpacing = WalletSpacing.md

    val iconButtonSize = 44.dp
    val toolbarHeight = 56.dp
    val tabBarHeight = 56.dp
    val otpRingSize = 44.dp
    val otpCodeRowHeight = 92.dp
    val primaryActionHeight = 54.dp
    val fieldHeight = 54.dp
    val dialogMaxWidth = 360.dp
    val hairline = 0.5.dp
    val controlElevation = 2.dp
    val iconSize = 20.dp
}

object WalletShapes {
    val small = RoundedCornerShape(WalletRadius.small)
    val field = RoundedCornerShape(WalletRadius.field)
    val group = RoundedCornerShape(WalletRadius.group)
    val card = RoundedCornerShape(WalletRadius.card)
    val glass = RoundedCornerShape(WalletRadius.glass)
    val toolbar = RoundedCornerShape(WalletRadius.toolbar)
    val dialog = RoundedCornerShape(WalletRadius.dialog)
    val circle = CircleShape
}
