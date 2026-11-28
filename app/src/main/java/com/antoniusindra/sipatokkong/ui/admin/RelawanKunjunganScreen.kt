package com.antoniusindra.sipatokkong.ui.admin

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.antoniusindra.sipatokkong.core.media.MediaDownloadState
import com.antoniusindra.sipatokkong.core.media.rememberCachedImageModel
import com.antoniusindra.sipatokkong.data.model.Presensi
import com.antoniusindra.sipatokkong.ui.components.DownloadIconButton
import com.antoniusindra.sipatokkong.ui.components.EmptyState
import com.antoniusindra.sipatokkong.ui.components.ErrorRetry
import com.antoniusindra.sipatokkong.ui.components.ImagePreviewDialog
import com.antoniusindra.sipatokkong.ui.components.MediaDownloadHost
import com.antoniusindra.sipatokkong.ui.theme.AppBackground
import com.antoniusindra.sipatokkong.ui.theme.BrandTeal
import com.antoniusindra.sipatokkong.ui.theme.BrandTealDeep
import com.antoniusindra.sipatokkong.ui.theme.IconBoxBg
import com.antoniusindra.sipatokkong.ui.theme.MutedText
import com.antoniusindra.sipatokkong.ui.theme.StatusTealBg
import com.antoniusindra.sipatokkong.ui.theme.StatusTealText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ShortDate = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.forLanguageTag("id-ID"))
private val FullDayDate = DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy", Locale.forLanguageTag("id-ID"))

@Composable
fun RelawanKunjunganScreen(
    relawanId: String,
    from: LocalDate,
    to: LocalDate,
    onBack: () -> Unit,
    viewModel: RelawanKunjunganViewModel = viewModel(
        key = "relawan_kunjungan_${relawanId}_${from}_$to",
        factory = RelawanKunjunganViewModel.factory(relawanId, from, to),
    ),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val distinctChildren = ui.visits.map { it.anakId }.distinct().size
    KunjunganDetailScaffold(
        title = ui.relawanName?.let { "Bukti Absen: $it" } ?: "Detail Kunjungan Relawan",
        from = from,
        to = to,
        ui = ui,
        summaryText = "${ui.visits.size} kunjungan tercatat • $distinctChildren anak dikunjungi",
        emptySubtitle = "Relawan belum mencatat kunjungan pada rentang tanggal ini.",
        badgeLabelFor = { visit -> "Anak: ${ui.childNameOf(visit)}" },
        previewTitleFor = { visit -> "Bukti Kunjungan — ${ui.childNameOf(visit)}" },
        onBack = onBack,
        viewModel = viewModel,
    )
}

