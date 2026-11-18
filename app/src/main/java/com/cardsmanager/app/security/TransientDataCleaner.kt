package com.cardsmanager.app.security

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object TransientDataCleaner {
    suspend fun clean(context: Context) = withContext(Dispatchers.IO) {
        context.cacheDir.listFiles()?.forEach { entry ->
            when {
                entry.isDirectory && entry.name == "imports" ->
                    entry.listFiles()?.forEach { it.delete() }

                entry.name.startsWith("capture-") -> entry.delete()
                entry.name.startsWith("ocr-") -> entry.delete()
                entry.name.startsWith("wallet-export-") -> entry.delete()
            }
        }
        File(context.filesDir, "cards.json.tmp").delete()
        File(context.filesDir, "cards.json.new").delete()
        val images = File(context.filesDir, "images")
        images.listFiles()?.forEach { file ->
            if (file.name.endsWith(".tmp")) file.delete()
        }
    }
}
