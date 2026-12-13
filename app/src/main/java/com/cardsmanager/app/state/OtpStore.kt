package com.cardsmanager.app.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cardsmanager.app.data.OtpRepository
import com.cardsmanager.app.model.OtpAccount

class OtpStore(private val repository: OtpRepository) {
    private val _accounts = mutableStateListOf<OtpAccount>()
    val accounts: List<OtpAccount> get() = _accounts

    var loading by mutableStateOf(true)
        private set
    var saving by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var loadWarning by mutableStateOf<String?>(null)
        private set

    suspend fun load() {
        loading = true
        try {
            val result = repository.load()
            _accounts.clear()
            _accounts.addAll(result.accounts)
            loadWarning = result.warning
            error = null
        } catch (t: Throwable) {
            error = t.message
        } finally {
            loading = false
        }
    }

    fun find(id: String?): OtpAccount? = _accounts.firstOrNull { it.id == id }

    suspend fun save(account: OtpAccount): OtpAccount? {
        saving = true
        return try {
            val next = (_accounts.filterNot { it.id == account.id } + account)
                .sortedBy { it.createdAt }
            if (repository.save(next)) {
                _accounts.clear()
                _accounts.addAll(next)
                error = null
                account
            } else {
                error = "保存失败，请重试"
                null
            }
        } catch (t: Throwable) {
            error = t.message ?: "保存失败"
            null
        } finally {
            saving = false
        }
    }

    /** 批量导入，返回实际新增的条数。 */
    suspend fun addAll(accounts: List<OtpAccount>): Int {
        if (accounts.isEmpty()) return 0
        saving = true
        return try {
            val existing = _accounts.toMutableList()
            var added = 0
            accounts.forEach { account ->
                if (existing.any { it.id == account.id }) return@forEach
                existing.add(account)
                added++
            }
            if (added == 0) return 0
            val sorted = existing.sortedBy { it.createdAt }
            if (repository.save(sorted)) {
                _accounts.clear()
                _accounts.addAll(sorted)
                error = null
                added
            } else {
                error = "导入失败，请重试"
                0
            }
        } catch (t: Throwable) {
            error = t.message ?: "导入失败"
            0
        } finally {
            saving = false
        }
    }

    suspend fun delete(id: String): Boolean = try {
        val next = _accounts.filterNot { it.id == id }
        if (repository.save(next)) {
            _accounts.clear()
            _accounts.addAll(next)
            error = null
            true
        } else {
            error = "删除失败，请重试"
            false
        }
    } catch (t: Throwable) {
        error = t.message ?: "删除失败"
        false
    }

    fun clearError() {
        error = null
    }
}
