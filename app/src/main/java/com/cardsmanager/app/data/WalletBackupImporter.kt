package com.cardsmanager.app.data

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri
import com.cardsmanager.app.model.CardOrdering
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.model.CropQuad
import com.cardsmanager.app.security.CryptoManager
import com.cardsmanager.app.security.ExportCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.zip.ZipInputStream

enum class BackupImportMode {
    MERGE,
    REPLACE
}

data class BackupImportSummary(
    val added: Int,
    val updated: Int,
    val skipped: Int,
    val images: Int,
    val missingImages: Int
)

sealed interface BackupImportOutcome {
    data class Success(
        val cards: List<CardRecord>,
        val summary: BackupImportSummary
    ) : BackupImportOutcome

    data object PasswordRequired : BackupImportOutcome
    data object WrongPassword : BackupImportOutcome
    data class Failed(val message: String) : BackupImportOutcome
}

internal data class RestoredCard(
    val record: CardRecord,
    val frontImageDeclared: Boolean,
    val backImageDeclared: Boolean
)

internal data class RestorePlan(
    val cards: List<CardRecord>,
    val added: Int,
    val updated: Int
)

internal object WalletArchiveRules {
    const val MAX_CONTAINER_BYTES = 128L * 1024 * 1024
    const val MAX_ARCHIVE_UNCOMPRESSED_BYTES = 256L * 1024 * 1024
    const val MAX_CARDS_JSON_BYTES = 16L * 1024 * 1024
    const val MAX_IMAGE_BYTES = 24L * 1024 * 1024
    const val MAX_ENTRIES = 10_000
    const val MAX_CARDS = 5_000

    private val fileComponent = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,199}$")
    private val cardIdPattern = Regex("^[A-Za-z0-9_-]{1,128}$")
    private val supportedImageExtensions = setOf("jpg", "jpeg", "png", "webp")

    fun isSafeFileComponent(value: String): Boolean =
        value.isNotEmpty() &&
            value != "." &&
            value != ".." &&
            !value.contains("..") &&
            fileComponent.matches(value)

    fun isSafeCardId(value: String): Boolean =
        value.isNotBlank() &&
            !value.contains("..") &&
            cardIdPattern.matches(value)

    fun imageExtension(value: String): String? {
        val extension = value.substringAfterLast('.', "").lowercase()
        return extension.takeIf { it in supportedImageExtensions }
    }

    fun importedImageName(originalName: String): String {
        val extension = imageExtension(originalName) ?: "jpg"
        return "restore-${UUID.randomUUID()}.$extension"
    }
}

internal object WalletRestorePlanner {
    fun plan(
        existing: List<CardRecord>,
        incoming: List<RestoredCard>,
        mode: BackupImportMode
    ): RestorePlan {
        if (mode == BackupImportMode.REPLACE) {
            return RestorePlan(
                cards = CardOrdering.sorted(incoming.map { it.record }),
                added = incoming.size,
                updated = 0
            )
        }

        val existingById = existing.associateBy { it.id }
        val merged = linkedMapOf<String, CardRecord>()
        existing.forEach { merged[it.id] = it }
        var added = 0
        var updated = 0

        incoming.forEach { restored ->
            val old = existingById[restored.record.id]
            val front = resolveImage(
                old?.frontImage,
                old?.frontCrop,
                restored.record.frontImage,
                restored.record.frontCrop,
                restored.frontImageDeclared
            )
            val back = resolveImage(
                old?.backImage,
                old?.backCrop,
                restored.record.backImage,
                restored.record.backCrop,
                restored.backImageDeclared
            )
            val resolved = restored.record.copy(
                frontImage = front.name,
                backImage = back.name,
                frontCrop = front.crop,
                backCrop = back.crop
            )
            if (old == null) added++ else updated++
            merged[resolved.id] = resolved
        }

        return RestorePlan(
            cards = CardOrdering.sorted(merged.values.toList()),
            added = added,
            updated = updated
        )
    }

    private fun resolveImage(
        oldImage: String?,
        oldCrop: CropQuad?,
        incomingImage: String?,
        incomingCrop: CropQuad?,
        imageDeclared: Boolean
    ): ResolvedImage = when {
        incomingImage != null -> ResolvedImage(incomingImage, incomingCrop)
        imageDeclared -> ResolvedImage(oldImage, oldCrop.takeIf { oldImage != null })
        else -> ResolvedImage(null, null)
    }

    private data class ResolvedImage(val name: String?, val crop: CropQuad?)
}

