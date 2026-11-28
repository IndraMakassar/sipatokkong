package com.antoniusindra.sipatokkong.core.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.antoniusindra.sipatokkong.core.export.ExcelWorkbookWriter.Cell
import com.antoniusindra.sipatokkong.core.export.ExcelWorkbookWriter.Sheet
import com.antoniusindra.sipatokkong.data.model.Child
import com.antoniusindra.sipatokkong.data.model.ChildResponse
import com.antoniusindra.sipatokkong.data.model.ChildVolunteerPair
import com.antoniusindra.sipatokkong.data.model.Feedback
import com.antoniusindra.sipatokkong.data.model.Presensi
import com.antoniusindra.sipatokkong.data.model.Profile
import com.antoniusindra.sipatokkong.data.model.Task
import com.antoniusindra.sipatokkong.data.model.TaskPriority
import com.antoniusindra.sipatokkong.data.model.TaskSubmission
import com.antoniusindra.sipatokkong.data.model.WorkDuration
import com.antoniusindra.sipatokkong.data.repository.ChildRepository
import com.antoniusindra.sipatokkong.data.repository.FeedbackRepository
import com.antoniusindra.sipatokkong.data.repository.PresensiRepository
import com.antoniusindra.sipatokkong.data.repository.ProfileRepository
import com.antoniusindra.sipatokkong.data.repository.TaskRepository
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Builds and exports a 5-sheet `.xlsx` foundation report for Admins using existing RLS-authorized
 * repository reads (`public.is_admin()`).
 */
