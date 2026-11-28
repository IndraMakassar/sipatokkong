package com.antoniusindra.sipatokkong

import com.antoniusindra.sipatokkong.data.model.ChildOption
import com.antoniusindra.sipatokkong.data.model.Task
import com.antoniusindra.sipatokkong.ui.volunteer.ProgramListUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgramListStateTest {

    private fun sampleTask(
        id: String,
        anakId: String,
        relawanId: String,
        recurrence: String = "once",
    ) = Task(
        id = id,
        anakId = anakId,
        relawanId = relawanId,
        judul = "Tugas $id",
        mediaKind = "image",
        mediaPath = "$anakId/demo.jpg",
        priorityLevel = "medium",
        status = "assigned",
        recurrence = recurrence,
    )

    @Test
    fun `filters programs by selected child and splits recurring from one-off`() {
        val t1 = sampleTask("1", anakId = "c1", relawanId = "r1", recurrence = "daily")
        val t2 = sampleTask("2", anakId = "c1", relawanId = "r2", recurrence = "once")
        val t3 = sampleTask("3", anakId = "c2", relawanId = "r1", recurrence = "once")

        val state = ProgramListUiState(
            programs = listOf(t1, t2, t3),
            children = listOf(ChildOption("c1", "Andi"), ChildOption("c2", "Budi")),
            childNames = mapOf("c1" to "Andi", "c2" to "Budi"),
            volunteerNames = mapOf("r1" to "Kak Dewi", "r2" to "Kak Anton"),
            currentVolunteerId = "r1",
            selectedAnakId = "c1",
            isLoading = false,
        )

        assertEquals(listOf(t1, t2), state.filteredPrograms)
        assertEquals(listOf(t1), state.recurringPrograms)
        assertEquals(listOf(t2), state.oneOffTasks)
    }

    @Test
    fun `isMine and authorLabelOf distinguish own tasks from co-volunteer tasks`() {
        val mine = sampleTask("1", anakId = "c1", relawanId = "r1")
        val peer = sampleTask("2", anakId = "c1", relawanId = "r2")

        val state = ProgramListUiState(
            programs = listOf(mine, peer),
            volunteerNames = mapOf("r1" to "Kak Dewi", "r2" to "Kak Anton"),
            currentVolunteerId = "r1",
            isLoading = false,
        )

        assertTrue(state.isMine(mine))
        assertFalse(state.isMine(peer))
        assertEquals("Oleh Anda", state.authorLabelOf(mine))
        assertEquals("Oleh Kak Anton", state.authorLabelOf(peer))
    }
}
