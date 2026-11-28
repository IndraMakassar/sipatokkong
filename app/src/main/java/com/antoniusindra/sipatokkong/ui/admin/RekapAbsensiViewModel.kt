package com.antoniusindra.sipatokkong.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.antoniusindra.sipatokkong.core.di.ServiceLocator
import com.antoniusindra.sipatokkong.core.util.ErrorText
import com.antoniusindra.sipatokkong.data.model.Child
import com.antoniusindra.sipatokkong.data.model.ChildVolunteerPair
import com.antoniusindra.sipatokkong.data.model.Presensi
import com.antoniusindra.sipatokkong.data.model.Profile
import com.antoniusindra.sipatokkong.data.model.UserRole
import com.antoniusindra.sipatokkong.data.repository.ChildRepository
import com.antoniusindra.sipatokkong.data.repository.PresensiRepository
import com.antoniusindra.sipatokkong.data.repository.ProfileRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class AbsensiViewMode {
    PER_ANAK,
    PER_RELAWAN,
}

enum class AbsensiStatusFilter {
    ALL,
    VISITED,
    NO_VISITS,
}

/** Active child that received zero home visits during the selected date range. */
data class UnvisitedChildInfo(
    val id: String,
    val nama: String,
    val assignedVolunteers: List<String>,
)

/** One child's visit coverage within the selected range (across all assigned volunteers). */
data class RekapAnak(
    val id: String,
    val nama: String,
    val isActive: Boolean,
    val assignedVolunteers: List<String>,
    val jumlahKunjungan: Int,
    val kunjunganTerakhir: LocalDate?,
    val relawanTerakhir: String?,
)

/** One volunteer's attendance within the selected range. */
data class RekapRelawan(
    val id: String,
    val nama: String,
    val isActive: Boolean,
    val jumlahKunjungan: Int,
    val jumlahAnak: Int,
    val kunjunganTerakhir: LocalDate?,
)

