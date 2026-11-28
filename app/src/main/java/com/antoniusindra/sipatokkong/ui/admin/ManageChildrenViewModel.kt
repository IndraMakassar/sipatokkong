package com.antoniusindra.sipatokkong.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.antoniusindra.sipatokkong.core.di.ServiceLocator
import com.antoniusindra.sipatokkong.core.util.ErrorText
import com.antoniusindra.sipatokkong.data.model.Child
import com.antoniusindra.sipatokkong.data.repository.ChildRepository
import com.antoniusindra.sipatokkong.data.repository.ProfileRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ManageChildrenUiState(
    val children: List<Child> = emptyList(),
    /** orangtua_id -> nama orang tua, for the subtitle on each row. */
    val parentNames: Map<String, String> = emptyMap(),
    /** relawan_id -> nama relawan, including deactivated profiles so historical links stay readable. */
    val volunteerNames: Map<String, String> = emptyMap(),
    /** anak_id -> list of assigned relawan_ids. */
    val volunteerIdsByChild: Map<String, List<String>> = emptyMap(),
    val query: String = "",
    val isLoading: Boolean = true,
    val error: String? = null,
) {
    val visibleChildren: List<Child>
        get() {
            val q = query.trim()
            if (q.isEmpty()) return children
            return children.filter { child ->
                child.nama.contains(q, ignoreCase = true) ||
                    parentNames[child.orangtuaId]?.contains(q, ignoreCase = true) == true ||
                    volunteerNamesOf(child).any { it.contains(q, ignoreCase = true) }
            }
        }

    fun parentNameOf(child: Child): String =
        parentNames[child.orangtuaId] ?: "Orang tua tidak dikenal"

    fun volunteerNamesOf(child: Child): List<String> =
        volunteerIdsByChild[child.id]
            .orEmpty()
            .mapNotNull { id -> volunteerNames[id]?.takeIf { it.isNotBlank() } }
            .sortedBy { it.lowercase() }

    fun volunteerSummaryOf(child: Child): String =
        volunteerNamesOf(child).joinToString(", ").ifBlank { "Belum ditugaskan" }
}

class ManageChildrenViewModel(
    private val childRepository: ChildRepository,
    private val profileRepository: ProfileRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ManageChildrenUiState())
    val uiState: StateFlow<ManageChildrenUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun onQueryChange(value: String) = _uiState.update { it.copy(query = value) }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatching {
                coroutineScope {
                    val childrenDef = async { childRepository.allChildren() }
                    val parentsDef = async { profileRepository.profilesByRoleFull("orangtua") }
                    val volunteersDef = async { profileRepository.profilesByRoleFull("relawan") }
                    val pairsDef = async { childRepository.allChildVolunteerPairs() }
                    LoadedData(
                        children = childrenDef.await(),
                        parents = parentsDef.await().associate { it.id to it.fullName },
                        volunteers = volunteersDef.await().associate { it.id to it.fullName },
                        byChild = pairsDef.await().groupBy({ it.anakId }, { it.relawanId }),
                    )
                }
            }.onSuccess { data ->
                _uiState.update {
                    it.copy(
                        children = data.children,
                        parentNames = data.parents,
                        volunteerNames = data.volunteers,
                        volunteerIdsByChild = data.byChild,
                        isLoading = false,
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(isLoading = false, error = ErrorText.of(e, "Gagal memuat data anak"))
                }
            }
        }
    }

    private data class LoadedData(
        val children: List<Child>,
        val parents: Map<String, String>,
        val volunteers: Map<String, String>,
        val byChild: Map<String, List<String>>,
    )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ManageChildrenViewModel(
                    childRepository = ServiceLocator.childRepository,
                    profileRepository = ServiceLocator.profileRepository,
                )
            }
        }
    }
}
