package com.antoniusindra.sipatokkong.ui.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.antoniusindra.sipatokkong.ui.components.EmptyState
import com.antoniusindra.sipatokkong.ui.components.ErrorRetry
import com.antoniusindra.sipatokkong.ui.home.StatusChip
import com.antoniusindra.sipatokkong.ui.theme.AppBackground
import com.antoniusindra.sipatokkong.ui.theme.BrandTeal
import com.antoniusindra.sipatokkong.ui.theme.BrandTealDeep
import com.antoniusindra.sipatokkong.ui.theme.IconBoxBg
import com.antoniusindra.sipatokkong.ui.theme.MutedText
import com.antoniusindra.sipatokkong.ui.theme.ProgressGradBottom
import com.antoniusindra.sipatokkong.ui.theme.ProgressGradTop
import com.antoniusindra.sipatokkong.ui.theme.SipatokkongTheme
import com.antoniusindra.sipatokkong.ui.theme.StatusGreenBg
import com.antoniusindra.sipatokkong.ui.theme.StatusGreenText
import com.antoniusindra.sipatokkong.ui.theme.StatusOrangeBg
import com.antoniusindra.sipatokkong.ui.theme.StatusOrangeText
import com.antoniusindra.sipatokkong.ui.theme.StatusRedBg
import com.antoniusindra.sipatokkong.ui.theme.StatusRedText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ShortDate = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.forLanguageTag("id-ID"))

