package com.antoniusindra.sipatokkong.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Strips ephemeral Supabase `?token=...` query parameters so signed URLs for the same object map
 * to a single stable cache key across screen opens and app restarts.
 */
internal fun stableMediaCacheKey(urlOrUri: String): String = urlOrUri.substringBefore('?')

/**
 * Builds a Coil [ImageRequest] pinned to [stableMediaCacheKey] so photo thumbnails hit RAM/Disk
 * cache immediately instead of re-downloading whenever a new signed URL token is minted.
 */
@Composable
internal fun rememberCachedImageModel(urlOrUri: String?): Any? {
    val context = LocalContext.current
    return remember(context, urlOrUri) {
        if (urlOrUri.isNullOrBlank()) {
            null
        } else {
            val key = stableMediaCacheKey(urlOrUri)
            ImageRequest.Builder(context)
                .data(urlOrUri)
                .memoryCacheKey(key)
                .diskCacheKey(key)
                .crossfade(true)
                .build()
        }
    }
}

/**
 * Two-tier (RAM `LruCache` + persistent `.jpg` disk cache) first-frame thumbnail loader for both
 * local `content://` videos and remote `https://` Supabase Storage videos.
 */
internal object VideoThumbnailCache {
    private const val MAX_THUMB_PX = 480
    private val memoryCache = object : LruCache<String, Bitmap>(36) {}

    fun peekMemory(urlOrUri: String?): Bitmap? {
        if (urlOrUri.isNullOrBlank()) return null
        return memoryCache.get(stableMediaCacheKey(urlOrUri))
    }

    suspend fun loadOrExtract(context: Context, urlOrUri: String): Bitmap? {
        val key = stableMediaCacheKey(urlOrUri)
        memoryCache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "video_thumbs").apply { if (!exists()) mkdirs() }
            val diskFile = File(dir, "${sha256Hex(key)}.jpg")

            if (diskFile.exists() && diskFile.length() > 0L) {
                BitmapFactory.decodeFile(diskFile.absolutePath)?.also { bmp ->
                    memoryCache.put(key, bmp)
                    return@withContext bmp
                }
            }

            val rawFrame = runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    val localCached = VideoDiskCache.getCachedFile(context, key)
                    when {
                        localCached != null -> retriever.setDataSource(localCached.absolutePath)
                        urlOrUri.startsWith("content://") || urlOrUri.startsWith("file://") ->
                            retriever.setDataSource(context, Uri.parse(urlOrUri))
                        urlOrUri.startsWith("http://") || urlOrUri.startsWith("https://") ->
                            retriever.setDataSource(urlOrUri, HashMap())
                        else -> return@runCatching null
                    }
                    retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrNull() ?: return@withContext null

            val scaled = downscaleBitmap(rawFrame, MAX_THUMB_PX)
            if (scaled !== rawFrame) {
                runCatching { rawFrame.recycle() }
            }

            runCatching {
                diskFile.outputStream().buffered().use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
                }
            }

            memoryCache.put(key, scaled)
            scaled
        }
    }

    private fun downscaleBitmap(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= 0 || h <= 0 || (w <= maxDim && h <= maxDim)) return src
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, targetW, targetH, true)
    }

    internal fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (b in digest) append(String.format("%02x", b))
        }
    }
}

@Composable
internal fun rememberVideoThumbnail(urlOrUri: String?): Bitmap? {
    val context = LocalContext.current
    var bitmap by remember(urlOrUri) { mutableStateOf(VideoThumbnailCache.peekMemory(urlOrUri)) }

    LaunchedEffect(urlOrUri) {
        if (!urlOrUri.isNullOrBlank() && bitmap == null) {
            bitmap = VideoThumbnailCache.loadOrExtract(context, urlOrUri)
        }
    }
    return bitmap
}
