package com.cardsmanager.app.model

enum class CardCategory(val label: String) {
    MEMBERSHIP("会员卡"),
    TICKET("票务"),
    PAYMENT("支付卡"),
    ID("证件"),
    OTHER("其他");

    companion object {
        fun fromName(value: String?): CardCategory =
            entries.firstOrNull { it.name == value } ?: OTHER
    }
}
