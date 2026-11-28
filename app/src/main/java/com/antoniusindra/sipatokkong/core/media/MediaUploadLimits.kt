package com.antoniusindra.sipatokkong.core.media

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import com.antoniusindra.sipatokkong.data.model.MediaKind
import java.util.Locale

/**
 * Central upload rules for photos and videos across volunteer & parent forms.
 */
object MediaUploadLimits {

    /** 6 MB post-compression ceiling (matches `presensi` bucket; images target ≤ 200 KB). */
    const val MAX_IMAGE_UPLOAD_BYTES: Long = 6L * 1024 * 1024

    /**
     * 150 MB raw video pick ceiling before on-device compression (`VideoCompressorHelper`).
     * Accommodates 1080p/4K phone camera clips while rejecting multi-gigabyte movies upfront.
     */
    const val MAX_RAW_VIDEO_PICK_BYTES: Long = 150L * 1024 * 1024

    /** 50 MB post-compression ceiling matching Supabase Storage bucket `file_size_limit` (`52428800`). */
    const val MAX_VIDEO_UPLOAD_BYTES: Long = 50L * 1024 * 1024

    const val IMAGE_ONLY_HINT: String =
        "Foto diperkecil otomatis (≤200 KB, maks. 6 MB)."

    const val IMAGE_AND_VIDEO_HINT: String =
        "Foto atau Video (otomatis diperkecil hemat kuota, maks. video 150 MB)."

    private val SUPPORTED_IMAGE_EXTS = setOf("jpg", "jpeg", "webp", "png", "heic", "heif")
    private val SUPPORTED_VIDEO_EXTS = setOf("mp4", "mov", "m4v", "3gp", "3gpp", "webm", "mkv")

    sealed interface PickValidation {
        data class Valid(
            val kind: MediaKind,
            val ext: String,
            val sizeBytes: Long?,
            val fileName: String? = null,
        ) : PickValidation {
            val isAlreadyMp4: Boolean get() = ext.equals("mp4", ignoreCase = true)

            val displayLabel: String
                get() {
                    val typeWord = if (kind == MediaKind.VIDEO) "Video siap" else "Foto siap"
                    val sizePart = sizeBytes?.takeIf { it > 0 }?.let { " • ${formatSizeMb(it)}" }.orEmpty()
                    return "$typeWord (.$ext$sizePart)"
                }
        }

        data class Invalid(val message: String) : PickValidation
    }

    /**
     * Validates MIME type (with filename extension fallback for OEM pickers) and raw video size.
     */
    fun validatePickedMedia(
        mime: String?,
        sizeBytes: Long?,
        displayName: String? = null,
    ): PickValidation {
        val cleanMime = mime?.lowercase(Locale.ROOT)?.trim()
        val nameExt = displayName
            ?.substringAfterLast('.', missingDelimiterValue = "")
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotBlank() }

        val resolved: Pair<MediaKind, String>? = when {
            cleanMime == "image/jpeg" || cleanMime == "image/jpg" -> MediaKind.IMAGE to "jpg"
            cleanMime == "image/webp" -> MediaKind.IMAGE to "webp"
            cleanMime == "image/png" -> MediaKind.IMAGE to "png"
            cleanMime == "image/heic" || cleanMime == "image/heif" -> MediaKind.IMAGE to "heic"
            cleanMime?.startsWith("image/") == true -> MediaKind.IMAGE to (nameExt ?: "jpg")

            cleanMime == "video/mp4" -> MediaKind.VIDEO to "mp4"
            cleanMime == "video/quicktime" -> MediaKind.VIDEO to "mov"
            cleanMime == "video/3gpp" || cleanMime == "video/3gp" -> MediaKind.VIDEO to "3gp"
            cleanMime == "video/webm" -> MediaKind.VIDEO to "webm"
            cleanMime == "video/x-matroska" -> MediaKind.VIDEO to "mkv"
            cleanMime?.startsWith("video/") == true -> MediaKind.VIDEO to (nameExt ?: "mp4")

            nameExt != null && nameExt in SUPPORTED_IMAGE_EXTS ->
                MediaKind.IMAGE to (if (nameExt == "jpeg") "jpg" else nameExt)
            nameExt != null && nameExt in SUPPORTED_VIDEO_EXTS ->
                MediaKind.VIDEO to (if (nameExt == "3gpp") "3gp" else nameExt)

            else -> null
        }

        val (kind, ext) = resolved ?: return PickValidation.Invalid(
            "Format file tidak didukung. Pilih foto (JPG/PNG/WebP) atau video (MP4/MOV)."
        )

        if (kind == MediaKind.VIDEO && sizeBytes != null && sizeBytes > MAX_RAW_VIDEO_PICK_BYTES) {
            return PickValidation.Invalid(
                "Ukuran video (${formatSizeMb(sizeBytes)}) melebihi batas maksimal 150 MB. " +
                    "Pilih atau rekam video berdurasi lebih pendek."
            )
        }

        return PickValidation.Valid(
            kind = kind,
            ext = ext,
            sizeBytes = sizeBytes,
            fileName = displayName,
        )
    }

    /** Queries the stream size from [resolver] without copying bytes into heap memory. */
    fun querySizeBytes(resolver: ContentResolver, uri: Uri): Long? {
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && cursor.moveToFirst() && !cursor.isNull(idx)) {
                    val size = cursor.getLong(idx)
                    if (size >= 0L) return size
                }
            }
        }
        return runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.length.takeIf { it >= 0L }
            }
        }.getOrNull()
    }

    fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst() && !cursor.isNull(idx)) {
                cursor.getString(idx)?.takeIf { it.isNotBlank() }
            } else null
        }
    }.getOrNull() ?: uri.lastPathSegment

    fun formatSizeMb(bytes: Long): String {
        if (bytes < 1024L * 1024L) {
            val kb = (bytes / 1024.0).coerceAtLeast(1.0)
            return String.format(Locale.forLanguageTag("id-ID"), "%.0f KB", kb)
        }
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(Locale.forLanguageTag("id-ID"), "%.1f MB", mb)
    }
}
