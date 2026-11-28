package com.antoniusindra.sipatokkong.ui.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.antoniusindra.sipatokkong.ui.components.EmptyState
import com.antoniusindra.sipatokkong.ui.components.ErrorRetry
import com.antoniusindra.sipatokkong.ui.theme.AppBackground
import com.antoniusindra.sipatokkong.ui.theme.BrandTeal
import com.antoniusindra.sipatokkong.ui.theme.BrandTealDeep
import com.antoniusindra.sipatokkong.ui.theme.MutedText
import com.antoniusindra.sipatokkong.ui.theme.StatusTealBg
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FilterChipDateFormat =
    DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.forLanguageTag("id-ID"))

private val SectionDayFormat =
    DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy", Locale.forLanguageTag("id-ID"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskHistoryRoute(
    onBack: () -> Unit,
    onOpenSubmission: (String) -> Unit,
    viewModel: TaskPagesViewModel = viewModel(factory = TaskPagesViewModel.factory()),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    val today = remember { LocalDate.now() }

    LaunchedEffect(Unit) { viewModel.refresh() }

    picking?.let { field ->
        val current = if (field == "from") ui.from else ui.to
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = current?.let {
                runCatching { LocalDate.parse(it) }.getOrNull()
                    ?.atStartOfDay(ZoneOffset.UTC)
                    ?.toInstant()
                    ?.toEpochMilli()
            }
        )
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    val selected = picker.selectedDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    viewModel.filter(
                        if (field == "from") selected else ui.from,
                        if (field == "to") selected else ui.to,
                    )
                    picking = null
                }) { Text("Terapkan", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { picking = null }) { Text("Batal") }
            },
        ) {
            DatePicker(picker)
        }
    }

    val groupedByDate = remember(ui.rows) {
        ui.rows.groupBy { it.occurrenceDate }.entries.toList()
    }

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            TopAppBar(
                title = { Text("Riwayat Tugas", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppBackground,
                    titleContentColor = BrandTeal,
                    navigationIconContentColor = BrandTeal,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                HistoryFilterCard(
                    from = ui.from,
                    to = ui.to,
                    onPickFrom = { picking = "from" },
                    onPickTo = { picking = "to" },
                    onResetAll = { viewModel.filter(null, null) },
                )
            }

            groupedByDate.forEach { (dateIso, dayRows) ->
                item(key = "header_$dateIso") {
                    Text(
                        text = formatHistoryHeaderDate(dateIso),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = BrandTealDeep,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                items(dayRows, key = { it.key }) { row ->
                    TaskCard(row.occurrence(true), today) {
                        onOpenSubmission(row.id)
                    }
                }
            }

            item {
                TaskPageFooter(
                    ui = ui,
                    retry = viewModel::retry,
                    more = viewModel::more,
                    empty = "Belum ada setoran dalam rentang ini.",
                )
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun HistoryFilterCard(
    from: String?,
    to: String?,
    onPickFrom: () -> Unit,
    onPickTo: () -> Unit,
    onResetAll: () -> Unit,
) {
    val isAll = from == null && to == null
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
            ) {
                Text(
                    text = "Filter Tanggal Tugas",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = BrandTealDeep,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    color = if (isAll) StatusTealBg else Color(0xFFF4F8F9),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isAll) BrandTeal else Color(0xFFCFD8DC),
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onResetAll),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!isAll) {
                            Icon(
                                Icons.Filled.RestartAlt,
                                contentDescription = null,
                                tint = BrandTeal,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = "Semua",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandTeal,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DateRangePill(
                    caption = "Mulai",
                    value = from?.let(::formatFilterDate) ?: "Dari awal",
                    isSelected = from != null,
                    onClick = onPickFrom,
                    modifier = Modifier.weight(1f),
                )
                DateRangePill(
                    caption = "Sampai",
                    value = to?.let(::formatFilterDate) ?: "Sampai terbaru",
                    isSelected = to != null,
                    onClick = onPickTo,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun DateRangePill(
    caption: String,
    value: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (isSelected) Color(0xFFEAF4F6) else Color(0xFFF7F9FA),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) BrandTeal else Color(0xFFCFD8DC),
        ),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.CalendarMonth,
                contentDescription = null,
                tint = BrandTeal,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedText,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) BrandTealDeep else Color.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun OldOverdueTasks(
    onOpenTask: (String, LocalDate) -> Unit,
    viewModel: TaskPagesViewModel = viewModel(key = "old-overdue", factory = TaskPagesViewModel.factory(true)),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    LaunchedEffect(Unit) { viewModel.refresh() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Tunggakan lebih lama",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        ui.rows.groupBy { it.occurrenceDate }.forEach { (dateIso, dayRows) ->
            Text(
                text = formatHistoryHeaderDate(dateIso),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = BrandTealDeep,
            )
            dayRows.forEach { row ->
                TaskCard(row.occurrence(false), today) {
                    onOpenTask(row.task.id, LocalDate.parse(row.occurrenceDate))
                }
            }
        }
        TaskPageFooter(
            ui = ui,
            retry = viewModel::retry,
            more = viewModel::more,
            empty = "Tidak ada tunggakan lebih dari 30 hari.",
        )
    }
}

@Composable
private fun TaskPageFooter(
    ui: TaskPageState,
    retry: () -> Unit,
    more: () -> Unit,
    empty: String,
) {
    when {
        ui.loading -> Box(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = BrandTeal)
        }

        ui.error != null -> ErrorRetry(ui.error, retry)

        ui.hasMore -> OutlinedButton(
            onClick = more,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BrandTeal.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 44.dp),
        ) {
            Text("Muat lebih banyak", color = BrandTeal, fontWeight = FontWeight.SemiBold)
        }

        ui.loaded && ui.rows.isEmpty() -> EmptyState(
            icon = Icons.Filled.History,
            title = "Belum ada riwayat",
            subtitle = empty,
        )
    }
}

private fun formatFilterDate(iso: String): String =
    runCatching { LocalDate.parse(iso).format(FilterChipDateFormat) }.getOrDefault(iso)

private fun formatHistoryHeaderDate(iso: String): String =
    runCatching { LocalDate.parse(iso).format(SectionDayFormat) }.getOrDefault(iso)
