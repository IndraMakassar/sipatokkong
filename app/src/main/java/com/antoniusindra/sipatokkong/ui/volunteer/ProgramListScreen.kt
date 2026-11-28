package com.antoniusindra.sipatokkong.ui.volunteer

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.antoniusindra.sipatokkong.core.media.MediaDownloadState
import com.antoniusindra.sipatokkong.core.util.ShortDateId
import com.antoniusindra.sipatokkong.data.model.Task
import com.antoniusindra.sipatokkong.data.model.TaskPriority
import com.antoniusindra.sipatokkong.ui.components.ActionErrorBanner
import com.antoniusindra.sipatokkong.ui.components.EmptyState
import com.antoniusindra.sipatokkong.ui.components.ErrorRetry
import com.antoniusindra.sipatokkong.ui.components.MediaDownloadHost
import com.antoniusindra.sipatokkong.ui.components.RichTextDisplay
import com.antoniusindra.sipatokkong.ui.home.StatusChip
import com.antoniusindra.sipatokkong.ui.task.MediaHero
import com.antoniusindra.sipatokkong.ui.theme.AppBackground
import com.antoniusindra.sipatokkong.ui.theme.BrandTeal
import com.antoniusindra.sipatokkong.ui.theme.BrandTealDeep
import com.antoniusindra.sipatokkong.ui.theme.IconBoxBg
import com.antoniusindra.sipatokkong.ui.theme.MutedText
import com.antoniusindra.sipatokkong.ui.theme.StatusGreenBg
import com.antoniusindra.sipatokkong.ui.theme.StatusGreenText
import com.antoniusindra.sipatokkong.ui.theme.StatusOrangeBg
import com.antoniusindra.sipatokkong.ui.theme.StatusOrangeText
import com.antoniusindra.sipatokkong.ui.theme.StatusRedBg
import com.antoniusindra.sipatokkong.ui.theme.StatusRedText
import com.antoniusindra.sipatokkong.ui.theme.StatusTealBg
import com.antoniusindra.sipatokkong.ui.theme.StatusTealText
import java.time.LocalDate

private val ShortDate = ShortDateId