data class RekapAbsensiUiState(
    val visits: List<Presensi> = emptyList(),
    val relawan: List<Profile> = emptyList(),
    val children: List<Child> = emptyList(),
    val childVolunteerPairs: List<ChildVolunteerPair> = emptyList(),
    val from: LocalDate = LocalDate.now().withDayOfMonth(1),
    val to: LocalDate = LocalDate.now(),
    val viewMode: AbsensiViewMode = AbsensiViewMode.PER_ANAK,
    val query: String = "",
    val statusFilter: AbsensiStatusFilter = AbsensiStatusFilter.ALL,
    val isLoading: Boolean = true,
    val error: String? = null,
) {
    private val visitsInRange: List<Presensi>
        get() = visits.filter { visit ->
            val d = visit.parsedDate ?: return@filter false
            !d.isBefore(from) && !d.isAfter(to)
        }

    private val relawanNameById: Map<String, String>
        get() = relawan.associate { it.id to it.fullName }

    private val volunteerNamesByChild: Map<String, List<String>>
        get() {
            val nameMap = relawanNameById
            return childVolunteerPairs
                .groupBy({ it.anakId }, { it.relawanId })
                .mapValues { (_, rIds) ->
                    rIds.mapNotNull { nameMap[it] }.sorted()
                }
        }

    /**
     * Every child, with aggregated visits across their entire volunteer team for `[from, to]`.
     *
     * Active unvisited children sort to the top so the admin immediately sees who still needs a
     * visit, followed by visited active children (busiest first), then deactivated children.
     */
    val perAnak: List<RekapAnak>
        get() {
            val byAnak = visitsInRange.groupBy { it.anakId }
            val nameMap = relawanNameById
            val teamMap = volunteerNamesByChild

            return children.map { child ->
                val rows = byAnak[child.id].orEmpty()
                val latestRow = rows
                    .filter { it.parsedDate != null }
                    .maxByOrNull { it.parsedDate!! }
                RekapAnak(
                    id = child.id,
                    nama = child.nama,
                    isActive = child.isActive,
                    assignedVolunteers = teamMap[child.id].orEmpty(),
                    jumlahKunjungan = rows.size,
                    kunjunganTerakhir = latestRow?.parsedDate,
                    relawanTerakhir = latestRow?.let { nameMap[it.relawanId] },
                )
            }.sortedWith(
                compareByDescending<RekapAnak> { it.isActive }
                    .thenBy { if (it.isActive && it.jumlahKunjungan == 0) 0 else 1 }
                    .thenByDescending { it.jumlahKunjungan }
                    .thenBy { it.nama.lowercase() }
            )
        }

    /** Child search (matches child name or assigned volunteer name) + status filter. */
    val visibleAnak: List<RekapAnak>
        get() {
            val q = query.trim()
            return perAnak.filter { row ->
                val matchesStatus = when (statusFilter) {
                    AbsensiStatusFilter.ALL -> true
                    AbsensiStatusFilter.VISITED -> row.jumlahKunjungan > 0
                    AbsensiStatusFilter.NO_VISITS -> row.isActive && row.jumlahKunjungan == 0
                }
                val matchesQuery = q.isEmpty() ||
                    row.nama.contains(q, ignoreCase = true) ||
                    row.assignedVolunteers.any { it.contains(q, ignoreCase = true) }
                matchesStatus && matchesQuery
            }
        }

    /**
     * Every volunteer, with their counts for the range.
     *
     * Built from the volunteer list rather than from the presensi rows so volunteers with zero
     * logged visits remain visible in the recap.
     */
    val perRelawan: List<RekapRelawan>
        get() {
            val byRelawan = visitsInRange.groupBy { it.relawanId }

            return relawan.map { profile ->
                val rows = byRelawan[profile.id].orEmpty()
                RekapRelawan(
                    id = profile.id,
                    nama = profile.fullName,
                    isActive = profile.isActive,
                    jumlahKunjungan = rows.size,
                    jumlahAnak = rows.map { it.anakId }.distinct().size,
                    kunjunganTerakhir = rows.mapNotNull { it.parsedDate }.maxOrNull(),
                )
            }.sortedWith(
                compareByDescending<RekapRelawan> { it.jumlahKunjungan }
                    .thenByDescending { it.isActive }
                    .thenBy { it.nama.lowercase() }
            )
        }

    /** Name search + objective visit count filter. */
    val visibleRelawan: List<RekapRelawan>
        get() {
            val q = query.trim()
            return perRelawan.filter { row ->
                val matchesStatus = when (statusFilter) {
                    AbsensiStatusFilter.ALL -> true
                    AbsensiStatusFilter.VISITED -> row.jumlahKunjungan > 0
                    AbsensiStatusFilter.NO_VISITS -> row.jumlahKunjungan == 0
                }
                val matchesQuery = q.isEmpty() || row.nama.contains(q, ignoreCase = true)
                matchesStatus && matchesQuery
            }
        }

    val totalKunjungan: Int get() = perRelawan.sumOf { it.jumlahKunjungan }

    /** Distinct children visited (active or historical) across all volunteers in this date range. */
    val totalAnakDikunjungi: Int get() = visitsInRange.map { it.anakId }.distinct().size

    private val activeChildren: List<Child> get() = children.filter { it.isActive }

    val activeChildrenCount: Int get() = activeChildren.size

    /**
     * Active children visited at least once by ANY volunteer in their team during `[from, to]`.
     * When 2 volunteers share a child and only 1 conducts home visits, the child is fairly counted
     * as covered.
     */
    val visitedActiveChildrenCount: Int
        get() {
            val visitedIds = visitsInRange.mapTo(HashSet()) { it.anakId }
            return activeChildren.count { it.id in visitedIds }
        }

    /** Active children with zero visits from any volunteer in `[from, to]`, paired with their team. */
    val unvisitedActiveChildren: List<UnvisitedChildInfo>
        get() {
            val visitedIds = visitsInRange.mapTo(HashSet()) { it.anakId }
            val teamMap = volunteerNamesByChild
            return activeChildren
                .filter { it.id !in visitedIds }
                .sortedBy { it.nama.lowercase() }
                .map { child ->
                    UnvisitedChildInfo(
                        id = child.id,
                        nama = child.nama,
                        assignedVolunteers = teamMap[child.id].orEmpty(),
                    )
                }
        }

    val unvisitedActiveChildrenCount: Int get() = unvisitedActiveChildren.size

    /** Children (active or historical) that have >=1 visit in this range, for chip count in PER_ANAK. */
    val anakDenganKunjunganCount: Int get() = perAnak.count { it.jumlahKunjungan > 0 }

    /** Volunteers with zero logged visits in the range. */
    val relawanTanpaKunjungan: Int get() = perRelawan.count { it.jumlahKunjungan == 0 }

    /** Volunteers who logged at least one visit in this range. */
    val relawanSudahBerkunjung: Int get() = perRelawan.count { it.jumlahKunjungan > 0 }

    val isRangeValid: Boolean get() = !to.isBefore(from)
}