class AdminReportExporter(
    private val profileRepository: ProfileRepository,
    private val childRepository: ChildRepository,
    private val presensiRepository: PresensiRepository,
    private val taskRepository: TaskRepository,
    private val feedbackRepository: FeedbackRepository,
) {

    data class ExportResult(
        val cacheFile: File,
        val shareUri: Uri,
        val fileName: String,
    )

    private val idLocale = Locale.forLanguageTag("id-ID")
    private val displayDate = DateTimeFormatter.ofPattern("dd MMM yyyy", idLocale)

    /**
     * Fetches foundation data in parallel, filters activity tables (`presensi`, `tugas_penyelesaian`,
     * `feedback`) to `[from, to]` when provided, and writes a `.xlsx` file into `cacheDir/exports/`.
     */
    suspend fun generateWorkbook(
        context: Context,
        from: LocalDate?,
        to: LocalDate?,
    ): ExportResult = withContext(Dispatchers.IO) {
        val (parents, volunteers, children, pairs, visits, tasks, submissions, feedbacks) = coroutineScope {
            val parentsDef = async { profileRepository.profilesByRoleFull("orangtua") }
            val volunteersDef = async { profileRepository.profilesByRoleFull("relawan") }
            val childrenDef = async { childRepository.allChildren() }
            val pairsDef = async { childRepository.allChildVolunteerPairs() }
            val visitsDef = async {
                if (from != null && to != null) {
                    presensiRepository.listBetween(from, to)
                } else {
                    presensiRepository.listForCurrentVolunteer()
                }
            }
            val tasksDef = async { taskRepository.tasksForCurrentUser() }
            val submissionsDef = async { taskRepository.submissionsForCurrentVolunteer() }
            val feedbacksDef = async { feedbackRepository.list() }

             RawDataset(
                parents = parentsDef.await(),
                volunteers = volunteersDef.await(),
                children = childrenDef.await(),
                pairs = pairsDef.await(),
                visits = visitsDef.await(),
                tasks = tasksDef.await(),
                submissions = submissionsDef.await(),
                feedbacks = feedbacksDef.await(),
            )
        }

        val filteredVisits = visits.filter { v ->
            val d = v.parsedDate ?: return@filter (from == null && to == null)
            (from == null || !d.isBefore(from)) && (to == null || !d.isAfter(to))
        }
        val filteredSubmissions = submissions.filter { s ->
            val d = parseIsoDate(s.occurrenceDate) ?: return@filter (from == null && to == null)
            (from == null || !d.isBefore(from)) && (to == null || !d.isAfter(to))
        }
        val filteredFeedbacks = feedbacks.filter { f ->
            val d = parseIsoDate(f.createdAt?.take(10)) ?: return@filter (from == null && to == null)
            (from == null || !d.isBefore(from)) && (to == null || !d.isAfter(to))
        }

        val sheets = buildSheets(
            from = from,
            to = to,
            parents = parents,
            volunteers = volunteers,
            children = children,
            pairs = pairs,
            visits = filteredVisits,
            tasks = tasks,
            submissions = filteredSubmissions,
            feedbacks = filteredFeedbacks,
        )

        val rangeSlug = when {
            from != null && to != null -> "${from}_${to}"
            from != null -> "mulai_${from}"
            to != null -> "sampai_${to}"
            else -> "semua_periode_${LocalDate.now()}"
        }
        val fileName = "Sipatokkong_Laporan_$rangeSlug.xlsx"
        val exportDir = File(context.cacheDir, "exports").apply {
            if (!exists()) mkdirs()
            // Clean up older temporary exports so cache stays tiny
            listFiles()?.filter { it.isFile && it.name != fileName }?.forEach { it.delete() }
        }
        val outFile = File(exportDir, fileName)
        FileOutputStream(outFile).use { out ->
            ExcelWorkbookWriter.write(out, sheets)
        }

        val authority = "${context.packageName}.fileprovider"
        val shareUri = FileProvider.getUriForFile(context, authority, outFile)
        ExportResult(cacheFile = outFile, shareUri = shareUri, fileName = fileName)
    }

    /**
     * Copies an exported `.xlsx` file into the phone's public `Downloads` folder (`Download/`).
     */
    suspend fun saveToDownloads(context: Context, result: ExportResult): Uri = withContext(Dispatchers.IO) {
        val mime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, result.fileName)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values)
                ?: error("Gagal menyiapkan penyimpanan di folder Download.")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    result.cacheFile.inputStream().use { it.copyTo(out) }
                } ?: error("Gagal menulis file ke folder Download.")
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) },
                null,
                null,
            )
            uri
        } else {
            @Suppress("DEPRECATION")
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!dir.exists()) dir.mkdirs()
            val target = File(dir, result.fileName)
            result.cacheFile.copyTo(target, overwrite = true)
            Uri.fromFile(target)
        }
    }

    fun buildShareIntent(result: ExportResult): Intent {
        val mime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        return Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, result.shareUri)
            putExtra(Intent.EXTRA_SUBJECT, result.fileName.removeSuffix(".xlsx"))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    internal fun buildSheets(
        from: LocalDate?,
        to: LocalDate?,
        parents: List<Profile>,
        volunteers: List<Profile>,
        children: List<Child>,
        pairs: List<ChildVolunteerPair>,
        visits: List<Presensi>,
        tasks: List<Task>,
        submissions: List<TaskSubmission>,
        feedbacks: List<Feedback>,
    ): List<Sheet> {
        val parentById = parents.associateBy { it.id }
        val volunteerById = volunteers.associateBy { it.id }
        val childById = children.associateBy { it.id }
        val taskById = tasks.associateBy { it.id }
        val volunteersByChild: Map<String, List<String>> = pairs
            .groupBy({ it.anakId }, { it.relawanId })
            .mapValues { (_, rIds) ->
                rIds.mapNotNull { volunteerById[it]?.fullName }.sorted()
            }

        val periodLabel = when {
            from != null && to != null -> "${from.format(displayDate)} s/d ${to.format(displayDate)}"
            from != null -> "Mulai ${from.format(displayDate)}"
            to != null -> "Sampai ${to.format(displayDate)}"
            else -> "Semua Waktu"
        }

        // ---- Sheet 1: Ringkasan ----
        val activeChildren = children.count { it.isActive }
        val activeParents = parents.count { it.isActive }
        val activeVolunteers = volunteers.count { it.isActive }
        val activeTasks = tasks.count { it.cancelledAt == null && it.stoppedAt == null }
        val answeredFeedback = feedbacks.count { it.status == "answered" }
        val visitCountByChild = visits.groupingBy { it.anakId }.eachCount()
        val visitedActiveKids = children.count { it.isActive && (visitCountByChild[it.id] ?: 0) > 0 }
        val unvisitedActiveKids = activeChildren - visitedActiveKids

        val summarySheet = Sheet(
            name = "Ringkasan",
            headers = listOf("Indikator", "Nilai", "Keterangan"),
            rows = listOf(
                listOf(Cell.of("Periode Laporan", bold = true), Cell.of(periodLabel, bold = true), Cell.of("Tanggal cetak: ${LocalDate.now().format(displayDate)}")),
                listOf(Cell.of("Anak Binaan Aktif", bold = true), Cell.num(activeChildren), Cell.of("Total terdaftar: ${children.size} anak")),
                listOf(Cell.of("Akun Orang Tua Aktif", bold = true), Cell.num(activeParents), Cell.of("Total terdaftar: ${parents.size} akun")),
                listOf(Cell.of("Akun Relawan Aktif", bold = true), Cell.num(activeVolunteers), Cell.of("Total terdaftar: ${volunteers.size} akun")),
                listOf(Cell.of("Program & Tugas Aktif", bold = true), Cell.num(activeTasks), Cell.of("Total riwayat program/tugas: ${tasks.size}")),
                listOf(Cell.of("Kunjungan Relawan (Presensi)", bold = true), Cell.num(visits.size), Cell.of("Pada periode laporan ini")),
                listOf(
                    Cell.of("Cakupan Kunjungan Anak Aktif", bold = true),
                    Cell.of("$visitedActiveKids / $activeChildren", bold = true),
                    Cell.of(
                        if (unvisitedActiveKids == 0) "Semua anak aktif sudah dikunjungi"
                        else "$unvisitedActiveKids anak aktif belum dikunjungi pada periode ini"
                    ),
                ),
                listOf(Cell.of("Setoran Tugas Orang Tua", bold = true), Cell.num(submissions.size), Cell.of("Pada periode laporan ini")),
                listOf(Cell.of("Catatan Perkembangan Anak", bold = true), Cell.num(feedbacks.size), Cell.of("$answeredFeedback sudah ditanggapi relawan")),
            ),
        )

        // ---- Sheet 2: Data Anak & Akun ----
        val childrenRows = children.map { child ->
            val parent = parentById[child.orangtuaId]
            val assignedVols = volunteersByChild[child.id].orEmpty()
            val childVisitCount = visitCountByChild[child.id] ?: 0
            listOf(
                Cell.of(child.nama, bold = true),
                Cell.of(if (child.isActive) "Aktif" else "Nonaktif"),
                Cell.of(if (childVisitCount > 0) "${childVisitCount}x kunjungan" else "Belum dikunjungi"),
                Cell.of(formatDateStr(child.tanggalLahir)),
                Cell.of(child.catatanKondisi ?: "-"),
                Cell.of(parent?.fullName ?: "-"),
                Cell.of(parent?.familyStatus ?: "-"),
                Cell.of(parent?.phone ?: "-"),
                Cell.of(parent?.address ?: "-"),
                Cell.of(parent?.quotaNotes ?: "-"),
                Cell.of(if (assignedVols.isEmpty()) "Belum ditugaskan" else assignedVols.joinToString(", ")),
            )
        }
        val childrenSheet = Sheet(
            name = "Data Anak & Orang Tua",
            headers = listOf(
                "Nama Anak", "Status Anak", "Kunjungan Periode Ini", "Tanggal Lahir", "Catatan Kondisi",
                "Nama Orang Tua", "Hubungan Keluarga", "No. Telepon", "Alamat",
                "Catatan Kuota", "Relawan Pendamping",
            ),
            rows = childrenRows,
        )

        // ---- Sheet 3: Rekap & Detail Presensi Relawan ----
        val visitsByRelawan = visits.groupBy { it.relawanId }
        val visitRows = mutableListOf<List<Cell>>()
        // First list volunteer recap summary rows, then detailed visit rows if any
        volunteers.forEach { rel ->
            val relVisits = visitsByRelawan[rel.id].orEmpty()
            val distinctKids = relVisits.map { it.anakId }.distinct().size
            val latest = relVisits.mapNotNull { it.parsedDate }.maxOrNull()?.format(displayDate) ?: "-"
            visitRows.add(
                listOf(
                    Cell.of("REKAP RELAWAN", bold = true),
                    Cell.of(rel.fullName, bold = true),
                    Cell.of(if (rel.isActive) "Aktif (${rel.specialization ?: "Umum"})" else "Nonaktif"),
                    Cell.num(relVisits.size, bold = true),
                    Cell.of("$distinctKids anak dikunjungi • Terakhir: $latest"),
                    Cell.of(rel.phone ?: "-"),
                )
            )
        }
        visits.forEach { v ->
            val relName = volunteerById[v.relawanId]?.fullName ?: v.relawanId
            val kidName = childById[v.anakId]?.nama ?: v.anakId
            val gpsLink = if (v.latitude != null && v.longitude != null) {
                "https://maps.google.com/?q=${v.latitude},${v.longitude}"
            } else "-"
            visitRows.add(
                listOf(
                    Cell.of(formatDateStr(v.tanggal)),
                    Cell.of(relName),
                    Cell.of(kidName),
                    Cell.num(1),
                    Cell.of(v.catatan ?: "-"),
                    Cell.of(gpsLink),
                )
            )
        }
        val presensiSheet = Sheet(
            name = "Presensi Relawan",
            headers = listOf(
                "Tanggal / Tipe", "Nama Relawan", "Anak / Status", "Jumlah", "Catatan Kunjungan", "Lokasi / Kontak",
            ),
            rows = visitRows,
        )

        // ---- Sheet 4: Program & Setoran Tugas ----
        val submissionRows = submissions.map { sub ->
            val task = taskById[sub.tugasId]
            val kidName = sub.tugas?.anak?.nama ?: task?.let { childById[it.anakId]?.nama } ?: "-"
            val title = sub.tugas?.judul ?: task?.judul ?: "-"
            val relName = task?.let { volunteerById[it.relawanId]?.fullName } ?: "-"
            val respLabel = ChildResponse.entries.firstOrNull { it.dbValue == sub.kemandirian }?.label ?: (sub.kemandirian ?: "-")
            val durLabel = WorkDuration.entries.firstOrNull { it.dbValue == sub.durasi }?.label ?: (sub.durasi ?: "-")
            val prioLabel = task?.let { t -> TaskPriority.entries.firstOrNull { it.dbValue == t.priorityLevel }?.label } ?: "-"
            listOf(
                Cell.of(formatDateStr(sub.occurrenceDate)),
                Cell.of(kidName, bold = true),
                Cell.of(title),
                Cell.of(relName),
                Cell.of(prioLabel),
                Cell.of(respLabel),
                Cell.of(durLabel),
                Cell.of(sub.catatan ?: "-"),
                Cell.of(sub.feedbackRelawan ?: "Belum dievaluasi"),
            )
        }
        val taskSheet = Sheet(
            name = "Setoran Tugas",
            headers = listOf(
                "Tanggal Jadwal", "Nama Anak", "Judul Program / Tugas", "Relawan Pembuat",
                "Prioritas", "Kemandirian Anak", "Durasi Pengerjaan", "Catatan Orang Tua", "Evaluasi Relawan",
            ),
            rows = submissionRows,
        )

        // ---- Sheet 5: Catatan Perkembangan (Feedback) ----
        val feedbackRows = feedbacks.map { fb ->
            val kidName = childById[fb.anakId]?.nama ?: "-"
            val parentName = parentById[fb.orangtuaId]?.fullName ?: "-"
            val statusLabel = when (fb.status) {
                "answered" -> "Sudah Ditanggapi"
                "in_process" -> "Diproses"
                else -> "Menunggu Tanggapan"
            }
            listOf(
                Cell.of(formatDateStr(fb.createdAt?.take(10))),
                Cell.of(kidName, bold = true),
                Cell.of(parentName),
                Cell.of(fb.mood ?: fb.catatanPerilaku ?: "-"),
                Cell.of(fb.kendala ?: "-"),
                Cell.of(fb.isi),
                Cell.of(statusLabel),
            )
        }
        val feedbackSheet = Sheet(
            name = "Catatan Perkembangan",
            headers = listOf(
                "Tanggal", "Nama Anak", "Orang Tua", "Kondisi / Mood", "Kendala Terapi", "Isi Catatan", "Status",
            ),
            rows = feedbackRows,
        )

        return listOf(summarySheet, childrenSheet, presensiSheet, taskSheet, feedbackSheet)
    }

    private fun parseIsoDate(raw: String?): LocalDate? =
        raw?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private fun formatDateStr(raw: String?): String =
        parseIsoDate(raw)?.format(displayDate) ?: raw.orEmpty().ifBlank { "-" }

    private data class RawDataset(
        val parents: List<Profile>,
        val volunteers: List<Profile>,
        val children: List<Child>,
        val pairs: List<ChildVolunteerPair>,
        val visits: List<Presensi>,
        val tasks: List<Task>,
        val submissions: List<TaskSubmission>,
        val feedbacks: List<Feedback>,
    )
}
