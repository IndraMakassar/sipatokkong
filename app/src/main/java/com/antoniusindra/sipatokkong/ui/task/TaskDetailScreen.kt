package com.antoniusindra.sipatokkong.ui.task

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.antoniusindra.sipatokkong.core.media.CameraUriManager
import com.antoniusindra.sipatokkong.core.media.MediaDownloadState
import com.antoniusindra.sipatokkong.core.media.rememberCachedImageModel
import com.antoniusindra.sipatokkong.core.media.rememberVideoThumbnail
import com.antoniusindra.sipatokkong.core.push.PushPayload
import com.antoniusindra.sipatokkong.data.model.ChildResponse
import com.antoniusindra.sipatokkong.data.model.Documentation
import com.antoniusindra.sipatokkong.data.model.WorkDuration
import com.antoniusindra.sipatokkong.ui.components.DownloadIconButton
import com.antoniusindra.sipatokkong.ui.components.ImagePreviewDialog
import com.antoniusindra.sipatokkong.ui.components.MediaDownloadHost
import com.antoniusindra.sipatokkong.ui.components.MediaPickerBox
import com.antoniusindra.sipatokkong.ui.components.RichTextDisplay
import com.antoniusindra.sipatokkong.ui.components.VideoPlayerDialog
import com.antoniusindra.sipatokkong.ui.theme.BrandTeal
import com.antoniusindra.sipatokkong.ui.theme.MutedText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DetailDateFormat =
    DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy", Locale.forLanguageTag("id-ID"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailScreen(
    tugasId: String?,
    /**
     * The day to open, or null when the caller has none -- a notification tap, which carries only
     * the task id. The ViewModel then resolves one from the task's recurrence rule.
     */
    occurrenceDate: LocalDate?,
    onBack: () -> Unit,
    viewModel: TaskDetailViewModel = viewModel(factory = TaskDetailViewModel.Factory),
    completionId: String? = null,
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val downloadState by viewModel.download.state.collectAsStateWithLifecycle()
    val context = LocalContext.current


    // Clears the tray card for this task on the way in.
    //
    // setAutoCancel(true) already covers arriving BY the notification. This covers the
    // other door -- reaching here from the inbox or the home screen -- where the card
    // would otherwise sit there. Now that messages accumulate into a single card, one
    // left behind would keep growing with replies the reader has already seen.
    //
    // In the composable rather than the ViewModel: the ViewModels here stay free of
    // Android framework types, and a notification is a view concern.
    val trayContext = LocalContext.current
    LaunchedEffect(tugasId, completionId) {
        (completionId ?: tugasId)?.let {
            NotificationManagerCompat.from(trayContext).cancel(PushPayload.trayIdForEntity(it))
        }
    }

    LaunchedEffect(tugasId, occurrenceDate, completionId) {
        if (completionId != null) viewModel.loadCompletion(completionId)
        else if (tugasId != null) viewModel.load(tugasId, occurrenceDate)
    }
    LaunchedEffect(ui.proofToastEvent) {
        ui.proofToastEvent?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            viewModel.consumeProofToast()
        }
    }
    LaunchedEffect(ui.isSuccess) {
        if (ui.isSuccess) {
            Toast.makeText(context, "Bukti terkirim, tugas ditandai selesai!", Toast.LENGTH_SHORT).show()
            onBack()
        }
    }

    val proofPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.onProofPicked(uri) }

    // rememberSaveable, not remember: handing control to the camera app can take this process down,
    // and a plain remember would come back null with the photo already on disk and unreachable.
    // Same reason CreatePresensiScreen does it.
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var videoCaptureUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success -> if (success) cameraUri?.let { viewModel.onProofPicked(it) } }

    val videoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CaptureVideo()
    ) { success -> if (success) videoCaptureUri?.let { viewModel.onProofPicked(it) } }

    var showSourceChoice by rememberSaveable { mutableStateOf(false) }

    if (showSourceChoice) {
        ProofSourceDialog(
            onDismiss = { showSourceChoice = false },
            onCameraPhoto = {
                showSourceChoice = false
                val uri = CameraUriManager.createTempUri(context)
                cameraUri = uri
                cameraLauncher.launch(uri)
            },
            onCameraVideo = {
                showSourceChoice = false
                val uri = CameraUriManager.createTempVideoUri(context)
                videoCaptureUri = uri
                videoLauncher.launch(uri)
            },
            onGallery = {
                showSourceChoice = false
                proofPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                )
            },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Program Ajar", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = BrandTeal,
                    navigationIconContentColor = BrandTeal,
                )
            )
        },
        bottomBar = {
            if (ui.tugas != null) {
                SubmitBar(
                    alreadyDone = ui.alreadyDone,
                    cancelled = ui.tugas?.cancelledAt != null,
                    isSubmitting = ui.isSubmitting,
                    uploadStage = ui.uploadStage,
                    uploadProgress = ui.uploadProgress,
                    onSubmit = viewModel::submit,
                )
            }
        }
    ) { innerPadding ->
        when {
            ui.isLoading -> Box(Modifier.fillMaxSize().padding(innerPadding), Alignment.Center) {
                CircularProgressIndicator()
            }

            ui.loadError != null -> Box(Modifier.fillMaxSize().padding(innerPadding), Alignment.Center) {
                com.antoniusindra.sipatokkong.ui.components.ErrorRetry(ui.loadError!!, viewModel::retry)
            }

            ui.tugas != null -> DetailBody(
                modifier = Modifier.padding(innerPadding),
                ui = ui,
                download = downloadState,
                onDownloadDemo = { viewModel.demoRef()?.let(viewModel.download::request) },
                onDownloadProof = { viewModel.proofRef()?.let(viewModel.download::request) },
                onResponse = viewModel::onResponseChange,
                onDuration = viewModel::onDurationChange,
                onCatatan = viewModel::onCatatanChange,
                onPickProof = { showSourceChoice = true },
            )
        }
    }

    MediaDownloadHost(
        state = downloadState,
        onConfirm = viewModel.download::confirm,
        onCancel = viewModel.download::cancel,
        onDismissMessage = viewModel.download::dismissMessage,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DetailBody(
    modifier: Modifier,
    ui: TaskDetailUiState,
    download: MediaDownloadState,
    onDownloadDemo: () -> Unit,
    onDownloadProof: () -> Unit,
    onResponse: (ChildResponse) -> Unit,
    onDuration: (WorkDuration) -> Unit,
    onCatatan: (String) -> Unit,
    onPickProof: () -> Unit,
) {
    val tugas = ui.tugas!!
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Labelled so the parent knows this is the volunteer's demonstration, not their own upload.
        Text("Media Ajar", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        MediaHero(
            mediaUrl = ui.mediaUrl,
            isVideo = tugas.mediaKind == "video",
            download = download,
            onDownload = onDownloadDemo,
        )

        // Info card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tugas.judul, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Instruksi", fontWeight = FontWeight.SemiBold, color = MutedText)
                RichTextDisplay(tugas.instruksi ?: "-")

                // Read-only: the volunteer chooses the aids, the parent only needs to know what
                // to have ready. Hidden entirely when there are none, so tasks that need no aid
                // don't show an empty heading.
                val aids = tugas.alatBantuLabels
                if (aids.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text("Media Dukung", fontWeight = FontWeight.SemiBold, color = MutedText)
                    // verticalArrangement matters: without it, chips that wrap onto a second
                    // line sit flush against the one above. Same values as the FlowRow in
                    // CreateFeedbackScreen so both read alike.
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        aids.forEach { label ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    "⏱ Prioritas ${priorityLabel(tugas.priorityLevel)}" +
                        (ui.occurrenceDate?.let { " • Jadwal ${it.format(DetailDateFormat)}" } ?: "") +
                        (if (tugas.isRecurring) " • ${tugas.toRecurrenceRule().describe()}" else ""),
                    color = BrandTeal,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        if (ui.tugas?.cancelledAt != null) {
            Text("Tugas ini dibatalkan oleh relawan.", color = MaterialTheme.colorScheme.error)
        } else if (ui.alreadyDone) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = BrandTeal)
                Spacer(Modifier.size(8.dp))
                Text(
                    if (tugas.isRecurring) {
                        "Jadwal ini sudah ditandai selesai. Jadwal berikutnya tetap perlu dikerjakan."
                    } else {
                        "Tugas ini sudah ditandai selesai."
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }

            ui.submittedProof?.let { proof ->
                SubmittedProof(
                    proof = proof,
                    proofUrl = ui.submittedProofUrl,
                    download = download,
                    onDownload = onDownloadProof,
                )
            }

            ui.feedbackRelawan?.let { feedback ->
                Spacer(Modifier.height(8.dp))
                Text("Masukan / Feedback Relawan", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = BrandTeal)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD)),
                ) {
                    Text(
                        text = feedback,
                        modifier = Modifier.padding(14.dp),
                        fontSize = 15.sp,
                        color = Color.Black,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        } else {
            // Independence selector — 2x2 grid, because four cards with labels as long as
            // "Dengan Bantuan Penuh" do not fit across a single phone-width row.
            Text("Seberapa mandiri anak mengerjakan ini?", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChildResponse.entries.chunked(2).forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        row.forEach { r ->
                            ResponseCard(
                                response = r,
                                selected = ui.response == r,
                                onClick = { onResponse(r) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Duration
            Text("Berapa lama dikerjakan?", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkDuration.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { d ->
                            FilterChip(
                                selected = ui.duration == d,
                                onClick = { onDuration(d) },
                                label = { Text(d.label) },
                            )
                        }
                    }
                }
            }

            // Catatan
            Text("Catatan Tambahan", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            OutlinedTextField(
                value = ui.catatan,
                onValueChange = onCatatan,
                placeholder = { Text("Tuliskan komentar atau observasi tambahan di sini...") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            // The same MediaPickerBox the volunteer's presensi and program-ajar forms use, rather
            // than a second way of doing the same thing. It replaces a plain AsyncImage that showed
            // the chosen file and could not be tapped: a parent who picked the wrong photo had no
            // way to change it except leaving the screen and coming back.
            //
            // Moving the picker here is also what lets the bottom button mean ONE thing. It used to
            // pick when there was no proof and submit when there was, distinguished only by its
            // label -- two similar sentences carrying the difference between "choose a file" and
            // "send this, irreversibly", on a screen built for people who find reading hard.
            Text("Bukti Pengerjaan", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            MediaPickerBox(
                hasMedia = ui.proofUri != null,
                previewUrl = ui.proofUri,
                mediaKind = ui.proofKind,
                mediaName = ui.proofName,
                onPick = onPickProof,
                emptyPrompt = "Ketuk untuk ambil foto/video atau pilih dari galeri",
                formatHint = com.antoniusindra.sipatokkong.core.media.MediaUploadLimits.IMAGE_AND_VIDEO_HINT,
                errorText = ui.proofError,
                uploadStage = ui.uploadStage,
                uploadProgress = ui.uploadProgress,
            )
            if (ui.proofUri != null) {
                Text(
                    text = com.antoniusindra.sipatokkong.core.media.MediaUploadLimits.IMAGE_AND_VIDEO_HINT,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                )
            }

            if (ui.submitError != null && ui.proofError == null) {
                Text(ui.submitError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

/**
 * The volunteer's demo media, playable directly in-app for videos + downloadable to gallery.
 */
@Composable
internal fun MediaHero(
    mediaUrl: String?,
    isVideo: Boolean,
    download: MediaDownloadState,
    onDownload: () -> Unit,
) {
    var showPlayer by remember { mutableStateOf(false) }
    var showImagePreview by remember { mutableStateOf(false) }
    val videoThumb = rememberVideoThumbnail(mediaUrl.takeIf { isVideo })

    if (showPlayer && isVideo && !mediaUrl.isNullOrBlank()) {
        VideoPlayerDialog(
            videoUrl = mediaUrl,
            title = "Video Demonstrasi",
            onDismiss = { showPlayer = false },
        )
    }

    if (showImagePreview && !isVideo && !mediaUrl.isNullOrBlank()) {
        ImagePreviewDialog(
            imageUrl = mediaUrl,
            title = "Foto Demonstrasi",
            onDismiss = { showImagePreview = false },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF23323A))
            .then(
                when {
                    isVideo && !mediaUrl.isNullOrBlank() -> Modifier.clickable { showPlayer = true }
                    !isVideo && !mediaUrl.isNullOrBlank() -> Modifier.clickable { showImagePreview = true }
                    else -> Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (mediaUrl != null && !isVideo) {
            AsyncImage(
                model = rememberCachedImageModel(mediaUrl),
                contentDescription = "Media demonstrasi",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp),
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
                    Spacer(Modifier.size(4.dp))
                    Text(
                        "Perbesar",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        if (isVideo) {
            videoThumb?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Thumbnail video demonstrasi",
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
                if (mediaUrl.isNullOrBlank()) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Menyiapkan video...",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Icon(
                        Icons.Filled.PlayCircle,
                        contentDescription = "Putar video demonstrasi",
                        tint = Color.White,
                        modifier = Modifier.size(64.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Ketuk untuk putar video",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        DownloadIconButton(
            state = download,
            onDownload = onDownload,
            modifier = Modifier.align(Alignment.TopEnd),
            contentDescription = if (isVideo) "Unduh video ke galeri" else "Unduh foto ke galeri",
        )
    }
}

/**
 * The proof this parent already sent for this date, playable/zoomable in-app.
 */
@Composable
private fun SubmittedProof(
    proof: Documentation,
    proofUrl: String?,
    download: MediaDownloadState,
    onDownload: () -> Unit,
) {
    val isVideo = proof.mediaKind == "video"
    var showPlayer by remember { mutableStateOf(false) }
    var showImagePreview by remember { mutableStateOf(false) }
    val proofVideoThumb = rememberVideoThumbnail(proofUrl.takeIf { isVideo })

    if (showPlayer && isVideo && !proofUrl.isNullOrBlank()) {
        VideoPlayerDialog(
            videoUrl = proofUrl,
            title = "Video Bukti Pengerjaan",
            onDismiss = { showPlayer = false },
        )
    }

    if (showImagePreview && !isVideo && !proofUrl.isNullOrBlank()) {
        ImagePreviewDialog(
            imageUrl = proofUrl,
            title = "Foto Bukti Pengerjaan",
            onDismiss = { showImagePreview = false },
        )
    }

    Text("Bukti yang Anda kirim", fontWeight = FontWeight.Bold, fontSize = 16.sp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF23323A))
            .then(
                when {
                    isVideo && !proofUrl.isNullOrBlank() -> Modifier.clickable { showPlayer = true }
                    !isVideo && !proofUrl.isNullOrBlank() -> Modifier.clickable { showImagePreview = true }
                    else -> Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (proofUrl != null && !isVideo) {
            AsyncImage(
                model = rememberCachedImageModel(proofUrl),
                contentDescription = "Bukti yang dikirim",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp),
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
                    Spacer(Modifier.size(4.dp))
                    Text(
                        "Perbesar",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        } else if (isVideo) {
            proofVideoThumb?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Thumbnail video bukti",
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
                    contentDescription = "Putar video bukti",
                    tint = Color.White,
                    modifier = Modifier.size(56.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (!proofUrl.isNullOrBlank()) "Ketuk untuk putar video" else "Menyiapkan video...",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        DownloadIconButton(
            state = download,
            onDownload = onDownload,
            modifier = Modifier.align(Alignment.TopEnd),
            contentDescription = "Unduh bukti ke galeri",
        )
    }
    proof.keterangan?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = MutedText)
    }
}

@Composable
private fun ResponseCard(
    response: ChildResponse,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) Color(0xFFE8F1F2) else Color.White,
        ),
        border = if (selected) androidx.compose.foundation.BorderStroke(2.dp, BrandTeal) else null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(response.emoji, fontSize = 28.sp)
            Text(
                response.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) BrandTeal else MutedText,
            )
        }
    }
}

/**
 * Camera or gallery, asked once, with two equally weighted choices.
 *
 * Two full-width buttons rather than a bottom sheet: this audience is low-literacy, and a labelled
 * target with an icon is easier to hit and to understand than a sheet whose affordance has to be
 * learned. AlertDialog is also what the notification sweep confirmation already uses, so it is one
 * pattern in the app rather than two.
 */
@Composable
private fun ProofSourceDialog(
    onDismiss: () -> Unit,
    onCameraPhoto: () -> Unit,
    onCameraVideo: () -> Unit,
    onGallery: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kirim bukti dari mana?", fontWeight = FontWeight.Bold) },
        text = { Text("Ambil foto atau rekam video sekarang, atau pilih foto/video dari galeri HP Anda.") },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = onCameraPhoto, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.PhotoCamera, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Ambil Foto")
                }
                Button(onClick = onCameraVideo, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Videocam, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Rekam Video")
                }
                OutlinedButton(onClick = onGallery, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Pilih Foto / Video dari Galeri")
                }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Batal")
                }
            }
        },
    )
}

@Composable
private fun SubmitBar(
    alreadyDone: Boolean,
    cancelled: Boolean,
    isSubmitting: Boolean,
    uploadStage: String?,
    uploadProgress: Float?,
    onSubmit: () -> Unit,
) {
    Surface(shadowElevation = 8.dp, color = Color.White) {
        Box(Modifier.padding(16.dp)) {
            Button(
                onClick = onSubmit,
                enabled = !alreadyDone && !cancelled && !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                when {
                    isSubmitting -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        uploadStage?.let { stage ->
                            Spacer(Modifier.size(10.dp))
                            val pct = uploadProgress?.let { " ${(it * 100).toInt().coerceIn(0, 100)}%" }.orEmpty()
                            Text("$stage$pct", maxLines = 1)
                        }
                    }
                    cancelled -> Text("Dibatalkan")
                    alreadyDone -> Text("Sudah Selesai")
                    else -> Text("Kirim & Tandai Selesai")
                }
            }
        }
    }
}

private fun priorityLabel(db: String): String = when (db) {
    "high" -> "Tinggi"
    "low" -> "Rendah"
    else -> "Sedang"
}
