package com.cardsmanager.app.security

object WalletSecurity {
    @Volatile
    var crypto: CryptoManager? = null
        private set

    fun install(manager: CryptoManager): CryptoManager {
        crypto = manager
        return manager
    }
}
