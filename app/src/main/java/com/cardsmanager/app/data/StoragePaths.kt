package com.cardsmanager.app.data

import android.content.Context
import java.io.File

class StoragePaths(context: Context) {
    val filesDir: File = context.filesDir
    val cacheDir: File = context.cacheDir
    val cardsFile: File = File(filesDir, "cards.json")
    val cardsNewFile: File = File(filesDir, "cards.json.new")
    val cardsBackupFile: File = File(filesDir, "cards.json.bak")
    val cardsCorruptFile: File = File(filesDir, "cards.json.corrupt")
    val imagesDir: File = File(filesDir, "images")
    val importsDir: File = File(cacheDir, "imports")

    fun imageFile(name: String): File = File(imagesDir, name)

    fun ensureDirectories() {
        if (!imagesDir.exists()) imagesDir.mkdirs()
        if (!importsDir.exists()) importsDir.mkdirs()
    }
}
