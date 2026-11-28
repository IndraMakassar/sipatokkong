package com.antoniusindra.sipatokkong.core.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.abedelazizshe.lightcompressorlibrary.CompressionProgressListener
import com.abedelazizshe.lightcompressorlibrary.VideoQuality
import com.abedelazizshe.lightcompressorlibrary.compressor.Compressor
import com.abedelazizshe.lightcompressorlibrary.config.Configuration
import com.antoniusindra.sipatokkong.core.util.UserFacingException
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Prepares a picked or camera-recorded video for upload as a streamable `.mp4` temporary [File].
 *
 * Calls [Compressor.compressVideo] directly rather than `VideoCompressor.start(...)` because
 * `VideoCompressor.start` invokes `getMediaPath()`, which queries the legacy `MediaStore` `_data`
 * column and crashes on `FileProvider` URIs (`CameraUriManager` -> `"Rekam Video"`) as well as
 * modern Photo Picker URIs.
 */
object VideoCompressorHelper {

    private const val TAG = "VideoCompressorHelper"

    /**
     * Only tiny clips (≤ 1 MB) skip `Compressor`; clips > 1 MB (including camera recordings) are
     * compressed into 720p H.264 `.mp4` with `moov` placed at the front for instant HTTP streaming.
     */
    private const val SKIP_COMPRESSION_THRESHOLD_BYTES: Long = 1L * 1024 * 1024
    private const val MAX_DIMENSION_PX: Int = 1280

    suspend fun prepareForUpload(
        context: Context,
        uri: Uri,
        isAlreadyMp4: Boolean,
        rawSizeBytes: Long?,
        onProgress: (Float) -> Unit = {},
    ): File {
        if (isAlreadyMp4 && rawSizeBytes != null && rawSizeBytes in 1L..SKIP_COMPRESSION_THRESHOLD_BYTES) {
            return copyUriToTempMp4(context, uri).also { onProgress(1f) }
        }

        val compressed = runCatching {
            compressDirect(context, uri, onProgress)
        }.onFailure { e ->
            Log.w(TAG, "Video compression failed: ${e.message}", e)
        }.getOrNull()

        if (compressed != null && compressed.exists() && compressed.length() > 0L) {
            return compressed
        }

        // Fallback: if hardware codec declined (e.g. ultra-short clip) and the source is already
        // MP4 within the 50 MB bucket ceiling, upload the original MP4 stream safely.
        if (isAlreadyMp4 && (rawSizeBytes == null || rawSizeBytes <= MediaUploadLimits.MAX_VIDEO_UPLOAD_BYTES)) {
            val fallback = copyUriToTempMp4(context, uri)
            if (fallback.length() <= MediaUploadLimits.MAX_VIDEO_UPLOAD_BYTES) {
                onProgress(1f)
                return fallback
            }
            fallback.delete()
        }

        throw UserFacingException(
            "Gagal memproses video ini. Coba gunakan video format MP4 berdurasi lebih pendek."
        )
    }

    private suspend fun copyUriToTempMp4(context: Context, uri: Uri): File = withContext(Dispatchers.IO) {
        val target = File.createTempFile("upload_vid_", ".mp4", context.cacheDir)
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().buffered(64 * 1024).use { out -> input.copyTo(out) }
            } ?: throw UserFacingException("Gagal membaca file video dari perangkat.")
            target
        } catch (e: Exception) {
            target.delete()
            if (e is UserFacingException) throw e
            throw UserFacingException("Gagal membaca file video dari perangkat.")
        }
    }

    private data class SourceMeta(
        val targetWidth: Double?,
        val targetHeight: Double?,
        val bitrateMbps: Int,
    )

    private fun inspectTargetSpec(context: Context, uri: Uri): SourceMeta {
        var srcW = 0
        var srcH = 0
        var durationMs = 0L
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                srcW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                srcH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally {
                runCatching { retriever.release() }
            }
        }

        val (outW, outH) = if (srcW > 0 && srcH > 0) {
            val maxSide = maxOf(srcW, srcH)
            val scale = if (maxSide > MAX_DIMENSION_PX) MAX_DIMENSION_PX.toDouble() / maxSide else 1.0
            // Align to multiples of 16 so both hardware (MTK/QTI/Exynos) and c2.android.avc encoders accept it.
            val alignedW = (((srcW * scale).toInt() / 16) * 16).coerceAtLeast(160)
            val alignedH = (((srcH * scale).toInt() / 16) * 16).coerceAtLeast(160)
            alignedW.toDouble() to alignedH.toDouble()
        } else {
            null to null
        }

        // Keep compressed output comfortably below the 50 MB bucket limit even for multi-minute clips.
        val durationSec = (durationMs / 1000L).coerceAtLeast(1L)
        val bitrateMbps = if (durationSec > 110L) 1 else 2

        return SourceMeta(
            targetWidth = outW,
            targetHeight = outH,
            bitrateMbps = bitrateMbps,
        )
    }

    private suspend fun compressDirect(
        context: Context,
        uri: Uri,
        onProgress: (Float) -> Unit,
    ): File = withContext(Dispatchers.Default) {
        val outDir = File(context.cacheDir, "video_compress").apply { if (!exists()) mkdirs() }
        val id = UUID.randomUUID().toString()
        val tempDest = File(outDir, "raw_$id.mp4")
        val streamDest = File(outDir, "stream_$id.mp4")

        val spec = inspectTargetSpec(context, uri)
        val config = Configuration(
            quality = VideoQuality.MEDIUM,
            isMinBitrateCheckEnabled = false,
            videoBitrateInMbps = spec.bitrateMbps,
            disableAudio = false,
            keepOriginalResolution = false,
            videoWidth = spec.targetWidth,
            videoHeight = spec.targetHeight,
            videoNames = listOf(id),
        )

        Compressor.isRunning = true
        onProgress(0.02f)

        try {
            val result = Compressor.compressVideo(
                index = 0,
                context = context.applicationContext,
                srcUri = uri,
                destination = tempDest.absolutePath,
                streamableFile = streamDest.absolutePath,
                configuration = config,
                listener = object : CompressionProgressListener {
                    override fun onProgressChanged(index: Int, percent: Float) {
                        onProgress((percent / 100f).coerceIn(0.02f, 0.99f))
                    }

                    override fun onProgressCancelled(index: Int) = Unit
                },
            )

            if (!result.success) {
                tempDest.delete()
                streamDest.delete()
                throw IllegalStateException(result.failureMessage ?: "Compressor returned failure")
            }

            val chosen = when {
                streamDest.exists() && streamDest.length() > 0L -> {
                    tempDest.delete()
                    streamDest
                }
                !result.path.isNullOrBlank() && File(result.path!!).let { it.exists() && it.length() > 0L } -> {
                    val f = File(result.path!!)
                    if (f.absolutePath != tempDest.absolutePath) tempDest.delete()
                    if (f.absolutePath != streamDest.absolutePath) streamDest.delete()
                    f
                }
                tempDest.exists() && tempDest.length() > 0L -> {
                    streamDest.delete()
                    tempDest
                }
                else -> {
                    tempDest.delete()
                    streamDest.delete()
                    throw IllegalStateException("Compressed output file is empty")
                }
            }

            onProgress(1f)
            chosen
        } catch (e: Throwable) {
            Compressor.isRunning = false
            tempDest.delete()
            streamDest.delete()
            throw e
        }
    }
}
