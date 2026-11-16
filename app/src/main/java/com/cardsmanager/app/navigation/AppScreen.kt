package com.cardsmanager.app.navigation

import com.cardsmanager.app.model.ImageSlot

sealed interface AppScreen {
    data object Home : AppScreen
    data class Form(val editId: String?) : AppScreen
    data class Detail(val cardId: String) : AppScreen
    data class Camera(val slot: ImageSlot) : AppScreen
}
