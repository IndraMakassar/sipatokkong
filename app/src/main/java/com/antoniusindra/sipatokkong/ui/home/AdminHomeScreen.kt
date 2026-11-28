package com.antoniusindra.sipatokkong.ui.home

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.antoniusindra.sipatokkong.data.model.Profile
import com.antoniusindra.sipatokkong.ui.admin.AdminExportDialog
import com.antoniusindra.sipatokkong.ui.admin.AdminHomeUiState
import com.antoniusindra.sipatokkong.ui.admin.AdminHomeViewModel
import com.antoniusindra.sipatokkong.ui.admin.RekapAbsensiScreen
import com.antoniusindra.sipatokkong.ui.theme.AppBackground
import com.antoniusindra.sipatokkong.ui.theme.BrandTeal
import com.antoniusindra.sipatokkong.ui.theme.BrandTealDeep
import com.antoniusindra.sipatokkong.ui.theme.IconBoxBg
import com.antoniusindra.sipatokkong.ui.theme.MutedText
import com.antoniusindra.sipatokkong.ui.theme.ProgressGradBottom
import com.antoniusindra.sipatokkong.ui.theme.ProgressGradTop
import com.antoniusindra.sipatokkong.ui.theme.StatusOrangeBg
import com.antoniusindra.sipatokkong.ui.theme.StatusOrangeText
import com.antoniusindra.sipatokkong.ui.theme.StatusTealBg
import com.antoniusindra.sipatokkong.ui.theme.StatusTealText
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminHomeScreen(
    profile: Profile,
    onCreateOrangtua: () -> Unit,
    onCreateRelawan: () -> Unit,
    onCreateAnak: () -> Unit,
    onManageOrangtua: () -> Unit,
    onManageRelawan: () -> Unit,
    onManageAnak: () -> Unit,
    onOpenRelawanKunjungan: (String, LocalDate, LocalDate) -> Unit = { _, _, _ -> },
    onOpenAnakKunjungan: (String, LocalDate, LocalDate) -> Unit = { _, _, _ -> },
    onLogout: () -> Unit,
    viewModel: AdminHomeViewModel = viewModel(factory = AdminHomeViewModel.Factory),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showExportDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.refresh() }

    LaunchedEffect(ui.exportToastMessage) {
        ui.exportToastMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            viewModel.consumeExportToast()
        }
    }

    if (showExportDialog) {
        AdminExportDialog(
            isExporting = ui.isExporting,
            errorMessage = ui.exportError,
            onSaveDownloads = { from, to ->
                viewModel.saveExcelToDownloads(from, to) {
                    showExportDialog = false
                }
            },
            onShare = { from, to ->
                viewModel.shareExcel(from, to) { shareIntent ->
                    showExportDialog = false
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Bagikan / Buka Laporan Excel"))
                    }.onFailure {
                        Toast.makeText(context, "Tidak ada aplikasi pembuka file Excel.", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = {
                viewModel.clearExportError()
                showExportDialog = false
            },
        )
    }

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (selectedTab) {
                            0 -> "Sipatokkong Admin"
                            1 -> "Rekap Absensi"
                            else -> "Profil Saya"
                        },
                        fontWeight = FontWeight.Bold,
                        color = if (selectedTab == 0) BrandTeal else Color.Black,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppBackground,
                ),
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                AdminNavItem(selectedTab == 0, Icons.Filled.Home, "Beranda") { selectedTab = 0 }
                AdminNavItem(selectedTab == 1, Icons.Filled.EventAvailable, "Absensi") { selectedTab = 1 }
                AdminNavItem(selectedTab == 2, Icons.Filled.Person, "Profil") { selectedTab = 2 }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (selectedTab) {
                0 -> AdminBerandaContent(
                    profile = profile,
                    ui = ui,
                    onRetry = viewModel::refresh,
                    onCreateOrangtua = onCreateOrangtua,
                    onCreateRelawan = onCreateRelawan,
                    onCreateAnak = onCreateAnak,
                    onManageOrangtua = onManageOrangtua,
                    onManageRelawan = onManageRelawan,
                    onManageAnak = onManageAnak,
                    onOpenAbsensiTab = { selectedTab = 1 },
                    onOpenExportDialog = { showExportDialog = true },
                )

                1 -> RekapAbsensiScreen(
                    useScaffold = false,
                    onDetail = onOpenRelawanKunjungan,
                    onChildDetail = onOpenAnakKunjungan,
                )

                else -> ProfileScreen(
                    profile = profile,
                    onLogout = onLogout,
                    roleLabel = "Administrator Yayasan",
                    showFamilyStatus = false,
                )
            }
        }
    }
}

