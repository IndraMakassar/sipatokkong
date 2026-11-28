package com.antoniusindra.sipatokkong

import com.antoniusindra.sipatokkong.data.model.Child
import com.antoniusindra.sipatokkong.data.model.ProfileOption
import com.antoniusindra.sipatokkong.ui.admin.CreateChildUiState
import com.antoniusindra.sipatokkong.ui.admin.ManageChildrenUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class ManageChildrenStateTest {

    private val andi = Child(id = "c1", nama = "Andi", orangtuaId = "p1")
    private val siti = Child(id = "c2", nama = "Siti", orangtuaId = "p2")

    private val baseState = ManageChildrenUiState(
        children = listOf(andi, siti),
        parentNames = mapOf("p1" to "Ibu Rina", "p2" to "Pak Budi"),
        volunteerNames = mapOf("r1" to "Kak Dewi", "r2" to "Kak Anton"),
        volunteerIdsByChild = mapOf(
            "c1" to listOf("r1", "r2"),
            "c2" to emptyList(),
        ),
        isLoading = false,
    )

    @Test
    fun `volunteerSummaryOf lists sorted assigned volunteers or unassigned fallback`() {
        assertEquals("Kak Anton, Kak Dewi", baseState.volunteerSummaryOf(andi))
        assertEquals("Belum ditugaskan", baseState.volunteerSummaryOf(siti))
    }

    @Test
    fun `query matches child name, parent name, and assigned volunteer name`() {
        assertEquals(listOf(andi), baseState.copy(query = "dewi").visibleChildren)
        assertEquals(listOf(siti), baseState.copy(query = "pak budi").visibleChildren)
        assertEquals(listOf(andi), baseState.copy(query = "andi").visibleChildren)
    }

    @Test
    fun `CreateChildUiState excludes already selected volunteers from assignable options`() {
        val state = CreateChildUiState(
            relawans = listOf(
                ProfileOption("r1", "Kak Dewi"),
                ProfileOption("r2", "Kak Anton"),
            ),
            selectedRelawanIds = listOf("r1"),
        )
        assertEquals(listOf("r2"), state.assignableRelawans.map { it.id })
        assertEquals("Kak Dewi", state.relawanNameOf("r1"))
    }
}
