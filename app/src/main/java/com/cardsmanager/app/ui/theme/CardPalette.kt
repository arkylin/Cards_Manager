package com.cardsmanager.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.cardsmanager.app.model.CardTheme

data class CardPalette(
    val gradient: List<Color>,
    val glow: Color,
    val onCard: Color,
    val onCardSecondary: Color
)

fun CardTheme.palette(): CardPalette = when (this) {
    CardTheme.MIDNIGHT -> CardPalette(
        gradient = listOf(Color(0xFF353A43), Color(0xFF20242B), Color(0xFF121418)),
        glow = Color(0x337F8FAF),
        onCard = Color(0xFFF7F7FA),
        onCardSecondary = Color(0xFFC2C7D1)
    )

    CardTheme.VIOLET -> CardPalette(
        gradient = listOf(Color(0xFF6F6EDB), Color(0xFF46409C), Color(0xFF211D50)),
        glow = Color(0x38A8A3FF),
        onCard = Color.White,
        onCardSecondary = Color(0xD9E2E1FF)
    )

    CardTheme.OCEAN -> CardPalette(
        gradient = listOf(Color(0xFF2E91C9), Color(0xFF12628F), Color(0xFF07324C)),
        glow = Color(0x3A74C8E8),
        onCard = Color.White,
        onCardSecondary = Color(0xD9DFF2FA)
    )

    CardTheme.EMBER -> CardPalette(
        gradient = listOf(Color(0xFFD67A4F), Color(0xFF9E3E2A), Color(0xFF4C1711)),
        glow = Color(0x38E8A375),
        onCard = Color.White,
        onCardSecondary = Color(0xE6F5E2D9)
    )

    CardTheme.MINT -> CardPalette(
        gradient = listOf(Color(0xFF3EAE71), Color(0xFF217649), Color(0xFF0D3A27)),
        glow = Color(0x3158C48A),
        onCard = Color.White,
        onCardSecondary = Color(0xD9DDF3E7)
    )
}
