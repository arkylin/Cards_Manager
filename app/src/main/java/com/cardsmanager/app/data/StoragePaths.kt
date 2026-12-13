package com.cardsmanager.app.data

import android.content.Context
import java.io.File

class StoragePaths(context: Context) {
    val filesDir: File = context.filesDir
    val cacheDir: File = context.cacheDir
    val cardsFile: File = File(filesDir, "cards.enc")
    val cardsNewFile: File = File(filesDir, "cards.enc.new")
    val cardsBackupFile: File = File(filesDir, "cards.enc.bak")
    val cardsCorruptFile: File = File(filesDir, "cards.enc.corrupt")
    val otpFile: File = File(filesDir, "otp.enc")
    val otpNewFile: File = File(filesDir, "otp.enc.new")
    val otpBackupFile: File = File(filesDir, "otp.enc.bak")
    val otpCorruptFile: File = File(filesDir, "otp.enc.corrupt")
    val imagesDir: File = File(filesDir, "images")
    val importsDir: File = File(cacheDir, "imports")

    fun imageFile(name: String): File =
        File(imagesDir, if (name.endsWith(ENCRYPTED_SUFFIX)) name else name + ENCRYPTED_SUFFIX)

    fun ensureDirectories() {
        if (!imagesDir.exists()) imagesDir.mkdirs()
        if (!importsDir.exists()) importsDir.mkdirs()
    }

    companion object {
        const val ENCRYPTED_SUFFIX = ".enc"
    }
}
