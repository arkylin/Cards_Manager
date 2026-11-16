package com.cardsmanager.app.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class AppNavigator(start: AppScreen = AppScreen.Home) {
    var current by mutableStateOf(start)
        private set

    private val backStack = ArrayDeque<AppScreen>()

    fun push(screen: AppScreen) {
        backStack.addLast(current)
        current = screen
    }

    fun pop(): Boolean {
        val previous = backStack.removeLastOrNull() ?: return false
        current = previous
        return true
    }

    fun reset(screen: AppScreen) {
        backStack.clear()
        current = screen
    }

    fun canPop(): Boolean = backStack.isNotEmpty()
}