/**
 * Admin attendance recap with dual view mode:
 * - [AbsensiViewMode.PER_ANAK] (default): evaluates active-child visit coverage across teams.
 * - [AbsensiViewMode.PER_RELAWAN]: shows objective visit counts per individual volunteer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RekapAbsensiScreen(
    onBack: () -> Unit = {},
    onDetail: (String, LocalDate, LocalDate) -> Unit = { _, _, _ -> },
    onChildDetail: (String, LocalDate, LocalDate) -> Unit = { _, _, _ -> },
    useScaffold: Boolean = true,
    viewModel: RekapAbsensiViewModel = viewModel(factory = RekapAbsensiViewModel.Factory),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.refresh() }

    val content: @Composable (Modifier) -> Unit = { rootModifier ->
        RekapAbsensiBody(
            ui = ui,
            onSetRange = viewModel::setRange,
            onFromChange = viewModel::onFromChange,
            onToChange = viewModel::onToChange,
            onViewModeChange = viewModel::onViewModeChange,
            onQueryChange = viewModel::onQueryChange,
            onStatusFilterChange = viewModel::onStatusFilterChange,
            onFocusUnvisitedChildren = viewModel::focusUnvisitedChildren,
            onRetry = viewModel::refresh,
            onRelawanDetail = { id -> onDetail(id, ui.from, ui.to) },
            onAnakDetail = { id -> onChildDetail(id, ui.from, ui.to) },
            modifier = rootModifier,
        )
    }

    if (useScaffold) {
        Scaffold(
            containerColor = AppBackground,
            topBar = {
                TopAppBar(
                    title = { Text("Rekap Absensi", fontWeight = FontWeight.Bold) },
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
            },
        ) { innerPadding ->
            content(Modifier.padding(innerPadding))
        }
    } else {
        content(Modifier)
    }
}

@Composable
private fun RekapAbsensiBody(
    ui: RekapAbsensiUiState,
    onSetRange: (LocalDate, LocalDate) -> Unit,
    onFromChange: (LocalDate?) -> Unit,
    onToChange: (LocalDate?) -> Unit,
    onViewModeChange: (AbsensiViewMode) -> Unit,
    onQueryChange: (String) -> Unit,
    onStatusFilterChange: (AbsensiStatusFilter) -> Unit,
    onFocusUnvisitedChildren: () -> Unit,
    onRetry: () -> Unit,
    onRelawanDetail: (String) -> Unit,
    onAnakDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "filter_card") {
            AbsensiFilterCard(
                from = ui.from,
                to = ui.to,
                onSetRange = onSetRange,
                onFromChange = onFromChange,
                onToChange = onToChange,
            )
        }

        when {
            ui.isLoading -> item(key = "loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = BrandTeal)
                }
            }

            ui.error != null -> item(key = "error") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ErrorRetry(message = ui.error, onRetry = onRetry)
                }
            }

            ui.children.isEmpty() && ui.relawan.isEmpty() -> item(key = "empty_all") {
                EmptyState(
                    icon = Icons.Filled.EventAvailable,
                    title = "Belum ada data",
                    subtitle = "Tambahkan data anak binaan dan relawan terlebih dahulu untuk memantau absensi.",
                )
            }

            else -> {
                item(key = "summary_card") {
                    AbsensiSummaryCard(
                        ui = ui,
                        onFocusUnvisitedChildren = onFocusUnvisitedChildren,
                    )
                }

                item(key = "mode_and_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AbsensiViewModeToggle(
                            selectedMode = ui.viewMode,
                            anakCount = ui.children.size,
                            relawanCount = ui.relawan.size,
                            onSelect = onViewModeChange,
                        )

                        val searchHint = if (ui.viewMode == AbsensiViewMode.PER_ANAK) {
                            "Cari nama anak atau tim relawan..."
                        } else {
                            "Cari nama relawan..."
                        }
                        OutlinedTextField(
                            value = ui.query,
                            onValueChange = onQueryChange,
                            placeholder = { Text(searchHint, color = MutedText) },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null, tint = BrandTeal)
                            },
                            trailingIcon = {
                                if (ui.query.isNotEmpty()) {
                                    IconButton(onClick = { onQueryChange("") }) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Hapus pencarian",
                                            tint = MutedText,
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White,
                                focusedBorderColor = BrandTeal,
                                unfocusedBorderColor = Color(0xFFD5E1E4),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (ui.viewMode == AbsensiViewMode.PER_ANAK) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AbsensiStatusChipButton(
                                    label = "Semua (${ui.perAnak.size})",
                                    selected = ui.statusFilter == AbsensiStatusFilter.ALL,
                                    onClick = { onStatusFilterChange(AbsensiStatusFilter.ALL) },
                                    modifier = Modifier.weight(1f),
                                )
                                AbsensiStatusChipButton(
                                    label = "Sudah (${ui.anakDenganKunjunganCount})",
                                    selected = ui.statusFilter == AbsensiStatusFilter.VISITED,
                                    onClick = { onStatusFilterChange(AbsensiStatusFilter.VISITED) },
                                    modifier = Modifier.weight(1f),
                                )
                                AbsensiStatusChipButton(
                                    label = "Belum (${ui.unvisitedActiveChildrenCount})",
                                    selected = ui.statusFilter == AbsensiStatusFilter.NO_VISITS,
                                    onClick = { onStatusFilterChange(AbsensiStatusFilter.NO_VISITS) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AbsensiStatusChipButton(
                                    label = "Semua (${ui.perRelawan.size})",
                                    selected = ui.statusFilter == AbsensiStatusFilter.ALL,
                                    onClick = { onStatusFilterChange(AbsensiStatusFilter.ALL) },
                                    modifier = Modifier.weight(1f),
                                )
                                AbsensiStatusChipButton(
                                    label = "Ada (${ui.relawanSudahBerkunjung})",
                                    selected = ui.statusFilter == AbsensiStatusFilter.VISITED,
                                    onClick = { onStatusFilterChange(AbsensiStatusFilter.VISITED) },
                                    modifier = Modifier.weight(1f),
                                )
                                AbsensiStatusChipButton(
                                    label = "0x (${ui.relawanTanpaKunjungan})",
                                    selected = ui.statusFilter == AbsensiStatusFilter.NO_VISITS,
                                    onClick = { onStatusFilterChange(AbsensiStatusFilter.NO_VISITS) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                if (ui.viewMode == AbsensiViewMode.PER_ANAK) {
                    if (ui.children.isEmpty()) {
                        item(key = "empty_anak") {
                            EmptyState(
                                icon = Icons.Filled.ChildCare,
                                title = "Belum ada data anak",
                                subtitle = "Tambahkan data anak binaan terlebih dahulu di Beranda Admin.",
                            )
                        }
                    } else if (ui.visibleAnak.isEmpty()) {
                        item(key = "empty_filtered_anak") {
                            val subtitle = when {
                                ui.query.isNotBlank() ->
                                    "Tidak ada anak atau tim relawan bernama \"${ui.query.trim()}\" pada filter ini."
                                ui.statusFilter == AbsensiStatusFilter.NO_VISITS ->
                                    "Semua anak aktif sudah dikunjungi pada periode ini."
                                ui.statusFilter == AbsensiStatusFilter.VISITED ->
                                    "Belum ada anak yang dikunjungi pada periode ini."
                                else -> "Tidak ada data yang cocok."
                            }
                            EmptyState(
                                icon = Icons.Filled.Search,
                                title = "Tidak ada hasil",
                                subtitle = subtitle,
                            )
                        }
                    } else {
                        items(ui.visibleAnak, key = { "anak_${it.id}" }) { row ->
                            AnakRekapCard(
                                row = row,
                                onClick = { onAnakDetail(row.id) },
                            )
                        }
                    }
                } else {
                    if (ui.relawan.isEmpty()) {
                        item(key = "empty_relawan") {
                            EmptyState(
                                icon = Icons.Filled.Groups,
                                title = "Belum ada relawan",
                                subtitle = "Tambahkan akun relawan terlebih dahulu di Beranda Admin.",
                            )
                        }
                    } else if (ui.visibleRelawan.isEmpty()) {
                        item(key = "empty_filtered_relawan") {
                            val subtitle = when {
                                ui.query.isNotBlank() ->
                                    "Tidak ada relawan bernama \"${ui.query.trim()}\" pada filter ini."
                                ui.statusFilter == AbsensiStatusFilter.NO_VISITS ->
                                    "Semua relawan tercatat memiliki kunjungan pada periode ini."
                                ui.statusFilter == AbsensiStatusFilter.VISITED ->
                                    "Belum ada relawan yang mencatat kunjungan pada periode ini."
                                else -> "Tidak ada data yang cocok."
                            }
                            EmptyState(
                                icon = Icons.Filled.Search,
                                title = "Tidak ada hasil",
                                subtitle = subtitle,
                            )
                        }
                    } else {
                        items(ui.visibleRelawan, key = { "relawan_${it.id}" }) { row ->
                            RelawanRekapCard(
                                row = row,
                                onClick = { onRelawanDetail(row.id) },
                            )
                        }
                    }
                }

                item(key = "bottom_space") { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun AbsensiViewModeToggle(
    selectedMode: AbsensiViewMode,
    anakCount: Int,
    relawanCount: Int,
    onSelect: (AbsensiViewMode) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFD5E1E4)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ViewModeSegment(
                icon = Icons.Filled.ChildCare,
                label = "Per Anak ($anakCount)",
                selected = selectedMode == AbsensiViewMode.PER_ANAK,
                onClick = { onSelect(AbsensiViewMode.PER_ANAK) },
                modifier = Modifier.weight(1f),
            )
            ViewModeSegment(
                icon = Icons.Filled.Groups,
                label = "Per Relawan ($relawanCount)",
                selected = selectedMode == AbsensiViewMode.PER_RELAWAN,
                onClick = { onSelect(AbsensiViewMode.PER_RELAWAN) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ViewModeSegment(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) BrandTeal else Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) Color.White else MutedText,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.size(6.dp))
            Text(
                text = label,
                color = if (selected) Color.White else BrandTealDeep,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AbsensiFilterCard(
    from: LocalDate,
    to: LocalDate,
    onSetRange: (LocalDate, LocalDate) -> Unit,
    onFromChange: (LocalDate?) -> Unit,
    onToChange: (LocalDate?) -> Unit,
) {
    val today = remember { LocalDate.now() }
    val monthStart = remember(today) { today.withDayOfMonth(1) }
    val last30Start = remember(today) { today.minusDays(29) }
    val last3MonthsStart = remember(today) { today.minusMonths(2).withDayOfMonth(1) }

    val isThisMonth = from == monthStart && to == today
    val isLast30 = from == last30Start && to == today
    val isLast3Months = from == last3MonthsStart && to == today

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = BrandTeal,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    "Periode Kunjungan",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = BrandTealDeep,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PresetPill(
                    label = "Bulan Ini",
                    selected = isThisMonth,
                    onClick = { onSetRange(monthStart, today) },
                    modifier = Modifier.weight(1f),
                )
                PresetPill(
                    label = "30 Hari",
                    selected = isLast30,
                    onClick = { onSetRange(last30Start, today) },
                    modifier = Modifier.weight(1f),
                )
                PresetPill(
                    label = "3 Bulan",
                    selected = isLast3Months,
                    onClick = { onSetRange(last3MonthsStart, today) },
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AbsensiDatePill(
                    prefix = "Mulai",
                    date = from,
                    onPick = onFromChange,
                    modifier = Modifier.weight(1f),
                )
                AbsensiDatePill(
                    prefix = "Sampai",
                    date = to,
                    onPick = onToChange,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PresetPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) BrandTeal else Color(0xFFF3F7F8),
        border = BorderStroke(
            1.dp,
            if (selected) BrandTeal else Color(0xFFD5E1E4),
        ),
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else BrandTealDeep,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AbsensiDatePill(
    prefix: String,
    date: LocalDate,
    onPick: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPicker by remember { mutableStateOf(false) }

    Surface(
        onClick = { showPicker = true },
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF8FAFB),
        border = BorderStroke(1.dp, Color(0xFFD5E1E4)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = prefix,
                style = MaterialTheme.typography.labelSmall,
                color = MutedText,
            )
            Text(
                text = date.format(ShortDate),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = BrandTealDeep,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showPicker = false
                }) { Text("Pilih", color = BrandTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("Batal", color = MutedText) }
            },
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun AbsensiStatusChipButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) BrandTeal else Color.White,
        border = BorderStroke(
            1.dp,
            if (selected) BrandTeal else Color(0xFFD5E1E4),
        ),
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else MutedText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun AbsensiSummaryCard(
    ui: RekapAbsensiUiState,
    onFocusUnvisitedChildren: () -> Unit,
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
                    }
                }
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Cakupan Kunjungan Anak",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    "${ui.from.format(ShortDate)} — ${ui.to.format(ShortDate)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SummaryStatColumn(
                    value = ui.totalKunjungan.toString(),
                    label = "Total Kunjungan",
                )
                SummaryStatColumn(
                    value = "${ui.visitedActiveChildrenCount}/${ui.activeChildrenCount}",
                    label = "Anak Dikunjungi",
                )
                SummaryStatColumn(
                    value = ui.unvisitedActiveChildrenCount.toString(),
                    label = "Belum Dikunjungi",
                    onClick = if (ui.unvisitedActiveChildrenCount > 0) onFocusUnvisitedChildren else null,
                )
            }

            when {
                ui.activeChildrenCount == 0 -> Text(
                    "Belum ada data anak binaan aktif yang terdaftar.",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.90f),
                )

                ui.unvisitedActiveChildrenCount == 0 -> Text(
                    "✓ Semua ${ui.activeChildrenCount} anak aktif sudah dikunjungi pada periode ini.",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.92f),
                )

                else -> Text(
                    "⚠ ${ui.unvisitedActiveChildrenCount} anak aktif belum dikunjungi — ketuk untuk filter",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFFFE0B2),
                    modifier = Modifier.clickable(onClick = onFocusUnvisitedChildren),
                )
            }
        }
    }
}

@Composable
private fun SummaryStatColumn(
    value: String,
    label: String,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    ) {
        Text(value, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(
            label,
            color = Color.White.copy(alpha = 0.85f),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun AnakRekapCard(
    row: RekapAnak,
    onClick: () -> Unit = {},
) {
    val initial = row.nama.trim().firstOrNull()?.uppercaseChar()
    val (avatarBg, avatarFg) = when {
        !row.isActive -> Color(0xFFECEFF1) to MutedText
        row.jumlahKunjungan == 0 -> StatusOrangeBg to StatusOrangeText
        else -> IconBoxBg to BrandTeal
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(avatarBg, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (initial != null) {
                    Text(
                        text = initial.toString(),
                        color = avatarFg,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Icon(Icons.Filled.ChildCare, contentDescription = null, tint = avatarFg)
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = row.nama,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    when {
                        !row.isActive -> StatusChip(
                            label = "Nonaktif",
                            bg = StatusRedBg,
                            textColor = StatusRedText,
                        )
                        row.jumlahKunjungan == 0 -> StatusChip(
                            label = "Belum dikunjungi",
                            bg = StatusOrangeBg,
                            textColor = StatusOrangeText,
                        )
                        else -> StatusChip(
                            label = "${row.jumlahKunjungan}x",
                            bg = StatusGreenBg,
                            textColor = StatusGreenText,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        Icons.Filled.Groups,
                        contentDescription = null,
                        tint = MutedText,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (row.assignedVolunteers.isNotEmpty()) {
                            "Tim: ${row.assignedVolunteers.joinToString(", ")}"
                        } else {
                            "Belum ditugaskan relawan"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (row.assignedVolunteers.isNotEmpty()) MutedText else StatusOrangeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = if (row.kunjunganTerakhir != null) {
                        val byWho = row.relawanTerakhir?.let { " oleh $it" }.orEmpty()
                        "Terakhir ${row.kunjunganTerakhir.format(ShortDate)}$byWho"
                    } else {
                        "Belum ada kunjungan periode ini"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (row.kunjunganTerakhir != null) BrandTealDeep else MutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Lihat bukti kunjungan anak",
                tint = MutedText,
            )
        }
    }
}

@Composable
private fun RelawanRekapCard(
    row: RekapRelawan,
    onClick: () -> Unit = {},
) {
    val initial = row.nama.trim().firstOrNull()?.uppercaseChar()
    val (avatarBg, avatarFg) = if (!row.isActive) {
        Color(0xFFECEFF1) to MutedText
    } else {
        IconBoxBg to BrandTeal
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(avatarBg, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (initial != null) {
                    Text(
                        text = initial.toString(),
                        color = avatarFg,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = avatarFg)
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = row.nama,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    when {
                        !row.isActive -> StatusChip(
                            label = "Nonaktif",
                            bg = StatusRedBg,
                            textColor = StatusRedText,
                        )
                        row.jumlahKunjungan == 0 -> StatusChip(
                            label = "0x",
                            bg = Color(0xFFECEFF1),
                            textColor = MutedText,
                        )
                        else -> StatusChip(
                            label = "${row.jumlahKunjungan}x",
                            bg = StatusGreenBg,
                            textColor = StatusGreenText,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Filled.ChildCare,
                            contentDescription = null,
                            tint = MutedText,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            "${row.jumlahAnak} anak",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedText,
                        )
                    }

                    Text("•", color = MutedText, style = MaterialTheme.typography.bodySmall)

                    Text(
                        row.kunjunganTerakhir?.let { "Terakhir ${it.format(ShortDate)}" }
                            ?: "0 kunjungan periode ini",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Lihat detail kunjungan",
                tint = MutedText,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RekapAbsensiCardPreview() {
    SipatokkongTheme(dynamicColor = false) {
        Column(
            modifier = Modifier
                .background(AppBackground)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnakRekapCard(
                RekapAnak(
                    id = "a1",
                    nama = "Almair",
                    isActive = true,
                    assignedVolunteers = listOf("Kak Dewi", "Kak Anton"),
                    jumlahKunjungan = 2,
                    kunjunganTerakhir = LocalDate.of(2026, 11, 28),
                    relawanTerakhir = "Kak Dewi",
                )
            )
            RelawanRekapCard(
                RekapRelawan(
                    id = "1",
                    nama = "Kak Anton",
                    isActive = true,
                    jumlahKunjungan = 0,
                    jumlahAnak = 0,
                    kunjunganTerakhir = null,
                )
            )
        }
    }
}
