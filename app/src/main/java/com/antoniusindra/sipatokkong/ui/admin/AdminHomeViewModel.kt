package com.antoniusindra.sipatokkong.ui.admin

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.antoniusindra.sipatokkong.core.di.ServiceLocator
import com.antoniusindra.sipatokkong.core.export.AdminReportExporter
import com.antoniusindra.sipatokkong.core.net.Connectivity
import com.antoniusindra.sipatokkong.core.util.ErrorText
import com.antoniusindra.sipatokkong.data.repository.ChildRepository
import com.antoniusindra.sipatokkong.data.repository.PresensiRepository
import com.antoniusindra.sipatokkong.data.repository.ProfileRepository
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminHomeUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val activeChildren: Int = 0,
    val totalChildren: Int = 0,
    val activeParents: Int = 0,
    val totalParents: Int = 0,
    val activeVolunteers: Int = 0,
    val totalVolunteers: Int = 0,
    val visitsThisMonth: Int = 0,
    val unassignedChildren: Int = 0,
    val isExporting: Boolean = false,
    val exportError: String? = null,
    val exportToastMessage: String? = null,
)

class AdminHomeViewModel(
    private val profileRepository: ProfileRepository,
    private val childRepository: ChildRepository,
    private val presensiRepository: PresensiRepository,
    private val exporter: AdminReportExporter,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminHomeUiState())
    val uiState: StateFlow<AdminHomeUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val today = LocalDate.now()
                val monthStart = today.withDayOfMonth(1)
                val (parents, volunteers, children, pairs, visits) = coroutineScope {
                    val pDef = async { profileRepository.profilesByRoleFull("orangtua") }
                    val vDef = async { profileRepository.profilesByRoleFull("relawan") }
                    val cDef = async { childRepository.allChildren() }
                    val pairDef = async { childRepository.allChildVolunteerPairs() }
                    val visDef = async { presensiRepository.listBetween(monthStart, today) }
                    SummaryBundle(pDef.await(), vDef.await(), cDef.await(), pairDef.await(), visDef.await().size)
                }

                val assignedChildIds = pairs.map { it.anakId }.toSet()
                val activeKids = children.filter { it.isActive }
                val unassigned = activeKids.count { it.id !in assignedChildIds }

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        activeChildren = activeKids.size,
                        totalChildren = children.size,
                        activeParents = parents.count { p -> p.isActive },
                        totalParents = parents.size,
                        activeVolunteers = volunteers.count { v -> v.isActive },
                        totalVolunteers = volunteers.size,
                        visitsThisMonth = visits,
                        unassignedChildren = unassigned,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, error = ErrorText.of(e, "Gagal memuat ringkasan yayasan"))
                }
            }
        }
    }

    fun clearExportError() = _uiState.update { it.copy(exportError = null) }
    fun consumeExportToast() = _uiState.update { it.copy(exportToastMessage = null) }

    fun saveExcelToDownloads(
        from: LocalDate?,
        to: LocalDate?,
        onDone: () -> Unit = {},
    ) {
        if (_uiState.value.isExporting) return
        val context = ServiceLocator.appContext
        if (!Connectivity.isOnline(context)) {
            _uiState.update { it.copy(exportError = ErrorText.OFFLINE) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportError = null) }
            try {
                val generated = exporter.generateWorkbook(context, from, to)
                exporter.saveToDownloads(context, generated)
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportToastMessage = "Tersimpan di folder Download: ${generated.fileName}",
                    )
                }
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportError = ErrorText.of(e, "Gagal mengekspor laporan Excel"),
                    )
                }
            }
        }
    }

    fun shareExcel(
        from: LocalDate?,
        to: LocalDate?,
        onShareIntentReady: (Intent) -> Unit,
    ) {
        if (_uiState.value.isExporting) return
        val context = ServiceLocator.appContext
        if (!Connectivity.isOnline(context)) {
            _uiState.update { it.copy(exportError = ErrorText.OFFLINE) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportError = null) }
            try {
                val generated = exporter.generateWorkbook(context, from, to)
                val shareIntent = exporter.buildShareIntent(generated)
                _uiState.update { it.copy(isExporting = false) }
                onShareIntentReady(shareIntent)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportError = ErrorText.of(e, "Gagal menyiapkan laporan Excel"),
                    )
                }
            }
        }
    }

    private data class SummaryBundle(
        val parents: List<com.antoniusindra.sipatokkong.data.model.Profile>,
        val volunteers: List<com.antoniusindra.sipatokkong.data.model.Profile>,
        val children: List<com.antoniusindra.sipatokkong.data.model.Child>,
        val pairs: List<com.antoniusindra.sipatokkong.data.model.ChildVolunteerPair>,
        val visitCount: Int,
    )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AdminHomeViewModel(
                    profileRepository = ServiceLocator.profileRepository,
                    childRepository = ServiceLocator.childRepository,
                    presensiRepository = ServiceLocator.presensiRepository,
                    exporter = ServiceLocator.adminReportExporter,
                )
            }
        }
    }
}
