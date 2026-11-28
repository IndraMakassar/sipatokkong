package com.antoniusindra.sipatokkong

import com.antoniusindra.sipatokkong.core.export.AdminReportExporter
import com.antoniusindra.sipatokkong.core.export.ExcelWorkbookWriter
import com.antoniusindra.sipatokkong.core.export.ExcelWorkbookWriter.Cell
import com.antoniusindra.sipatokkong.core.export.ExcelWorkbookWriter.Sheet
import com.antoniusindra.sipatokkong.data.model.Child
import com.antoniusindra.sipatokkong.data.model.ChildVolunteerPair
import com.antoniusindra.sipatokkong.data.model.Feedback
import com.antoniusindra.sipatokkong.data.model.Presensi
import com.antoniusindra.sipatokkong.data.model.Profile
import com.antoniusindra.sipatokkong.data.model.Task
import com.antoniusindra.sipatokkong.data.model.TaskSubmission
import com.antoniusindra.sipatokkong.data.model.UserRole
import com.antoniusindra.sipatokkong.data.repository.ChildRepository
import com.antoniusindra.sipatokkong.data.repository.FeedbackRepository
import com.antoniusindra.sipatokkong.data.repository.PresensiRepository
import com.antoniusindra.sipatokkong.data.repository.ProfileRepository
import com.antoniusindra.sipatokkong.data.repository.TaskRepository
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExcelWorkbookWriterTest {

    @Test
    fun `writes valid OpenXML xlsx zip containing all sheets and escaped XML characters`() {
        val sheets = listOf(
            Sheet(
                name = "Ringkasan",
                headers = listOf("Indikator", "Jumlah"),
                rows = listOf(
                    listOf(Cell.of("Anak & Orang Tua <Aktif>", bold = true), Cell.num(12)),
                ),
            ),
            Sheet(
                name = "Data:Anak/Uji*",
                headers = listOf("Nama"),
                rows = listOf(
                    listOf(Cell.of("Almair \"A\"")),
                ),
            ),
        )

        val baos = ByteArrayOutputStream()
        ExcelWorkbookWriter.write(baos, sheets)
        val bytes = baos.toByteArray()
        assertTrue("Expected non-empty xlsx payload", bytes.size > 200)

        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                zis.closeEntry()
            }
        }

        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("_rels/.rels"))
        assertTrue(entries.containsKey("xl/workbook.xml"))
        assertTrue(entries.containsKey("xl/styles.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet1.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet2.xml"))

        val workbookXml = entries.getValue("xl/workbook.xml")
        assertTrue(workbookXml.contains("Ringkasan"))
        // Illegal characters (:, /, *) are stripped from Excel sheet tab names
        assertTrue(workbookXml.contains("Data Anak Uji"))

        val sheet1Xml = entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet1Xml.contains("Anak &amp; Orang Tua &lt;Aktif&gt;"))
        assertTrue(sheet1Xml.contains("<v>12</v>"))
    }

    @Test
    fun `columnRef converts zero-based indices past Z into AA AB properly`() {
        assertEquals("A", ExcelWorkbookWriter.columnRef(0))
        assertEquals("Z", ExcelWorkbookWriter.columnRef(25))
        assertEquals("AA", ExcelWorkbookWriter.columnRef(26))
        assertEquals("AB", ExcelWorkbookWriter.columnRef(27))
    }

    @Test
    fun `AdminReportExporter builds 5 structured foundation sheets`() {
        val dummyClient = createSupabaseClient("https://fixture.invalid", "anon") {
            install(Postgrest)
        }
        val exporter = AdminReportExporter(
            profileRepository = ProfileRepository(dummyClient),
            childRepository = ChildRepository(dummyClient),
            presensiRepository = PresensiRepository(dummyClient),
            taskRepository = TaskRepository(dummyClient),
            feedbackRepository = FeedbackRepository(dummyClient),
        )

        val sheets = exporter.buildSheets(
            from = LocalDate.of(2026, 11, 1),
            to = LocalDate.of(2026, 11, 30),
            parents = listOf(Profile("p1", UserRole.ORANGTUA, "Ibu Rina", phone = "08111")),
            volunteers = listOf(Profile("r1", UserRole.RELAWAN, "Kak Dewi", specialization = "Wicara")),
            children = listOf(Child("c1", "Almair", orangtuaId = "p1", catatanKondisi = "Fokus baik")),
            pairs = listOf(ChildVolunteerPair("c1", "r1")),
            visits = listOf(
                Presensi(
                    id = "v1",
                    anakId = "c1",
                    relawanId = "r1",
                    tanggal = "2026-11-25",
                    catatan = "Latihan lancar",
                    latitude = -5.147,
                    longitude = 119.432,
                )
            ),
            tasks = listOf(
                Task(
                    id = "t1",
                    anakId = "c1",
                    relawanId = "r1",
                    judul = "Latihan Vokal",
                    mediaKind = "image",
                    mediaPath = "c1/a.jpg",
                    priorityLevel = "high",
                    status = "done",
                )
            ),
            submissions = listOf(
                TaskSubmission(
                    id = "s1",
                    tugasId = "t1",
                    orangtuaId = "p1",
                    occurrenceDate = "2026-11-26",
                    kemandirian = "mandiri",
                    durasi = "5_15",
                    catatan = "Anak semangat",
                    feedbackRelawan = "Bagus sekali",
                )
            ),
            feedbacks = listOf(
                Feedback(
                    id = "f1",
                    anakId = "c1",
                    orangtuaId = "p1",
                    mood = "Senang",
                    isi = "Perkembangan pesat",
                    status = "answered",
                    createdAt = "2026-11-27T10:00:00Z",
                )
            ),
        )

        assertEquals(5, sheets.size)
        assertEquals(
            listOf(
                "Ringkasan",
                "Data Anak & Orang Tua",
                "Presensi Relawan",
                "Setoran Tugas",
                "Catatan Perkembangan",
            ),
            sheets.map { it.name },
        )
    }
}
