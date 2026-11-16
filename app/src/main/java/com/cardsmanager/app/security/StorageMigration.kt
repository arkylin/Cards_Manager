package com.cardsmanager.app.security

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

object StorageMigration {

    suspend fun migrate(context: Context, crypto: CryptoManager): Boolean =
        withContext(Dispatchers.IO) {
            if (!crypto.isUnlocked()) return@withContext false
            val filesDir = context.filesDir
            val imagesDir = File(filesDir, "images")
            if (!imagesDir.exists()) imagesDir.mkdirs()

            var migrated = true
            val legacyCards = File(filesDir, "cards.json")
            val encryptedCards = File(filesDir, "cards.enc")
            if (legacyCards.exists() && !encryptedCards.exists()) {
                val encrypted = crypto.encrypt(legacyCards.readBytes())
                if (encrypted != null && writeAtomically(File(filesDir, "cards.enc"), encrypted)) {
                    legacyCards.delete()
                    File(filesDir, "cards.json.bak").delete()
                    File(filesDir, "cards.json.tmp").delete()
                    File(filesDir, "cards.json.new").delete()
                } else {
                    migrated = false
                }
            }

            val legacyCorrupt = File(filesDir, "cards.json.corrupt")
            if (legacyCorrupt.exists()) {
                val target = File(filesDir, "cards.enc.corrupt")
                if (!target.exists()) {
                    val encrypted = crypto.encrypt(legacyCorrupt.readBytes())
                    if (encrypted != null && writeAtomically(target, encrypted)) {
                        legacyCorrupt.delete()
                    } else {
                        migrated = false
                    }
                }
            }
            imagesDir.listFiles()?.forEach { image ->
                if (!image.name.endsWith(".enc") && !image.name.endsWith(".tmp")) {
                    val encrypted = crypto.encrypt(image.readBytes())
                    val target = File(imagesDir, image.name + ".enc")
                    if (target.exists()) {
                        // Keep both copies; never overwrite an already encrypted file.
                        return@forEach
                    }
                    if (encrypted != null && writeAtomically(target, encrypted)) {
                        image.delete()
                    } else {
                        migrated = false
                    }
                }
            }
            migrated
        }

    private fun writeAtomically(target: File, bytes: ByteArray): Boolean {
        val temp = File(target.parentFile, target.name + ".tmp")
        return try {
            FileOutputStream(temp).use { out ->
                out.write(bytes)
                out.flush()
                out.fd.sync()
            }
            try {
                Files.move(
                    temp.toPath(),
                    target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
                )
            } catch (_: Throwable) {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            true
        } catch (_: Throwable) {
            temp.delete()
            false
        }
    }
}
