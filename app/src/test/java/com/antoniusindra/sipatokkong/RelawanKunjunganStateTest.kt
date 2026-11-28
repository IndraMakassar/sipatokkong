package com.antoniusindra.sipatokkong

import com.antoniusindra.sipatokkong.data.model.Presensi
import com.antoniusindra.sipatokkong.ui.admin.RelawanKunjunganUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RelawanKunjunganStateTest {

    @Test
    fun `initial state is loading with no visits`() {
        val ui = RelawanKunjunganUiState()
        assertEquals(true, ui.isLoading)
        assertEquals(emptyList<Presensi>(), ui.visits)
        assertNull(ui.error)
    }

    @Test
    fun `loaded state resolves child names and preserves coordinates`() {
        val visit = Presensi(
            id = "v1",
            anakId = "a1",
            relawanId = "r1",
            tanggal = "2026-11-25",
            fotoPath = "a1/2026/11/foto.jpg",
            latitude = -5.147665,
            longitude = 119.432731,
        )
        val ui = RelawanKunjunganUiState(
            relawanName = "Kak Dewi",
            visits = listOf(visit),
            childNames = mapOf("a1" to "Andi"),
            isLoading = false,
        )
        assertEquals(false, ui.isLoading)
        assertEquals("Andi", ui.childNameOf(visit))
        assertEquals(-5.147665, ui.visits.first().latitude)
    }

    @Test
    fun `child mode resolves visiting volunteer names for each visit`() {
        val visit = Presensi(
            id = "v2",
            anakId = "a1",
            relawanId = "r2",
            tanggal = "2026-11-28",
            fotoPath = "a1/2026/11/foto2.jpg",
        )
        val ui = RelawanKunjunganUiState(
            childName = "Almair",
            visits = listOf(visit),
            relawanNames = mapOf("r1" to "Kak Dewi", "r2" to "Kak Anton"),
            assignedVolunteers = listOf("Kak Anton", "Kak Dewi"),
            isLoading = false,
        )
        assertEquals("Kak Anton", ui.relawanNameOf(visit))
        assertEquals("Almair", ui.childNameOf(visit))
    }
}
