package com.cardsmanager.app.model

enum class CardCategory(val label: String, val issuerLabel: String) {
    MEMBERSHIP("会员卡", "发行方"),
    TICKET("票务", "票据发行方"),
    PAYMENT("支付卡", "发卡行"),
    CREDIT("信用卡", "发卡行"),
    DEBIT("储蓄卡", "发卡行"),
    ID("证件", "签发机构"),
    OTHER("其他", "发行方");

    /** 与支付相关：默认条码用 Code 128，表单里显示发卡行。 */
    val isPayment: Boolean
        get() = this == PAYMENT || this == CREDIT || this == DEBIT

    companion object {
        fun fromName(value: String?): CardCategory =
            entries.firstOrNull { it.name == value } ?: OTHER
    }
}