@Composable
fun AnakKunjunganScreen(
    anakId: String,
    from: LocalDate,
    to: LocalDate,
    onBack: () -> Unit,
    viewModel: RelawanKunjunganViewModel = viewModel(
        key = "anak_kunjungan_${anakId}_${from}_$to",
        factory = RelawanKunjunganViewModel.factoryForAnak(anakId, from, to),
    ),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val distinctRelawan = ui.visits.map { it.relawanId }.distinct().size
    val emptyTeamHint = if (ui.assignedVolunteers.isNotEmpty()) {
        "Belum ada kunjungan pada rentang tanggal ini.\nTim relawan pendamping: ${ui.assignedVolunteers.joinToString(", ")}."
    } else {
        "Belum ada kunjungan pada rentang tanggal ini (anak belum memiliki relawan pendamping)."
    }

    KunjunganDetailScaffold(
        title = ui.childName?.let { "Kunjungan: $it" } ?: "Detail Kunjungan Anak",
        from = from,
        to = to,
        ui = ui,
        summaryText = "${ui.visits.size} kunjungan tercatat • oleh $distinctRelawan relawan",
        emptySubtitle = emptyTeamHint,
        badgeLabelFor = { visit -> "Oleh: ${ui.relawanNameOf(visit)}" },
        previewTitleFor = { visit ->
            val childLabel = ui.childName ?: "Anak"
            "Bukti Kunjungan $childLabel — ${ui.relawanNameOf(visit)}"
        },
        onBack = onBack,
        viewModel = viewModel,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KunjunganDetailScaffold(
    title: String,
    from: LocalDate,
    to: LocalDate,
    ui: RelawanKunjunganUiState,
    summaryText: String,
    emptySubtitle: String,
    badgeLabelFor: (Presensi) -> String,
    previewTitleFor: (Presensi) -> String,
    onBack: () -> Unit,
    viewModel: RelawanKunjunganViewModel,
) {
    val downloadState by viewModel.download.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            title,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${from.format(ShortDate)} — ${to.format(ShortDate)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedText,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppBackground,
                    titleContentColor = BrandTeal,
                    navigationIconContentColor = BrandTeal,
                ),
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
        ) {
            when {
                ui.isLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator(color = BrandTeal)
                }

                ui.error != null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    ErrorRetry(message = ui.error, onRetry = viewModel::refresh)
                }

                ui.visits.isEmpty() -> EmptyState(
                    icon = Icons.Filled.EventAvailable,
                    title = "Belum ada kunjungan",
                    subtitle = emptySubtitle,
                )

                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 12.dp),
                    ) {
                        item(key = "visit_summary_strip") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(IconBoxBg, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Filled.EventAvailable,
                                            contentDescription = null,
                                            tint = BrandTeal,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Text(
                                        summaryText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BrandTealDeep,
                                    )
                                }
                            }
                        }

                        items(ui.visits, key = { it.id }) { visit ->
                            VisitDetailCard(
                                visit = visit,
                                badgeLabel = badgeLabelFor(visit),
                                previewTitle = previewTitleFor(visit),
                                photoUrl = ui.photoUrls[visit.id],
                                download = downloadState,
                                onDownload = { path ->
                                    viewModel.download.request(viewModel.photoRef(path))
                                },
                                onOpenMap = { lat, lon -> openMap(context, lat, lon) },
                            )
                        }
                    }
                }
            }
        }
    }

    MediaDownloadHost(
        state = downloadState,
        onConfirm = viewModel.download::confirm,
        onCancel = viewModel.download::cancel,
        onDismissMessage = viewModel.download::dismissMessage,
    )
}

@Composable
private fun VisitDetailCard(
    visit: Presensi,
    badgeLabel: String,
    previewTitle: String,
    photoUrl: String?,
    download: MediaDownloadState,
    onDownload: (String) -> Unit,
    onOpenMap: (Double, Double) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    visit.parsedDate?.format(FullDayDate) ?: visit.tanggal,
                    fontWeight = FontWeight.Bold,
                    color = BrandTeal,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = StatusTealBg,
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text(
                        badgeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = StatusTealText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            if (!visit.catatan.isNullOrBlank()) {
                Surface(
                    color = Color(0xFFF4F8F9),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        visit.catatan,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (!visit.fotoPath.isNullOrBlank()) {
                var showImagePreview by remember { mutableStateOf(false) }
                if (showImagePreview && photoUrl != null) {
                    ImagePreviewDialog(
                        imageUrl = photoUrl,
                        title = previewTitle,
                        onDismiss = { showImagePreview = false },
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF23323A))
                        .then(
                            if (photoUrl != null) Modifier.clickable { showImagePreview = true }
                            else Modifier
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (photoUrl != null) {
                        AsyncImage(
                            model = rememberCachedImageModel(photoUrl),
                            contentDescription = "Foto Bukti Kunjungan",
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
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                    }

                    DownloadIconButton(
                        state = download,
                        onDownload = { onDownload(visit.fotoPath) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(50)),
                        contentDescription = "Unduh foto bukti ke galeri",
                    )
                }
            }

            if (visit.latitude != null && visit.longitude != null) {
                Button(
                    onClick = { onOpenMap(visit.latitude, visit.longitude) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IconBoxBg,
                        contentColor = BrandTeal,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Lihat Lokasi di Peta", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun openMap(context: Context, latitude: Double, longitude: Double) {
    val geoUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude(Lokasi+Kunjungan)")
    val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
        setPackage("com.google.android.apps.maps")
    }
    val opened = runCatching { context.startActivity(mapsIntent) }.isSuccess
    if (!opened) {
        val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=$latitude,$longitude"))
        runCatching { context.startActivity(fallback) }.onFailure {
            Toast.makeText(context, "Tidak ada aplikasi peta yang tersedia.", Toast.LENGTH_SHORT).show()
        }
    }
}
