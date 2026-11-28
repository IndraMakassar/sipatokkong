package com.antoniusindra.sipatokkong.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antoniusindra.sipatokkong.ui.theme.BrandTeal
import com.antoniusindra.sipatokkong.ui.theme.BrandTealDeep
import com.antoniusindra.sipatokkong.ui.theme.MutedText
import com.antoniusindra.sipatokkong.ui.theme.StatusRedBg
import com.antoniusindra.sipatokkong.ui.theme.StatusRedText
import com.antoniusindra.sipatokkong.ui.theme.StatusTealBg
import java.time.LocalDate

private enum class ExportPreset(val label: String) {
    THIS_MONTH("Bulan Ini"),
    THREE_MONTHS("3 Bulan"),
    ALL_TIME("Semua Waktu"),
    CUSTOM("Pilih Tanggal"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminExportDialog(
    initialFrom: LocalDate? = null,
    initialTo: LocalDate? = null,
    isExporting: Boolean,
    errorMessage: String?,
    onSaveDownloads: (LocalDate?, LocalDate?) -> Unit,
    onShare: (LocalDate?, LocalDate?) -> Unit,
    onDismiss: () -> Unit,
) {
    val today = remember { LocalDate.now() }
    var preset by remember {
        mutableStateOf(
            if (initialFrom != null || initialTo != null) ExportPreset.CUSTOM
            else ExportPreset.THIS_MONTH
        )
    }
    var customFrom by remember { mutableStateOf(initialFrom ?: today.withDayOfMonth(1)) }
    var customTo by remember { mutableStateOf(initialTo ?: today) }
    var validationError by remember { mutableStateOf<String?>(null) }

    fun resolvedRange(): Pair<LocalDate?, LocalDate?> = when (preset) {
        ExportPreset.THIS_MONTH -> today.withDayOfMonth(1) to today
        ExportPreset.THREE_MONTHS -> today.minusMonths(2).withDayOfMonth(1) to today
        ExportPreset.ALL_TIME -> null to null
        ExportPreset.CUSTOM -> customFrom to customTo
    }

    AlertDialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        title = {
            Text(
                "Ekspor Laporan Excel (.xlsx)",
                fontWeight = FontWeight.Bold,
                color = BrandTealDeep,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Menghasilkan 1 file Excel lengkap berisi 5 sheet: Ringkasan, Data Anak & Orang Tua, Presensi Relawan, Setoran Tugas, dan Catatan Perkembangan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                )

                Text(
                    "Pilih Periode Aktivitas",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExportPreset.entries.forEach { item ->
                        val selected = preset == item
                        FilterChip(
                            selected = selected,
                            onClick = {
                                preset = item
                                validationError = null
                            },
                            enabled = !isExporting,
                            label = { Text(item.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StatusTealBg,
                                selectedLabelColor = BrandTealDeep,
                            ),
                        )
                    }
                }

                if (preset == ExportPreset.CUSTOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            DateField(
                                date = customFrom,
                                onPick = { d ->
                                    if (d != null) customFrom = d
                                    validationError = null
                                },
                                label = "Dari",
                            )
                        }
                        Box(Modifier.weight(1f)) {
                            DateField(
                                date = customTo,
                                onPick = { d ->
                                    if (d != null) customTo = d
                                    validationError = null
                                },
                                label = "Sampai",
                            )
                        }
                    }
                }

                val err = validationError ?: errorMessage
                if (err != null) {
                    Surface(
                        color = StatusRedBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = err,
                            color = StatusRedText,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        val (f, t) = resolvedRange()
                        if (f != null && t != null && f.isAfter(t)) {
                            validationError = "Tanggal awal harus sebelum atau sama dengan tanggal akhir."
                            return@Button
                        }
                        onSaveDownloads(f, t)
                    },
                    enabled = !isExporting,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandTeal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Menyusun file Excel...")
                    } else {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Simpan ke Folder Download", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = {
                        val (f, t) = resolvedRange()
                        if (f != null && t != null && f.isAfter(t)) {
                            validationError = "Tanggal awal harus sebelum atau sama dengan tanggal akhir."
                            return@OutlinedButton
                        }
                        onShare(f, t)
                    },
                    enabled = !isExporting,
                    border = BorderStroke(1.dp, BrandTeal.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        Icons.Filled.Share,
                        contentDescription = null,
                        tint = BrandTeal,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Bagikan / Buka di Excel", color = BrandTeal, fontWeight = FontWeight.SemiBold)
                }

                TextButton(
                    onClick = onDismiss,
                    enabled = !isExporting,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("Tutup", color = MutedText)
                }
            }
        },
    )
}
