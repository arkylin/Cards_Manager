package com.cardsmanager.app.model

enum class CardTheme(val label: String) {
    PORCELAIN("瓷白"),
    MIDNIGHT("午夜"),
    VIOLET("星河"),
    OCEAN("深海"),
    EMBER("日落"),
    MINT("薄荷");

    companion object {
        fun fromName(value: String?): CardTheme =
            entries.firstOrNull { it.name == value } ?: MIDNIGHT
    }
}