class WalletBackupImporter(
    private val resolver: ContentResolver,
    private val paths: StoragePaths,
    private val crypto: CryptoManager
) {
    suspend fun isEncrypted(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            resolver.openInputStream(uri)?.use { input ->
                val header = ByteArray(4)
                var offset = 0
                while (offset < header.size) {
                    val read = input.read(header, offset, header.size - offset)
                    if (read < 0) break
                    offset += read
                }
                offset == header.size && ExportCrypto.isEncrypted(header)
            } ?: false
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun import(
        uri: Uri,
        password: CharArray?,
        mode: BackupImportMode,
        existing: List<CardRecord>,
        persist: suspend (List<CardRecord>) -> Boolean
    ): BackupImportOutcome = withContext(Dispatchers.IO) {
        val stagingDir = File(paths.cacheDir, "wallet-import-${UUID.randomUUID()}")
        try {
            val container = readContainer(uri)
            val zipBytes = if (ExportCrypto.isEncrypted(container)) {
                if (password == null) return@withContext BackupImportOutcome.PasswordRequired
                ExportCrypto.decrypt(container, password)
                    ?: return@withContext BackupImportOutcome.WrongPassword
            } else {
                container
            }
            if (zipBytes.size > WalletArchiveRules.MAX_CONTAINER_BYTES) {
                return@withContext BackupImportOutcome.Failed("备份内容过大，无法导入")
            }
            if (!stagingDir.mkdirs()) {
                return@withContext BackupImportOutcome.Failed("无法创建临时导入目录")
            }

            val parsed = parseArchive(zipBytes, stagingDir)
            val plan = WalletRestorePlanner.plan(existing, parsed.cards, mode)
            if (plan.cards.isEmpty()) {
                return@withContext BackupImportOutcome.Failed("备份中没有可恢复的卡片")
            }

            val referencedImages = plan.cards
                .flatMap { listOfNotNull(it.frontImage, it.backImage) }
                .toSet()
            val imagesToCommit = parsed.images.filterKeys { it in referencedImages }
            parsed.images
                .filterKeys { it !in referencedImages }
                .values
                .forEach { it.delete() }

            val committed = mutableListOf<File>()
            try {
                imagesToCommit.forEach { (name, staged) ->
                    committed += commitImage(staged, name)
                }
                if (!persist(plan.cards)) {
                    throw BackupImportException("保存失败，请检查存储空间后重试")
                }
            } catch (t: Throwable) {
                committed.forEach { it.delete() }
                throw t
            }

            val finalImages = plan.cards
                .flatMap { listOfNotNull(it.frontImage, it.backImage) }
                .toSet()
            // 备份里确有图片缺失时不清理旧图：那些卡片并没有真的被新内容替换掉，
            // 删掉本机原图相当于把用户照片一起清了
            if (parsed.missingImages == 0) {
                existing
                    .flatMap { listOfNotNull(it.frontImage, it.backImage) }
                    .toSet()
                    .minus(finalImages)
                    .forEach { paths.imageFile(it).delete() }
            }

            BackupImportOutcome.Success(
                cards = plan.cards,
                summary = BackupImportSummary(
                    added = plan.added,
                    updated = plan.updated,
                    skipped = parsed.skipped,
                    images = imagesToCommit.size,
                    missingImages = parsed.missingImages
                )
            )
        } catch (t: BackupImportException) {
            BackupImportOutcome.Failed(t.message ?: "导入失败")
        } catch (_: Throwable) {
            BackupImportOutcome.Failed("导入失败，备份文件可能已损坏")
        } finally {
            password?.fill('\u0000')
            stagingDir.deleteRecursively()
        }
    }

    private fun readContainer(uri: Uri): ByteArray {
        val input = resolver.openInputStream(uri)
            ?: throw BackupImportException("无法读取备份文件")
        return input.use {
            readLimited(
                input = it,
                maxBytes = WalletArchiveRules.MAX_CONTAINER_BYTES,
                totalBudget = ReadBudget(WalletArchiveRules.MAX_CONTAINER_BYTES)
            )
        }
    }

    private fun parseArchive(zipBytes: ByteArray, stagingDir: File): ParsedArchive {
        var cardsJson: ByteArray? = null
        val stagedImages = linkedMapOf<String, File>()
        val budget = ReadBudget(WalletArchiveRules.MAX_ARCHIVE_UNCOMPRESSED_BYTES)
        var entryCount = 0

        ZipInputStream(BufferedInputStream(ByteArrayInputStream(zipBytes))).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entryCount++
                if (entryCount > WalletArchiveRules.MAX_ENTRIES) {
                    throw BackupImportException("备份包含过多文件")
                }
                if (entry.isDirectory) {
                    zip.closeEntry()
                    continue
                }

                // 有些打包工具（Windows 资源管理器、7-Zip 的某些模式）用反斜杠写目录分隔符，
                // 只认 "images/" 会把所有图片判成缺失，紧接着的清理还会把本机原图一起删掉
                val entryPath = entry.name.replace('\\', '/')
                when {
                    entryPath == "cards.json" -> {
                        if (cardsJson != null) {
                            throw BackupImportException("备份包含重复的 cards.json")
                        }
                        cardsJson = readLimited(
                            input = zip,
                            maxBytes = WalletArchiveRules.MAX_CARDS_JSON_BYTES,
                            totalBudget = budget
                        )
                    }

                    entryPath.startsWith("images/") -> {
                        val archiveName = entryPath.removePrefix("images/")
                        if (WalletArchiveRules.isSafeFileComponent(archiveName) &&
                            WalletArchiveRules.imageExtension(archiveName) != null &&
                            !stagedImages.containsKey(archiveName)
                        ) {
                            val plain = readLimited(
                                input = zip,
                                maxBytes = WalletArchiveRules.MAX_IMAGE_BYTES,
                                totalBudget = budget
                            )
                            if (isValidImage(plain)) {
                                val encrypted = crypto.encrypt(plain)
                                    ?: throw BackupImportException("图片加密失败")
                                val finalName = WalletArchiveRules.importedImageName(archiveName)
                                val stagedFile = File(stagingDir, finalName)
                                writeFile(stagedFile, encrypted)
                                stagedImages[archiveName] = stagedFile
                            }
                        }
                    }
                }
                zip.closeEntry()
            }
        }

        val jsonBytes = cardsJson
            ?: throw BackupImportException("备份中缺少 cards.json")
        val decoded = try {
            CardJsonCodec.decode(jsonBytes.toString(Charsets.UTF_8))
        } catch (_: Throwable) {
            throw BackupImportException("cards.json 格式无效")
        }
        if (decoded.cards.size > WalletArchiveRules.MAX_CARDS) {
            throw BackupImportException("备份中的卡片数量过多")
        }

        val seenIds = HashSet<String>(decoded.cards.size)
        val restored = ArrayList<RestoredCard>(decoded.cards.size)
        var skipped = decoded.skipped
        var missingImages = 0

        decoded.cards.forEach { card ->
            if (!WalletArchiveRules.isSafeCardId(card.id) || !seenIds.add(card.id)) {
                skipped++
                return@forEach
            }
            val frontDeclared = card.frontImage != null
            val backDeclared = card.backImage != null
            val front = card.frontImage
                ?.takeIf(WalletArchiveRules::isSafeFileComponent)
                ?.let(stagedImages::get)
                ?.name
            val back = card.backImage
                ?.takeIf(WalletArchiveRules::isSafeFileComponent)
                ?.let(stagedImages::get)
                ?.name
            if (frontDeclared && front == null) missingImages++
            if (backDeclared && back == null) missingImages++
            restored += RestoredCard(
                record = card.copy(
                    frontImage = front,
                    backImage = back,
                    frontCrop = card.frontCrop.takeIf { front != null },
                    backCrop = card.backCrop.takeIf { back != null }
                ),
                frontImageDeclared = frontDeclared,
                backImageDeclared = backDeclared
            )
        }

        if (restored.isEmpty()) {
            throw BackupImportException("备份中没有可恢复的卡片")
        }
        return ParsedArchive(
            cards = restored,
            images = stagedImages.values.associateBy { it.name },
            skipped = skipped,
            missingImages = missingImages
        )
    }

    private fun isValidImage(bytes: ByteArray): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        if (bounds.outWidth > 8_192 || bounds.outHeight > 8_192) return false
        return bounds.outWidth.toLong() * bounds.outHeight <= 40_000_000L
    }

    private fun commitImage(staged: File, name: String): File {
        paths.ensureDirectories()
        val target = paths.imageFile(name)
        val temp = File(target.parentFile, target.name + ".tmp")
        try {
            FileOutputStream(temp).use { output ->
                staged.inputStream().use { input -> input.copyTo(output) }
                output.flush()
                output.fd.sync()
            }
            replaceAtomically(temp, target)
            return target
        } catch (_: Throwable) {
            temp.delete()
            throw BackupImportException("恢复图片失败")
        }
    }

    private fun writeFile(target: File, bytes: ByteArray) {
        FileOutputStream(target).use { output ->
            output.write(bytes)
            output.flush()
            output.fd.sync()
        }
    }

    private fun replaceAtomically(source: File, target: File) {
        try {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
        } catch (_: Throwable) {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun readLimited(input: InputStream, maxBytes: Long, totalBudget: ReadBudget): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var count = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            count += read
            if (count > maxBytes) throw BackupImportException("备份文件中的单个文件过大")
            totalBudget.consume(read)
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private data class ParsedArchive(
        val cards: List<RestoredCard>,
        val images: Map<String, File>,
        val skipped: Int,
        val missingImages: Int
    )

    private class ReadBudget(private val maxBytes: Long) {
        private var used = 0L

        fun consume(bytes: Int) {
            used += bytes
            if (used > maxBytes) throw BackupImportException("备份内容过大，无法导入")
        }
    }

    private class BackupImportException(message: String) : Exception(message)
}