/**
 * Admin attendance recap over a date range, supporting both child-centric (`PER_ANAK`, default)
 * and volunteer-centric (`PER_RELAWAN`) views.
 */
class RekapAbsensiViewModel(
    private val presensiRepository: PresensiRepository,
    private val profileRepository: ProfileRepository,
    private val childRepository: ChildRepository = ServiceLocator.childRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RekapAbsensiUiState())
    val uiState: StateFlow<RekapAbsensiUiState> = _uiState.asStateFlow()

    fun onViewModeChange(mode: AbsensiViewMode) {
        if (_uiState.value.viewMode == mode) return
        _uiState.update {
            it.copy(
                viewMode = mode,
                statusFilter = AbsensiStatusFilter.ALL,
            )
        }
    }

    fun focusUnvisitedChildren() {
        _uiState.update {
            it.copy(
                viewMode = AbsensiViewMode.PER_ANAK,
                statusFilter = AbsensiStatusFilter.NO_VISITS,
                query = "",
            )
        }
    }

    fun onQueryChange(value: String) = _uiState.update { it.copy(query = value) }

    fun onStatusFilterChange(filter: AbsensiStatusFilter) =
        _uiState.update { it.copy(statusFilter = filter) }

    fun onFromChange(date: LocalDate?) {
        if (date == null) return
        _uiState.update { it.copy(from = date) }
        refresh()
    }

    fun onToChange(date: LocalDate?) {
        if (date == null) return
        _uiState.update { it.copy(to = date) }
        refresh()
    }

    fun setRange(from: LocalDate, to: LocalDate) {
        if (_uiState.value.from == from && _uiState.value.to == to) return
        _uiState.update { it.copy(from = from, to = to) }
        refresh()
    }

    private data class LoadedRecapData(
        val visits: List<Presensi>,
        val relawan: List<Profile>,
        val children: List<Child>,
        val pairs: List<ChildVolunteerPair>,
    )

    fun refresh() {
        val s = _uiState.value
        if (!s.isRangeValid) {
            _uiState.update {
                it.copy(isLoading = false, error = "Tanggal \"Sampai\" tidak boleh sebelum \"Dari\".")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatching {
                coroutineScope {
                    val visitsDef = async { presensiRepository.listBetween(s.from, s.to) }
                    val relawanDef = async { profileRepository.profilesByRoleFull(UserRole.RELAWAN.name.lowercase()) }
                    val childrenDef = async { childRepository.allChildren() }
                    val pairsDef = async { childRepository.allChildVolunteerPairs() }
                    LoadedRecapData(
                        visits = visitsDef.await(),
                        relawan = relawanDef.await(),
                        children = childrenDef.await(),
                        pairs = pairsDef.await(),
                    )
                }
            }.onSuccess { loaded ->
                _uiState.update {
                    it.copy(
                        visits = loaded.visits,
                        relawan = loaded.relawan,
                        children = loaded.children,
                        childVolunteerPairs = loaded.pairs,
                        isLoading = false,
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(isLoading = false, error = ErrorText.of(e, "Gagal memuat rekap absensi"))
                }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RekapAbsensiViewModel(
                    presensiRepository = ServiceLocator.presensiRepository,
                    profileRepository = ServiceLocator.profileRepository,
                    childRepository = ServiceLocator.childRepository,
                )
            }
        }
    }
}
