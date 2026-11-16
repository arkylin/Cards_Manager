package com.cardsmanager.app.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.security.CryptoManager
import com.cardsmanager.app.security.ExportCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class WalletExporter(
    context: Context,
    private val paths: StoragePaths,
    private val crypto: CryptoManager
) {
    private val appContext = context.applicationContext
    private val cacheDir = appContext.cacheDir

    suspend fun buildPlainZip(cards: List<CardRecord>): File? = withContext(Dispatchers.IO) {
        try {
            val bytes = buildZipBytes(cards)
            val file = File(cacheDir, "wallet-export-${systemStamp()}.zip")
            FileOutputStream(file).use { out ->
                out.write(bytes)
                out.flush()
                out.fd.sync()
            }
            file
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun buildEncryptedZip(cards: List<CardRecord>, password: CharArray): File? =
        withContext(Dispatchers.IO) {
            try {
                val zipBytes = buildZipBytes(cards)
                val encrypted = ExportCrypto.encrypt(zipBytes, password)
                val file = File(cacheDir, "wallet-export-${systemStamp()}.zip.enc")
                FileOutputStream(file).use { out ->
                    out.write(encrypted)
                    out.flush()
                    out.fd.sync()
                }
                file
            } catch (_: Throwable) {
                null
            } finally {
                password.fill('\u0000')
            }
        }

    suspend fun exportPlainToDownloads(cards: List<CardRecord>): String? =
        withContext(Dispatchers.IO) {
            val file = buildPlainZip(cards) ?: return@withContext null
            val name = "卡包备份-${systemStamp()}.zip"
            try {
                if (saveToDownloads(file, name, "application/zip")) name else null
            } finally {
                file.delete()
            }
        }

    suspend fun exportEncryptedToDownloads(cards: List<CardRecord>, password: CharArray): String? =
        withContext(Dispatchers.IO) {
            val file = buildEncryptedZip(cards, password) ?: return@withContext null
            val name = "卡包备份-${systemStamp()}.zip.enc"
            try {
                if (saveToDownloads(file, name, "application/octet-stream")) name else null
            } finally {
                file.delete()
            }
        }

    private fun saveToDownloads(file: File, displayName: String, mime: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        Environment.DIRECTORY_DOWNLOADS + "/卡包"
                    )
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = appContext.contentResolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    values
                ) ?: return false
                val output = appContext.contentResolver.openOutputStream(uri)
                if (output == null) {
                    appContext.contentResolver.delete(uri, null, null)
                    return false
                }
                output.use { stream ->
                    file.inputStream().use { input -> input.copyTo(stream) }
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                appContext.contentResolver.update(uri, values, null, null)
                true
            } else {
                val base = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: return false
                val dir = File(base, "卡包")
                if (!dir.exists()) dir.mkdirs()
                file.copyTo(File(dir, displayName), overwrite = true)
                true
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun buildZipBytes(cards: List<CardRecord>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("cards.json"))
            zip.write(CardJsonCodec.encode(cards).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            var missingImages = 0
            cards.forEach { card ->
                listOfNotNull(card.frontImage, card.backImage).distinct().forEach { name ->
                    val decrypted = crypto.decryptFile(paths.imageFile(name))
                    if (decrypted != null) {
                        zip.putNextEntry(ZipEntry("images/$name"))
                        zip.write(decrypted)
                        zip.closeEntry()
                    } else {
                        missingImages++
                    }
                }
            }

            zip.putNextEntry(ZipEntry("说明.txt"))
            zip.write(
                (
                    "卡包备份\n" +
                        "导出时间: ${OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)}\n" +
                        "卡片数量: ${cards.size}\n" +
                        "图片缺失: $missingImages\n" +
                        "说明: cards.json 为卡片数据, images/ 为卡面照片原件。\n"
                    ).toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()
        }
        return output.toByteArray()
    }

    private fun systemStamp(): String =
        OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
}
