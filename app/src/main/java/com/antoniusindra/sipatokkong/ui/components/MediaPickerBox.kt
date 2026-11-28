package com.antoniusindra.sipatokkong.ui.components

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.antoniusindra.sipatokkong.core.media.rememberCachedImageModel
import com.antoniusindra.sipatokkong.core.media.rememberVideoThumbnail
import com.antoniusindra.sipatokkong.data.model.MediaKind
import com.antoniusindra.sipatokkong.ui.theme.BrandTeal
import com.antoniusindra.sipatokkong.ui.theme.MutedText
import com.antoniusindra.sipatokkong.ui.theme.StatusGreenBg
import com.antoniusindra.sipatokkong.ui.theme.StatusGreenText
import com.antoniusindra.sipatokkong.ui.theme.StatusRedBg
import com.antoniusindra.sipatokkong.ui.theme.StatusRedText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Shared media picker card with clear visual states:
 * - Empty state with bordered container & format rules
 * - Image preview or extracted first-frame Video thumbnail + "✓ Video siap" confirmation badge
 * - Inline [errorText] banner directly beneath the box so rejected picks are never off-screen
 * - Optional [uploadStage] + [uploadProgress] indicator while compressing/uploading
 */
@Composable
internal fun MediaPickerBox(
    hasMedia: Boolean,
    previewUrl: String?,
    mediaKind: MediaKind?,
    mediaName: String?,
    onPick: () -> Unit,
    emptyPrompt: String = "Ketuk untuk pilih foto atau video",
    formatHint: String = "JPG, WebP, atau MP4",
    errorText: String? = null,
    uploadStage: String? = null,
    uploadProgress: Float? = null,
) {
    val showsImage = hasMedia && mediaKind == MediaKind.IMAGE && previewUrl != null
    val showsVideo = hasMedia && mediaKind == MediaKind.VIDEO
    var showVideoPlayer by remember { mutableStateOf(false) }
    var showImagePreview by remember { mutableStateOf(false) }

    if (showVideoPlayer && !previewUrl.isNullOrBlank()) {
        VideoPlayerDialog(
            videoUrl = previewUrl,
            title = "Pratinjau Video",
            onDismiss = { showVideoPlayer = false },
        )
    }

    if (showImagePreview && showsImage && !previewUrl.isNullOrBlank()) {
        ImagePreviewDialog(
            imageUrl = previewUrl,
            title = "Pratinjau Foto",
            onDismiss = { showImagePreview = false },
        )
    }

    val videoThumbnail = rememberVideoThumbnail(previewUrl.takeIf { showsVideo })

    val borderColor = when {
        errorText != null -> StatusRedText
        hasMedia -> BrandTeal
        else -> Color(0xFFCFD8DC)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .then(
                    if (!showsVideo && !showsImage) {
                        Modifier.clickable(enabled = uploadStage == null) { onPick() }
                    } else Modifier
                ),
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            border = BorderStroke(if (hasMedia || errorText != null) 1.5.dp else 1.dp, borderColor),
        ) {
            when {
                showsImage -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = uploadStage == null) { showImagePreview = true },
                        ) {
                            AsyncImage(
                                model = rememberCachedImageModel(previewUrl),
                                contentDescription = "Pratinjau foto",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Filled.ZoomIn,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        "Perbesar",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                        MediaReadyBadge(label = mediaName ?: "Foto siap diunggah")
                        OutlinedButton(
                            onClick = onPick,
                            enabled = uploadStage == null,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BrandTeal.copy(alpha = 0.45f)),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 34.dp).height(34.dp),
                        ) {
                            Icon(
                                Icons.Filled.SwapHoriz,
                                contentDescription = null,
                                tint = BrandTeal,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Ganti Media",
                                color = BrandTeal,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                showsVideo -> {
                    val canPlay = !previewUrl.isNullOrBlank() && uploadStage == null
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF23323A))
                                .clickable(enabled = canPlay) { showVideoPlayer = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            videoThumbnail?.let { bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Cuplikan video",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.38f))
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    Icons.Filled.PlayCircle,
                                    contentDescription = "Putar video",
                                    tint = Color.White,
                                    modifier = Modifier.size(54.dp),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    if (!previewUrl.isNullOrBlank()) "Ketuk untuk putar video" else "Menyiapkan pratinjau...",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        MediaReadyBadge(label = mediaName ?: "Video siap diunggah")
                        OutlinedButton(
                            onClick = onPick,
                            enabled = uploadStage == null,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BrandTeal.copy(alpha = 0.45f)),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 34.dp).height(34.dp),
                        ) {
                            Icon(
                                Icons.Filled.SwapHoriz,
                                contentDescription = null,
                                tint = BrandTeal,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Ganti Media",
                                color = BrandTeal,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                hasMedia -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MediaReadyBadge(label = mediaName ?: "Media siap diunggah")
                        Text("Ketuk untuk ganti media", style = MaterialTheme.typography.labelSmall, color = MutedText)
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Filled.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = BrandTeal,
                        )
                        Text(
                            emptyPrompt,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            formatHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedText,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        if (uploadStage != null) {
            Surface(
                color = Color(0xFFE8F4F5),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val pct = uploadProgress?.let { " ${(it * 100).toInt().coerceIn(0, 100)}%" }.orEmpty()
                    Text(
                        text = "$uploadStage$pct",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandTeal,
                    )
                    if (uploadProgress != null) {
                        LinearProgressIndicator(
                            progress = { uploadProgress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = BrandTeal,
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = BrandTeal,
                        )
                    }
                }
            }
        }

        if (errorText != null) {
            Surface(
                color = StatusRedBg,
                contentColor = StatusRedText,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = StatusRedText,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaReadyBadge(label: String) {
    Surface(
        color = StatusGreenBg,
        contentColor = StatusGreenText,
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = StatusGreenText,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = StatusGreenText,
            )
        }
    }
}
