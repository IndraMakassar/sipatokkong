package com.antoniusindra.sipatokkong.core.media

import android.content.Context
import android.os.SystemClock
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Bounded local disk cache (`cacheDir/video_cache`, max 120 MB) + fast 64 KB-buffered `Dispatchers.IO`
 * downloader for private Supabase Storage videos via signed URLs.
 *
 * Solves two bottlenecks at once:
 * 1. Downloads run purely on `Dispatchers.IO` with a 64 KB buffer and throttled UI progress updates
 *    (instead of unbuffered Main-thread chunk writes).
 * 2. Once a video is downloaded or cached once, re-playing it or saving it to Gallery is instant
 *    and consumes zero extra mobile data.
 */
internal object VideoDiskCache {
    private const val DIR_NAME = "video_cache"
    private const val MAX_CACHE_BYTES: Long = 120L * 1024 * 1024
    private const val BUFFER_BYTES: Int = 64 * 1024

    fun getCachedFile(context: Context, rawUrlOrKey: String): File? {
        val key = stableMediaCacheKey(rawUrlOrKey)
        val file = cacheFileFor(context, key)
        return if (file.exists() && file.length() > 0L) {
            file.setLastModified(System.currentTimeMillis())
            file
        } else {
            null
        }
    }

    suspend fun getOrDownload(
        context: Context,
        signedUrl: String,
        cacheKey: String = stableMediaCacheKey(signedUrl),
        expectedBytes: Long = -1L,
        onProgress: (Float) -> Unit = {},
    ): File = withContext(Dispatchers.IO) {
        getCachedFile(context, cacheKey)?.let { existing ->
            onProgress(1f)
            return@withContext existing
        }

        val dir = cacheDir(context)
        val target = cacheFileFor(context, cacheKey)
        val temp = File.createTempFile("dl_", ".tmp", dir)

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(signedUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("Accept-Encoding", "identity")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Gagal mengunduh media (HTTP $code).")
            }

            val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: expectedBytes
            var received = 0L
            var lastEmitTime = 0L
            var lastEmitPct = -1f

            BufferedInputStream(conn.inputStream, BUFFER_BYTES).use { input ->
                BufferedOutputStream(FileOutputStream(temp), BUFFER_BYTES).use { output ->
                    val buf = ByteArray(BUFFER_BYTES)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buf)
                        if (read == -1) break
                        output.write(buf, 0, read)
                        received += read

                        if (totalBytes > 0L) {
                            val pct = (received.toFloat() / totalBytes).coerceIn(0f, 1f)
                            val now = SystemClock.elapsedRealtime()
                            if (pct - lastEmitPct >= 0.02f || now - lastEmitTime >= 120L || pct >= 1f) {
                                lastEmitPct = pct
                                lastEmitTime = now
                                onProgress(pct)
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            onProgress(1f)
            trimToBudget(dir, keep = target)
            target
        } catch (e: Exception) {
            temp.delete()
            throw e
        } finally {
            conn?.disconnect()
        }
    }

    private fun cacheDir(context: Context): File =
        File(context.cacheDir, DIR_NAME).apply { if (!exists()) mkdirs() }

    private fun cacheFileFor(context: Context, stableKey: String): File =
        File(cacheDir(context), "${VideoThumbnailCache.sha256Hex(stableKey)}.mp4")

    private fun trimToBudget(dir: File, keep: File) {
        val files = dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") } ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_CACHE_BYTES) return

        for (f in files.sortedBy { it.lastModified() }) {
            if (total <= MAX_CACHE_BYTES) break
            if (f.absolutePath == keep.absolutePath) continue
            val len = f.length()
            if (f.delete()) total -= len
        }
    }
}
