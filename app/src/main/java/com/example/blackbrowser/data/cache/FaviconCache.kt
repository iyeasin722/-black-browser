package com.example.blackbrowser.data.cache

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

class FaviconCache(context: Context) {
    private val cacheDir = File(context.cacheDir, "favicons").apply { mkdirs() }
    private val memoryCache = LruCache<String, Bitmap>(64)
    private val incognitoMemoryCache = ConcurrentHashMap<String, Bitmap>()

    suspend fun putIcon(host: String, bitmap: Bitmap, isIncognito: Boolean) {
        if (host.isBlank()) return
        val scaled = scaleIcon(bitmap)
        if (isIncognito) {
            incognitoMemoryCache[host] = scaled
            return
        }
        memoryCache.put(host, scaled)
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(cacheDir, "${hashHost(host)}.png")
                FileOutputStream(file).use { out ->
                    scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
                }
            }
        }
    }

    suspend fun getIcon(host: String, isIncognito: Boolean = false): Bitmap? {
        if (host.isBlank()) return null
        if (isIncognito) {
            return incognitoMemoryCache[host]
        }
        memoryCache.get(host)?.let { return it }
        return withContext(Dispatchers.IO) {
            val file = File(cacheDir, "${hashHost(host)}.png")
            if (!file.exists()) return@withContext null
            runCatching {
                BitmapFactory.decodeFile(file.absolutePath)?.also { bmp ->
                    memoryCache.put(host, bmp)
                }
            }.getOrNull()
        }
    }

    fun clearIncognitoIcons() {
        incognitoMemoryCache.clear()
    }

    suspend fun clearAllNormalIcons() {
        memoryCache.evictAll()
        withContext(Dispatchers.IO) {
            cacheDir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun scaleIcon(source: Bitmap): Bitmap {
        val targetSize = 64
        return if (source.width > targetSize || source.height > targetSize) {
            Bitmap.createScaledBitmap(source, targetSize, targetSize, true)
        } else {
            source
        }
    }

    private fun hashHost(host: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(host.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
