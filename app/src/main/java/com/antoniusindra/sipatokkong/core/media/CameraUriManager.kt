package com.antoniusindra.sipatokkong.core.media

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

object CameraUriManager {
    fun createTempUri(context: Context): Uri = createTempFileUri(context, "camera_capture_", ".jpg")

    fun createTempVideoUri(context: Context): Uri = createTempFileUri(context, "video_capture_", ".mp4")

    private fun createTempFileUri(context: Context, prefix: String, suffix: String): Uri {
        val directory = File(context.cacheDir, "camera")
        if (!directory.exists()) {
            directory.mkdirs()
        }
        val file = File.createTempFile(prefix, suffix, directory)
        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, file)
    }
}
