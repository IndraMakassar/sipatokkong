package com.antoniusindra.sipatokkong.data.repository

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.storage.UploadStatus
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.storage.uploadAsFlow
import java.io.File
import java.time.LocalDate
import java.util.UUID

/**
 * Uploads a file for one child and returns the stored path.
 *
 * Path convention: `{anakId}/{yyyy}/{MM}/{uuid}.{ext}`. The child id **must** be the first segment:
 * every storage policy in `0001_initial_schema.sql` authorizes through
 * `public.storage_child_id(name)`, which reads `(storage.foldername(name))[1]`. Get the segment
 * order wrong and the upload is rejected, so this lives in one place rather than being copied per
 * bucket.
 */
internal suspend fun SupabaseClient.uploadChildMedia(
    bucket: String,
    anakId: String,
    bytes: ByteArray,
    ext: String,
): String {
    val path = childMediaPath(anakId, ext)
    storage.from(bucket).upload(path, bytes) { upsert = false }
    return path
}

/**
 * Streams a [file] directly to Supabase Storage without loading the entire video into heap memory,
 * emitting `0f..1f` upload progress via [onProgress].
 */
internal suspend fun SupabaseClient.uploadChildMediaFile(
    bucket: String,
    anakId: String,
    file: File,
    ext: String,
    onProgress: (Float) -> Unit = {},
): String {
    val path = childMediaPath(anakId, ext)
    storage.from(bucket).uploadAsFlow(path, file) { upsert = false }.collect { status ->
        if (status is UploadStatus.Progress && status.contentLength > 0L) {
            onProgress((status.totalBytesSend.toFloat() / status.contentLength).coerceIn(0f, 1f))
        }
    }
    return path
}

private fun childMediaPath(anakId: String, ext: String): String {
    val now = LocalDate.now()
    val month = now.monthValue.toString().padStart(2, '0')
    return "$anakId/${now.year}/$month/${UUID.randomUUID()}.$ext"
}
