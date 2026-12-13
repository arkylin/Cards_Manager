package com.cardsmanager.app.data

import android.content.Context
import com.cardsmanager.app.model.OtpAccount
import com.cardsmanager.app.security.CryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

data class OtpLoadResult(
    val accounts: List<OtpAccount>,
    val warning: String? = null
)

/**
 * 验证码密钥的本地加密存储。
 *
 * 与卡片数据同一套策略：整体加密写 `otp.enc`，写前保留上一版为 `otp.enc.bak`，
 * 写入用临时文件 + 原子替换，损坏时优先从备份恢复并把原始字节留档。
 */
class OtpRepository(
    context: Context,
    private val crypto: CryptoManager
) {
    private val paths = StoragePaths(context.applicationContext)

    suspend fun load(): OtpLoadResult = withContext(Dispatchers.IO) {
        paths.otpNewFile.delete()
        if (!paths.otpFile.exists()) {
            val recovered = recoverFromBackup()
            return@withContext if (recovered != null) {
                OtpLoadResult(recovered, "已从验证码数据备份恢复")
            } else {
                OtpLoadResult(emptyList())
            }
        }

        val rawBytes = try {
            paths.otpFile.readBytes()
        } catch (_: Throwable) {
            return@withContext OtpLoadResult(emptyList(), "无法读取验证码数据，原始文件已保留")
        }

        val raw = crypto.decrypt(rawBytes)?.toString(Charsets.UTF_8)
        val decoded = raw?.let(::tryDecode)
        if (decoded != null && decoded.skipped == 0) {
            return@withContext OtpLoadResult(decoded.accounts.sortedBy { it.createdAt })
        }

        if (decoded == null) {
            val recovered = recoverFromBackup()
            if (recovered != null) {
                backupCorrupt(rawBytes)
                return@withContext OtpLoadResult(recovered, "已从验证码数据备份恢复")
            }
        }

        backupCorrupt(rawBytes)
        return@withContext if (decoded != null) {
            OtpLoadResult(decoded.accounts.sortedBy { it.createdAt }, "部分验证码数据损坏，已保留原始备份")
        } else {
            OtpLoadResult(emptyList(), "验证码数据损坏，已保留原始备份")
        }
    }

    suspend fun save(accounts: List<OtpAccount>): Boolean = withContext(Dispatchers.IO) {
        try {
            if (paths.otpFile.exists() && readsValid(paths.otpFile)) {
                try {
                    paths.otpFile.copyTo(paths.otpBackupFile, overwrite = true)
                } catch (_: Throwable) {
                    // A failed backup never blocks the primary write.
                }
            }
            writePayload(OtpJsonCodec.encode(accounts))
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

    private fun tryDecode(raw: String): DecodedOtpVault? = try {
        OtpJsonCodec.decode(raw)
    } catch (_: Throwable) {
        null
    }

    private fun recoverFromBackup(): List<OtpAccount>? {
        if (!paths.otpBackupFile.exists()) return null
        val bytes = try {
            paths.otpBackupFile.readBytes()
        } catch (_: Throwable) {
            return null
        }
        val raw = crypto.decrypt(bytes)?.toString(Charsets.UTF_8) ?: return null
        val decoded = tryDecode(raw) ?: return null
        if (decoded.skipped > 0) return null
        writeEncryptedBytes(bytes)
        return decoded.accounts.sortedBy { it.createdAt }
    }

    private fun writePayload(payload: String): Boolean {
        val encrypted = crypto.encrypt(payload.toByteArray(Charsets.UTF_8)) ?: return false
        return writeEncryptedBytes(encrypted)
    }

    private fun writeEncryptedBytes(bytes: ByteArray): Boolean = try {
        FileOutputStream(paths.otpNewFile).use { out ->
            out.write(bytes)
            out.flush()
            out.fd.sync()
        }
        replaceAtomically(paths.otpNewFile, paths.otpFile)
    } catch (_: Throwable) {
        paths.otpNewFile.delete()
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
            paths.otpCorruptFile.writeBytes(raw)
        } catch (_: Throwable) {
            // Recovery copy is best-effort; the primary file is never deleted.
        }
    }
}