/**
 * Programs & homework tasks across the volunteer's assigned children, with demo media preview,
 * Media Dukung chips, child filtering, and author-scoped edit/stop/cancel actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgramListScreen(
    onBack: () -> Unit,
    onCreateProgram: () -> Unit,
    onEditProgram: (String) -> Unit = {},
    onCreateProgramForChild: ((String?) -> Unit)? = null,
    initialAnakId: String? = null,
    viewModel: ProgramListViewModel = viewModel(
        key = "program_list_${initialAnakId ?: "all"}",
        factory = ProgramListViewModel.factory(initialAnakId),
    ),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val downloadState by viewModel.download.state.collectAsStateWithLifecycle()
    var confirmCancel by remember { mutableStateOf<Task?>(null) }
    var confirmStop by remember { mutableStateOf<Task?>(null) }
    var nameTemplateFor by remember { mutableStateOf<Task?>(null) }
    var templateName by remember { mutableStateOf("") }

    val triggerCreate: () -> Unit = {
        if (onCreateProgramForChild != null) {
            onCreateProgramForChild(ui.selectedAnakId)
        } else {
            onCreateProgram()
        }
    }

    LaunchedEffect(Unit) { viewModel.refresh() }

    val context = LocalContext.current
    LaunchedEffect(ui.templateSavedName) {
        ui.templateSavedName?.let { name ->
            Toast.makeText(context, "Template \"$name\" tersimpan.", Toast.LENGTH_SHORT).show()
            viewModel.dismissTemplateSaved()
        }
    }

    confirmCancel?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmCancel = null },
            title = { Text("Batalkan tugas?") },
            text = { Text("Tugas ini tidak akan diminta lagi. Tugas yang sudah disetor tidak dapat dibatalkan.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.cancelTask(target)
                    confirmCancel = null
                }) { Text("Batalkan tugas") }
            },
            dismissButton = { TextButton(onClick = { confirmCancel = null }) { Text("Kembali") } },
        )
    }

    confirmStop?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmStop = null },
            title = { Text("Hentikan program?") },
            text = {
                Text(
                    "\"${target.judul}\" tidak akan muncul lagi untuk orang tua mulai hari ini. " +
                        "Riwayat pengerjaan yang sudah ada tetap tersimpan."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.stopProgram(target.id)
                    confirmStop = null
                }) { Text("Hentikan") }
            },
            dismissButton = {
                TextButton(onClick = { confirmStop = null }) { Text("Batal") }
            },
        )
    }

    nameTemplateFor?.let { target ->
        AlertDialog(
            onDismissRequest = { nameTemplateFor = null },
            title = { Text("Jadikan template") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Judul, instruksi, prioritas, media dukung, foto/video dan pola " +
                            "pengulangannya disimpan. Anak dan tanggalnya tidak — itu diisi ulang " +
                            "setiap kali template dipakai."
                    )
                    OutlinedTextField(
                        value = templateName,
                        onValueChange = { templateName = it.trimStart() },
                        label = { Text("Nama Template") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "Template dan foto/videonya bisa dilihat semua relawan.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedText,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveAsTemplate(target, templateName.ifBlank { target.judul })
                        nameTemplateFor = null
                        templateName = ""
                    },
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { nameTemplateFor = null; templateName = "" }) { Text("Batal") }
            },
        )
    }

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        ui.selectedChildName?.let { "Tugas: $it" } ?: "Program & Tugas Anak",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    IconButton(onClick = triggerCreate) {
                        Icon(Icons.Filled.Add, contentDescription = "Buat Program Ajar", tint = BrandTeal)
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
                .padding(horizontal = 20.dp)
        ) {
            ui.actionError?.let { message ->
                ActionErrorBanner(message = message, onDismiss = viewModel::dismissActionError)
                Spacer(Modifier.height(12.dp))
            }

            if (!ui.isLoading && ui.error == null && ui.children.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = ui.selectedAnakId == null,
                        onClick = { viewModel.onChildFilterSelected(null) },
                        label = { Text("Semua Anak") },
                    )
                    ui.children.forEach { child ->
                        FilterChip(
                            selected = ui.selectedAnakId == child.id,
                            onClick = { viewModel.onChildFilterSelected(child.id) },
                            label = { Text(child.nama) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            when {
                ui.isLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator()
                }

                ui.error != null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    ErrorRetry(message = ui.error!!, onRetry = viewModel::refresh)
                }

                ui.filteredPrograms.isEmpty() -> EmptyState(
                    icon = Icons.AutoMirrored.Filled.Assignment,
                    title = if (ui.selectedChildName != null) {
                        "Belum ada tugas untuk ${ui.selectedChildName}"
                    } else {
                        "Belum ada program ajar"
                    },
                    subtitle = if (ui.selectedChildName != null) {
                        "Tugas yang diberikan ke ${ui.selectedChildName} akan muncul di sini."
                    } else {
                        "Program ajar dan tugas yang diberikan untuk anak binaan Anda akan muncul di sini."
                    },
                    action = {
                        Button(
                            onClick = triggerCreate,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandTeal,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                ui.selectedChildName?.let { "Buat Tugas untuk $it" } ?: "Buat Program Ajar",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                )

                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item { Spacer(Modifier.height(4.dp)) }

                    if (ui.recurringPrograms.isNotEmpty()) {
                        item { GroupLabel("Program Berulang") }
                        items(ui.recurringPrograms, key = { it.id }) { task ->
                            ProgramCard(
                                task = task,
                                childName = ui.childNameOf(task),
                                authorLabel = ui.authorLabelOf(task),
                                isMine = ui.isMine(task),
                                demoUrl = ui.demoUrls[task.id],
                                download = downloadState,
                                onExpand = { viewModel.ensureDemoUrlLoaded(task) },
                                onDownloadDemo = { viewModel.download.request(viewModel.demoRef(task)) },
                                onEdit = { onEditProgram(task.id) },
                                onCancel = { confirmCancel = task },
                                replaced = ui.programs.any { it.previousVersionId == task.id },
                                today = ui.today,
                                isStopping = ui.stoppingId == task.id,
                                isSavingTemplate = ui.savingTemplateFor == task.id,
                                onStop = { confirmStop = task },
                                onSaveAsTemplate = {
                                    templateName = task.judul
                                    nameTemplateFor = task
                                },
                            )
                        }
                    }

                    if (ui.oneOffTasks.isNotEmpty()) {
                        item { GroupLabel("Tugas Sekali Jalan") }
                        items(ui.oneOffTasks, key = { it.id }) { task ->
                            ProgramCard(
                                task = task,
                                childName = ui.childNameOf(task),
                                authorLabel = ui.authorLabelOf(task),
                                isMine = ui.isMine(task),
                                demoUrl = ui.demoUrls[task.id],
                                download = downloadState,
                                onExpand = { viewModel.ensureDemoUrlLoaded(task) },
                                onDownloadDemo = { viewModel.download.request(viewModel.demoRef(task)) },
                                onEdit = { onEditProgram(task.id) },
                                onCancel = { confirmCancel = task },
                                replaced = ui.programs.any { it.previousVersionId == task.id },
                                today = ui.today,
                                isStopping = ui.stoppingId == task.id,
                                isSavingTemplate = ui.savingTemplateFor == task.id,
                                onStop = null,
                                onSaveAsTemplate = {
                                    templateName = task.judul
                                    nameTemplateFor = task
                                },
                            )
                        }
                    }

                    item { Spacer(Modifier.height(16.dp)) }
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
private fun GroupLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MutedText,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProgramCard(
    task: Task,
    childName: String,
    authorLabel: String?,
    isMine: Boolean,
    demoUrl: String?,
    download: MediaDownloadState,
    onExpand: () -> Unit,
    onDownloadDemo: () -> Unit,
    today: LocalDate,
    isStopping: Boolean,
    isSavingTemplate: Boolean,
    onStop: (() -> Unit)?,
    onSaveAsTemplate: () -> Unit,
    onEdit: () -> Unit,
    onCancel: () -> Unit,
    replaced: Boolean,
) {
    val rule = task.toRecurrenceRule()
    val finished = rule.isFinished(today)
    val inactive = task.isStopped || finished || task.cancelledAt != null || task.status == "done" || replaced
    var expanded by remember { mutableStateOf(false) }

    LaunchedEffect(expanded, task.id) {
        if (expanded) onExpand()
    }

    Card(
        onClick = { expanded = !expanded },
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (inactive) 0.6f else 1f),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = if (inactive) 0.dp else 2.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(48.dp).background(IconBoxBg, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Assignment,
                        contentDescription = null,
                        tint = BrandTeal,
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        task.judul,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "Anak: $childName",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                when {
                    task.cancelledAt != null -> StatusChip("Dibatalkan", StatusRedBg, StatusRedText)
                    replaced -> StatusChip("Versi sebelumnya", StatusRedBg, StatusRedText)
                    task.isStopped -> StatusChip("Dihentikan", StatusRedBg, StatusRedText)
                    finished || (!task.isRecurring && task.status == "done") -> StatusChip("Selesai", StatusTealBg, StatusTealText)
                    else -> StatusChip("Berjalan", StatusGreenBg, StatusGreenText)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                val metaText = listOfNotNull(
                    scheduleLine(task, rule.describe()),
                    authorLabel,
                ).joinToString(" • ")
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Tutup rincian" else "Lihat rincian",
                    tint = BrandTeal,
                    modifier = Modifier.size(20.dp),
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(color = Color(0xFFECEFF1))

                    PriorityBadge(priorityLevel = task.priorityLevel)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (task.mediaKind == "video") Icons.Filled.Videocam else Icons.Filled.Image,
                                contentDescription = null,
                                tint = BrandTeal,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Media Demonstrasi",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = BrandTealDeep,
                            )
                        }
                        MediaHero(
                            mediaUrl = demoUrl,
                            isVideo = task.mediaKind == "video",
                            download = download,
                            onDownload = onDownloadDemo,
                        )
                    }

                    val aids = task.alatBantuLabels
                    Surface(
                        color = Color(0xFFF4F8F9),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFFE0ECEE)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Category,
                                    contentDescription = null,
                                    tint = BrandTeal,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Media Dukung",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandTealDeep,
                                )
                            }
                            if (aids.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    aids.forEach { label ->
                                        Surface(
                                            color = Color.White,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, Color(0xFFCFD8DC)),
                                        ) {
                                            Text(
                                                label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = BrandTealDeep,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    "Tidak menggunakan media dukung khusus",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedText,
                                )
                            }
                        }
                    }

                    Surface(
                        color = Color(0xFFF4F8F9),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFFE0ECEE)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Notes,
                                    contentDescription = null,
                                    tint = BrandTeal,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Instruksi Tugas",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandTealDeep,
                                )
                            }
                            if (!task.instruksi.isNullOrBlank()) {
                                RichTextDisplay(
                                    task.instruksi,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            } else {
                                Text(
                                    "Belum ada instruksi tertulis.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedText,
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = Color(0xFFECEFF1))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onSaveAsTemplate,
                    enabled = !isSavingTemplate,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 36.dp).height(36.dp),
                ) {
                    if (isSavingTemplate) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = BrandTeal)
                    } else {
                        Icon(
                            Icons.Filled.ContentCopy,
                            contentDescription = null,
                            tint = BrandTeal,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "Template",
                            color = BrandTeal,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                if (isMine && !inactive) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = onEdit,
                            enabled = !isStopping,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BrandTeal.copy(alpha = 0.45f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 36.dp).height(36.dp),
                        ) {
                            Text(
                                "Edit",
                                color = BrandTeal,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }

                        if (!task.isRecurring) {
                            OutlinedButton(
                                onClick = onCancel,
                                enabled = !isStopping,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StatusRedText.copy(alpha = 0.45f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 36.dp).height(36.dp),
                            ) {
                                if (isStopping) {
                                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = StatusRedText)
                                } else {
                                    Text(
                                        "Batalkan",
                                        color = StatusRedText,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        } else if (onStop != null) {
                            OutlinedButton(
                                onClick = onStop,
                                enabled = !isStopping,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StatusRedText.copy(alpha = 0.45f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 36.dp).height(36.dp),
                            ) {
                                if (isStopping) {
                                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = StatusRedText)
                                } else {
                                    Text(
                                        "Hentikan",
                                        color = StatusRedText,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriorityBadge(priorityLevel: String) {
    val (bg, fg) = when (priorityLevel) {
        "high" -> StatusRedBg to StatusRedText
        "low" -> StatusTealBg to StatusTealText
        else -> StatusOrangeBg to StatusOrangeText
    }
    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Flag,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                "Prioritas ${priorityLabel(priorityLevel)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = fg,
            )
        }
    }
}

/** "Setiap Senin • mulai 01 Sep 2026 s/d 30 Nov 2026" */
private fun scheduleLine(task: Task, description: String): String = buildString {
    append(description)
    task.startsOn?.let { start ->
        runCatching { LocalDate.parse(start) }.getOrNull()?.let {
            append(" • mulai ${it.format(ShortDate)}")
        }
    }
    task.endsOn?.let { end ->
        runCatching { LocalDate.parse(end) }.getOrNull()?.let {
            append(" s/d ${it.format(ShortDate)}")
        }
    }
}

private fun priorityLabel(dbValue: String): String =
    TaskPriority.entries.firstOrNull { it.dbValue == dbValue }?.label ?: dbValue
