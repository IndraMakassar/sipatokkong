package com.antoniusindra.sipatokkong.ui.components

import android.net.Uri
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.antoniusindra.sipatokkong.core.media.VideoDiskCache
import com.antoniusindra.sipatokkong.core.util.ErrorText
import com.antoniusindra.sipatokkong.ui.theme.BrandTeal
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Full-screen in-app video player dialog supporting both local `content://` URIs and
 * remote Supabase Storage `https://` signed URLs.
 *
 * Remote videos are fetched through [VideoDiskCache] on `Dispatchers.IO` with a 64 KB buffer
 * and live percentage indicator so:
 * - Even legacy MP4 uploads with trailing `moov` atoms load over a single fast HTTP stream
 *   instead of 3 sequential Range handshakes.
 * - Re-opening the same video (or tapping Download to Gallery afterwards) is instantaneous (0 ms)
 *   and uses zero extra mobile data.
 */
@Composable
fun VideoPlayerDialog(
    videoUrl: String,
    title: String = "Putar Video",
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    val isRemoteHttp = videoUrl.startsWith("http://") || videoUrl.startsWith("https://")
    var resolvedPlayUri by remember(videoUrl) {
        val initial = if (isRemoteHttp) {
            VideoDiskCache.getCachedFile(context, videoUrl)?.let { Uri.fromFile(it).toString() }
        } else {
            videoUrl
        }
        mutableStateOf(initial)
    }
    var fetchProgress by remember(videoUrl) { mutableFloatStateOf(0f) }
    var isFetchingRemote by remember(videoUrl) { mutableStateOf(resolvedPlayUri == null) }

    var isPreparing by remember(videoUrl) { mutableStateOf(true) }
    var isPlaying by remember(videoUrl) { mutableStateOf(false) }
    var isCompleted by remember(videoUrl) { mutableStateOf(false) }
    var durationMs by remember(videoUrl) { mutableIntStateOf(0) }
    var positionMs by remember(videoUrl) { mutableIntStateOf(0) }
    var isSeeking by remember { mutableStateOf(false) }
    var errorMessage by remember(videoUrl) { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var controlsVisible by remember { mutableStateOf(true) }

    LaunchedEffect(videoUrl, reloadNonce) {
        if (isRemoteHttp && resolvedPlayUri == null) {
            isFetchingRemote = true
            fetchProgress = 0f
            errorMessage = null
            try {
                val cached = VideoDiskCache.getOrDownload(
                    context = context,
                    signedUrl = videoUrl,
                    onProgress = { pct -> fetchProgress = pct },
                )
                resolvedPlayUri = Uri.fromFile(cached).toString()
                isFetchingRemote = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                isFetchingRemote = false
                isPreparing = false
                errorMessage = ErrorText.of(e, "Gagal memuat video. Periksa koneksi internet Anda.")
            }
        }
    }

    LaunchedEffect(isPlaying, isPreparing, isSeeking) {
        while (isPlaying && !isPreparing && !isSeeking) {
            videoViewRef?.let { vv ->
                positionMs = vv.currentPosition.coerceAtLeast(0)
            }
            delay(250L)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                videoViewRef?.let { vv ->
                    if (vv.isPlaying) {
                        vv.pause()
                        isPlaying = false
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { controlsVisible = !controlsVisible },
        ) {
            val playUri = resolvedPlayUri
            if (playUri != null) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            setBackgroundColor(android.graphics.Color.BLACK)

                            val vv = VideoView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    Gravity.CENTER,
                                )
                                setOnPreparedListener { mp ->
                                    isPreparing = false
                                    errorMessage = null
                                    durationMs = mp.duration.coerceAtLeast(0)
                                    start()
                                    isPlaying = true
                                    isCompleted = false
                                }
                                setOnCompletionListener {
                                    isPlaying = false
                                    isCompleted = true
                                    if (durationMs > 0) positionMs = durationMs
                                    controlsVisible = true
                                }
                                setOnErrorListener { _, _, _ ->
                                    isPreparing = false
                                    isPlaying = false
                                    errorMessage = "Gagal memutar video ini."
                                    true
                                }
                            }
                            videoViewRef = vv
                            addView(vv)
                        }
                    },
                    update = { container ->
                        val vv = container.getChildAt(0) as? VideoView ?: return@AndroidView
                        val tagKey = "$playUri#$reloadNonce"
                        if (vv.tag != tagKey) {
                            vv.tag = tagKey
                            isPreparing = true
                            errorMessage = null
                            vv.setVideoURI(Uri.parse(playUri))
                        }
                    },
                )
            }

            if ((isFetchingRemote || isPreparing) && errorMessage == null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(color = Color.White)
                    if (isFetchingRemote && fetchProgress > 0f) {
                        val pct = (fetchProgress * 100).toInt().coerceIn(0, 100)
                        Text(
                            text = "Memuat video... $pct%",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        LinearProgressIndicator(
                            progress = { fetchProgress.coerceIn(0f, 1f) },
                            color = BrandTeal,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier.width(180.dp),
                        )
                    } else {
                        Text(
                            text = "Menyiapkan video...",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            errorMessage?.let { err ->
                Surface(
                    color = Color(0xDD1C252B),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFFFB4AB),
                            modifier = Modifier.size(40.dp),
                        )
                        Text(
                            text = err,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = {
                                if (isRemoteHttp) resolvedPlayUri = null
                                reloadNonce++
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandTeal),
                        ) {
                            Text("Coba Lagi")
                        }
                    }
                }
            }

            if (controlsVisible || !isPlaying || errorMessage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Surface(
                        color = Color.White.copy(alpha = 0.18f),
                        shape = CircleShape,
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Tutup video",
                                tint = Color.White,
                            )
                        }
                    }
                }

                if (!isFetchingRemote && !isPreparing && errorMessage == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        if (durationMs > 0) {
                            Slider(
                                value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                                onValueChange = { newVal ->
                                    isSeeking = true
                                    positionMs = newVal.toInt()
                                },
                                onValueChangeFinished = {
                                    videoViewRef?.seekTo(positionMs)
                                    isSeeking = false
                                },
                                valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = BrandTeal,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                                ),
                                modifier = Modifier.fillMaxWidth().height(28.dp),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    videoViewRef?.let { vv ->
                                        if (vv.isPlaying) {
                                            vv.pause()
                                            isPlaying = false
                                        } else {
                                            if (isCompleted) {
                                                vv.seekTo(0)
                                                positionMs = 0
                                                isCompleted = false
                                            }
                                            vv.start()
                                            isPlaying = true
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = when {
                                        isCompleted -> Icons.Filled.Replay
                                        isPlaying -> Icons.Filled.Pause
                                        else -> Icons.Filled.PlayArrow
                                    },
                                    contentDescription = if (isPlaying) "Jeda" else "Putar",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }

                            Text(
                                text = "${formatDurationMs(positionMs)} / ${formatDurationMs(durationMs)}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatDurationMs(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.ROOT, "%02d:%02d", min, sec)
}
