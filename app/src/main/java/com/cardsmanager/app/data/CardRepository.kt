package com.cardsmanager.app.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.cardsmanager.app.model.CardOrdering
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.model.ImageSlot
import com.cardsmanager.app.security.CryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

data class WalletLoadResult(
    val cards: List<CardRecord>,
    val warning: String? = null
)

class CardRepository(
    context: Context,
    private val crypto: CryptoManager
) {
    private val appContext = context.applicationContext
    private val paths = StoragePaths(appContext)
    private val images = ImageStore(paths, appContext.contentResolver, crypto)
    private val backupImporter = WalletBackupImporter(appContext.contentResolver, paths, crypto)

    suspend fun isEncryptedBackup(uri: Uri): Boolean = backupImporter.isEncrypted(uri)

    suspend fun importBackup(
        uri: Uri,
        password: CharArray?,
        mode: BackupImportMode,
        existing: List<CardRecord>
    ): BackupImportOutcome = backupImporter.import(
        uri = uri,
        password = password,
        mode = mode,
        existing = existing,
        persist = { cards -> save(cards) }
    )

    suspend fun load(): WalletLoadResult = withContext(Dispatchers.IO) {
        paths.ensureDirectories()
        cleanupAbandonedTemps()

        if (!paths.cardsFile.exists()) {
            val recovered = recoverFromBackup()
            return@withContext if (recovered != null) {
                WalletLoadResult(recovered, "已从卡片数据备份恢复")
            } else {
                WalletLoadResult(emptyList())
            }
        }

        val rawBytes = try {
            paths.cardsFile.readBytes()
        } catch (_: Throwable) {
            return@withContext WalletLoadResult(emptyList(), "无法读取卡片数据，原始文件已保留")
        }

        val raw = crypto.decrypt(rawBytes)?.toString(Charsets.UTF_8)
        val decoded = raw?.let(::tryDecode)
        if (decoded != null && decoded.skipped == 0) {
            return@withContext WalletLoadResult(CardOrdering.sorted(decoded.cards))
        }

        if (decoded == null) {
            val recovered = recoverFromBackup()
            if (recovered != null) {
                backupCorrupt(rawBytes)
                return@withContext WalletLoadResult(recovered, "已从卡片数据备份恢复")
            }
        }

        backupCorrupt(rawBytes)
        return@withContext if (decoded != null) {
            WalletLoadResult(
                CardOrdering.sorted(decoded.cards),
                "部分卡片数据损坏，已保留原始备份"
            )
        } else {
            WalletLoadResult(emptyList(), "卡片数据损坏，已保留原始备份")
        }
    }

    suspend fun save(cards: List<CardRecord>): Boolean = withContext(Dispatchers.IO) {
        try {
            paths.ensureDirectories()
            if (paths.cardsFile.exists() && readsValid(paths.cardsFile)) {
                try {
                    paths.cardsFile.copyTo(paths.cardsBackupFile, overwrite = true)
                } catch (_: Throwable) {
                    // A failed backup never blocks the primary write.
                }
            }
            writePayload(CardJsonCodec.encode(cards))
        } catch (_: Throwable) {
            false
        }
    }

    private fun readsValid(file: File): Boolean = try {
        val plain = crypto.decrypt(file.readBytes())?.toString(Charsets.UTF_8)
        plain != null && tryDecode(plain)?.skipped == 0
    } catch (_: Throwable) {
        false
    }

    private fun tryDecode(raw: String): DecodedWallet? = try {
        CardJsonCodec.decode(raw)
    } catch (_: Throwable) {
        null
    }

    private fun recoverFromBackup(): List<CardRecord>? {
        if (!paths.cardsBackupFile.exists()) return null
        val bytes = try {
            paths.cardsBackupFile.readBytes()
        } catch (_: Throwable) {
            return null
        }
        val raw = crypto.decrypt(bytes)?.toString(Charsets.UTF_8) ?: return null
        val decoded = tryDecode(raw) ?: return null
        if (decoded.skipped > 0) return null
        writeEncryptedBytes(bytes)
        return CardOrdering.sorted(decoded.cards)
    }

    private fun writePayload(payload: String): Boolean {
        val encrypted = crypto.encrypt(payload.toByteArray(Charsets.UTF_8)) ?: return false
        return writeEncryptedBytes(encrypted)
    }

    private fun writeEncryptedBytes(bytes: ByteArray): Boolean = try {
        FileOutputStream(paths.cardsNewFile).use { out ->
            out.write(bytes)
            out.flush()
            out.fd.sync()
        }
        replaceAtomically(paths.cardsNewFile, paths.cardsFile)
    } catch (_: Throwable) {
        paths.cardsNewFile.delete()
        false
    }

    private fun replaceAtomically(source: File, target: File): Boolean = try {
        Files.move(
            source.toPath(),
            target.toPath(),
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING
        )
        true
    } catch (_: Throwable) {
        try {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun backupCorrupt(raw: ByteArray) {
        try {
            paths.cardsCorruptFile.writeBytes(raw)
        } catch (_: Throwable) {
            // Recovery copy is best-effort; the primary file is never deleted.
        }
    }

    private fun cleanupAbandonedTemps() {
        paths.imagesDir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".tmp")) file.delete()
        }
        paths.cardsNewFile.delete()
    }

    suspend fun importImage(uri: Uri, cardId: String, slot: ImageSlot): String? =
        images.import(uri, cardId, slot)

    suspend fun importCapturedOriginal(file: File, cardId: String, slot: ImageSlot): String? =
        images.importCapturedOriginal(file, cardId, slot)

    suspend fun importCaptured(file: File, cardId: String, slot: ImageSlot): String? =
        importCapturedOriginal(file, cardId, slot)

    fun imageFile(name: String?): File? = name?.let { paths.imageFile(it) }

    suspend fun loadBitmap(name: String?, maxEdge: Int = 1080): Bitmap? =
        withContext(Dispatchers.IO) { images.load(imageFile(name), maxEdge) }

    fun deleteImage(name: String?) {
        images.delete(name)
    }

    fun deleteImages(vararg names: String?) {
        names.forEach { deleteImage(it) }
    }
}
