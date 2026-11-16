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
        gradient = listOf(Color(0xFF3C3C48), Color(0xFF1B1B22), Color(0xFF0E0E12)),
        glow = Color(0x668B6CFF),
        onCard = Color(0xFFF7F7FA),
        onCardSecondary = Color(0xFFB9B9C4)
    )

    CardTheme.VIOLET -> CardPalette(
        gradient = listOf(Color(0xFF8E6BFF), Color(0xFF5B34D6), Color(0xFF2B1668)),
        glow = Color(0x55B49CFF),
        onCard = Color.White,
        onCardSecondary = Color(0xD9E8E2FF)
    )

    CardTheme.OCEAN -> CardPalette(
        gradient = listOf(Color(0xFF26A4FF), Color(0xFF0B6FD1), Color(0xFF06305C)),
        glow = Color(0x556DD3FF),
        onCard = Color.White,
        onCardSecondary = Color(0xD9D7F0FF)
    )

    CardTheme.EMBER -> CardPalette(
        gradient = listOf(Color(0xFFFF9A5C), Color(0xFFF0652F), Color(0xFF6E1B10)),
        glow = Color(0x55FFB27A),
        onCard = Color.White,
        onCardSecondary = Color(0xE6FFE3D3)
    )

    CardTheme.MINT -> CardPalette(
        gradient = listOf(Color(0xFF51E08A), Color(0xFF1FAE5C), Color(0xFF0A4327)),
        glow = Color(0x558AF5B5),
        onCard = Color.White,
        onCardSecondary = Color(0xD9D8FFE8)
    )
}
