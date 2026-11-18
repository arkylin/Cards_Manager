package com.cardsmanager.app.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class AppNavigator(start: AppScreen = AppScreen.Home) {
    var current by mutableStateOf(start)
        private set
    var direction by mutableStateOf(NavigationDirection.REPLACE)
        private set

    private val backStack = ArrayDeque<AppScreen>()

    fun push(screen: AppScreen) {
        backStack.addLast(current)
        current = screen
        direction = NavigationDirection.FORWARD
    }

    fun pop(): Boolean {
        val previous = backStack.removeLastOrNull() ?: return false
        current = previous
        direction = NavigationDirection.BACKWARD
        return true
    }

    fun reset(screen: AppScreen) {
        backStack.clear()
        current = screen
        direction = NavigationDirection.REPLACE
    }

    fun canPop(): Boolean = backStack.isNotEmpty()
}

enum class NavigationDirection {
    FORWARD,
    BACKWARD,
    REPLACE
}
