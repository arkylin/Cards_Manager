package com.cardsmanager.app.state

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cardsmanager.app.data.BackupImportMode
import com.cardsmanager.app.data.BackupImportOutcome
import com.cardsmanager.app.data.CardRepository
import com.cardsmanager.app.model.CardDraft
import com.cardsmanager.app.model.CardOrdering
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.model.CardTrash
import com.cardsmanager.app.model.ImageSlot
import java.io.File

class CardStore(private val repository: CardRepository) {
    private val _cards = mutableStateListOf<CardRecord>()

    /** 全部卡片（含回收站里的），备份与编辑用。 */
    val cards: List<CardRecord> get() = _cards

    /** 卡包首页只显示这些。 */
    val activeCards: List<CardRecord> get() = CardTrash.active(_cards)

    /** 回收站里的卡片，按移入时间倒序（最近移入的在前面）。 */
    val trashedCards: List<CardRecord> get() = CardTrash.trashed(_cards)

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
            _cards.clear()
            _cards.addAll(result.cards)
            loadWarning = result.warning
            error = null
        } catch (t: Throwable) {
            error = t.message
        } finally {
            loading = false
        }
    }

    fun find(id: String?): CardRecord? = _cards.firstOrNull { it.id == id }

    suspend fun save(draft: CardDraft): CardRecord? {
        val validated = draft.validate()
        if (validated.nameError != null) {
            error = validated.nameError
            return null
        }
        saving = true
        return try {
            val previous = _cards.firstOrNull { it.id == validated.id }
            // 编辑已有卡片时保留它的回收站状态，改内容不等于把它从垃圾桶里捞出来
            val record = validated.toRecord().copy(trashedAt = previous?.trashedAt)
            val next = _cards.filterNot { it.id == record.id } + record
            val sorted = CardOrdering.sorted(next)
            if (repository.save(sorted)) {
                _cards.clear()
                _cards.addAll(sorted)
                previous?.let { old ->
                    if (old.frontImage != record.frontImage) repository.deleteImage(old.frontImage)
                    if (old.backImage != record.backImage) repository.deleteImage(old.backImage)
                }
                error = null
                record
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

    /** 长按拖动后按新位置重排，并把排序值重编成 0..n-1，保证顺序稳定。 */
    suspend fun move(fromIndex: Int, toIndex: Int): Boolean {
        if (fromIndex == toIndex) return true
        // 首页只显示未进回收站的卡，index 也是按这个列表给的
        val active = _cards.filter { it.trashedAt == null }
        if (fromIndex !in active.indices || toIndex !in active.indices) return false
        val reordered = active.toMutableList()
        reordered.add(toIndex, reordered.removeAt(fromIndex))
        val next = CardOrdering.renumber(reordered) + _cards.filter { it.trashedAt != null }
        saving = true
        return try {
            if (repository.save(next)) {
                _cards.clear()
                _cards.addAll(next)
                error = null
                true
            } else {
                error = "保存失败，请重试"
                false
            }
        } catch (t: Throwable) {
            error = t.message ?: "保存失败"
            false
        } finally {
            saving = false
        }
    }

    suspend fun delete(card: CardRecord): Boolean = try {
        val next = _cards.filterNot { it.id == card.id }
        if (repository.save(next)) {
            _cards.clear()
            _cards.addAll(next)
            repository.deleteImages(card.frontImage, card.backImage)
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

    /** 移到垃圾桶：记录不再显示在首页，卡面照片仍保留，之后可以恢复。 */
    suspend fun moveToTrash(card: CardRecord): Boolean =
        setTrashed(card, System.currentTimeMillis())

    /** 从垃圾桶恢复回卡包。 */
    suspend fun restore(card: CardRecord): Boolean = setTrashed(card, null)

    /** 彻底删除（连卡面照片一起）。 */
    suspend fun purge(card: CardRecord): Boolean = delete(card)

    private suspend fun setTrashed(card: CardRecord, trashedAt: Long?): Boolean = try {
        if (_cards.none { it.id == card.id }) {
            false
        } else {
            val next = _cards.map { if (it.id == card.id) it.copy(trashedAt = trashedAt) else it }
            if (repository.save(next)) {
                _cards.clear()
                _cards.addAll(next)
                error = null
                true
            } else {
                error = "保存失败，请重试"
                false
            }
        }
    } catch (t: Throwable) {
        error = t.message ?: "保存失败"
        false
    }

    suspend fun importImage(uri: Uri, cardId: String, slot: ImageSlot): String? =
        repository.importImage(uri, cardId, slot)

    suspend fun isEncryptedBackup(uri: Uri): Boolean = repository.isEncryptedBackup(uri)

    suspend fun importBackup(
        uri: Uri,
        password: CharArray?,
        mode: BackupImportMode
    ): BackupImportOutcome = try {
        val outcome = repository.importBackup(uri, password, mode, _cards.toList())
        if (outcome is BackupImportOutcome.Success) {
            _cards.clear()
            _cards.addAll(outcome.cards)
            loadWarning = null
            error = null
        }
        outcome
    } catch (t: Throwable) {
        BackupImportOutcome.Failed(t.message ?: "导入失败，请重试")
    }

    suspend fun importCaptured(file: File, cardId: String, slot: ImageSlot): String? =
        repository.importCapturedOriginal(file, cardId, slot)

    fun imageFile(name: String?): File? = repository.imageFile(name)

    suspend fun loadBitmap(name: String?, maxEdge: Int = 1080): Bitmap? =
        repository.loadBitmap(name, maxEdge)

    fun clearError() {
        error = null
    }
}