@Composable
private fun AdminBerandaContent(
    profile: Profile,
    ui: AdminHomeUiState,
    onRetry: () -> Unit,
    onCreateOrangtua: () -> Unit,
    onCreateRelawan: () -> Unit,
    onCreateAnak: () -> Unit,
    onManageOrangtua: () -> Unit,
    onManageRelawan: () -> Unit,
    onManageAnak: () -> Unit,
    onOpenAbsensiTab: () -> Unit,
    onOpenExportDialog: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text("Panel Yayasan,", style = MaterialTheme.typography.bodyMedium, color = MutedText)
                Text(
                    "Halo, ${profile.fullName}!",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(12.dp))

            Surface(
                onClick = onOpenExportDialog,
                shape = RoundedCornerShape(14.dp),
                color = IconBoxBg,
                border = BorderStroke(1.dp, BrandTeal.copy(alpha = 0.40f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Filled.Download,
                        contentDescription = null,
                        tint = BrandTeal,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        "Ekspor",
                        color = BrandTeal,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        AdminSummaryCard(
            ui = ui,
            onRetry = onRetry,
            onClickUnassigned = onManageAnak,
            onClickVisits = onOpenAbsensiTab,
        )

        // ---- Tambah Cepat (3 ubin sejajar minimalis) ----
        AdminSectionTitle("Tambah Data Baru")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AdminQuickAddTile(
                icon = Icons.Filled.PersonAdd,
                label = "+ Orang Tua",
                onClick = onCreateOrangtua,
                modifier = Modifier.weight(1f),
            )
            AdminQuickAddTile(
                icon = Icons.Filled.GroupAdd,
                label = "+ Relawan",
                onClick = onCreateRelawan,
                modifier = Modifier.weight(1f),
            )
            AdminQuickAddTile(
                icon = Icons.Filled.ChildCare,
                label = "+ Anak",
                onClick = onCreateAnak,
                modifier = Modifier.weight(1f),
            )
        }

        // ---- Kelola Data ----
        AdminSectionTitle("Kelola Data Yayasan")
        AdminMenuRowCard(
            title = "Kelola Data Anak",
            description = "Ubah data anak, pindahkan orang tua & atur relawan pendamping.",
            icon = Icons.Filled.ChildCare,
            badgeText = if (!ui.isLoading) "${ui.totalChildren} anak" else null,
            warningBadge = ui.unassignedChildren > 0,
            onClick = onManageAnak,
        )
        AdminMenuRowCard(
            title = "Kelola Akun Orang Tua",
            description = "Lihat, perbarui data, nonaktifkan, atau reset password orang tua.",
            icon = Icons.Filled.ManageAccounts,
            badgeText = if (!ui.isLoading) "${ui.totalParents} akun" else null,
            onClick = onManageOrangtua,
        )
        AdminMenuRowCard(
            title = "Kelola Akun Relawan",
            description = "Lihat, ubah spesialisasi, nonaktifkan, atau reset password relawan.",
            icon = Icons.Filled.Groups,
            badgeText = if (!ui.isLoading) "${ui.totalVolunteers} akun" else null,
            onClick = onManageRelawan,
        )
    }
}

@Composable
private fun RowScope.AdminNavItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, contentDescription = label) },
        label = { Text(label) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = BrandTeal,
            selectedTextColor = BrandTeal,
            indicatorColor = IconBoxBg,
            unselectedIconColor = MutedText,
            unselectedTextColor = MutedText,
        ),
    )
}

@Composable
private fun AdminSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = BrandTealDeep,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun AdminSummaryCard(
    ui: AdminHomeUiState,
    onRetry: () -> Unit,
    onClickUnassigned: () -> Unit,
    onClickVisits: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val gradient = Brush.linearGradient(listOf(ProgressGradTop, ProgressGradBottom))
                    onDrawBehind {
                        drawRect(gradient)
                        drawCircle(
                            color = Color.White.copy(alpha = 0.10f),
                            radius = size.minDimension * 0.55f,
                            center = Offset(size.width * 0.92f, -size.height * 0.15f),
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.06f),
                            radius = size.minDimension * 0.40f,
                            center = Offset(size.width * 0.12f, size.height * 1.15f),
                        )
                    }
                }
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Ringkasan Aktif Yayasan",
                color = Color.White.copy(alpha = 0.88f),
                style = MaterialTheme.typography.bodyMedium,
            )

            when {
                ui.isLoading -> CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(24.dp),
                )

                ui.error != null -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Gagal memuat ringkasan.",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = BrandTeal,
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("Muat Ulang", fontWeight = FontWeight.Bold) }
                }

                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        AdminMetricItem(value = ui.activeChildren.toString(), label = "Anak Aktif")
                        AdminMetricItem(value = ui.activeParents.toString(), label = "Orang Tua")
                        AdminMetricItem(value = ui.activeVolunteers.toString(), label = "Relawan")
                        AdminMetricItem(
                            value = ui.visitsThisMonth.toString(),
                            label = "Kunjungan",
                            onClick = onClickVisits,
                        )
                    }
                    if (ui.unassignedChildren > 0) {
                        Text(
                            "⚠ ${ui.unassignedChildren} anak aktif belum memiliki relawan pendamping — ketuk untuk atur",
                            color = Color(0xFFFFE0B2),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable(onClick = onClickUnassigned),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminMetricItem(
    value: String,
    label: String,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    ) {
        Text(value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(
            label,
            color = Color.White.copy(alpha = 0.85f),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun AdminQuickAddTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(IconBoxBg, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = BrandTeal, modifier = Modifier.size(20.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = BrandTealDeep,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AdminMenuRowCard(
    title: String,
    description: String,
    icon: ImageVector,
    badgeText: String? = null,
    highlight: Boolean = false,
    warningBadge: Boolean = false,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) Color(0xFFF1F8F9) else Color.White,
        ),
        border = if (highlight) BorderStroke(1.dp, BrandTeal.copy(alpha = 0.45f)) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(
                        if (highlight) BrandTeal else IconBoxBg,
                        RoundedCornerShape(13.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlight) Color.White else BrandTeal,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (badgeText != null) {
                        StatusChip(
                            label = badgeText,
                            bg = if (warningBadge) StatusOrangeBg else StatusTealBg,
                            textColor = if (warningBadge) StatusOrangeText else StatusTealText,
                        )
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MutedText,
            )
        }
    }
}
