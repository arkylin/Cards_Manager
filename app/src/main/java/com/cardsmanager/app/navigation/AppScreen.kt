package com.cardsmanager.app.navigation

import com.cardsmanager.app.model.ImageSlot

sealed interface AppScreen {
    data object Home : AppScreen
    data class Form(val editId: String?) : AppScreen
    data class Camera(val slot: ImageSlot) : AppScreen
    data class Crop(val slot: ImageSlot, val imageName: String) : AppScreen
    data object Settings : AppScreen
    data object Otp : AppScreen
    data class OtpEditor(val editId: String?) : AppScreen
    data object OtpScan : AppScreen
}
