package com.antoniusindra.sipatokkong.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.antoniusindra.sipatokkong.core.di.ServiceLocator
import com.antoniusindra.sipatokkong.core.media.MediaBucket
import com.antoniusindra.sipatokkong.core.media.MediaDownloadHandler
import com.antoniusindra.sipatokkong.core.media.MediaRef
import com.antoniusindra.sipatokkong.core.util.ErrorText
import com.antoniusindra.sipatokkong.data.model.Presensi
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

data class RelawanKunjunganUiState(
    val relawanName: String? = null,
    val childName: String? = null,
    val visits: List<Presensi> = emptyList(),
    val childNames: Map<String, String> = emptyMap(),
    val relawanNames: Map<String, String> = emptyMap(),
    val assignedVolunteers: List<String> = emptyList(),
    val photoUrls: Map<String, String> = emptyMap(),
    val isLoading: Boolean = true,
    val error: String? = null,
) {
    fun childNameOf(visit: Presensi): String =
        childNames[visit.anakId] ?: childName ?: "Anak binaan"

    fun relawanNameOf(visit: Presensi): String =
        relawanNames[visit.relawanId] ?: relawanName ?: "Relawan"
}

class RelawanKunjunganViewModel(
    private val relawanId: String?,
    private val anakId: String?,
    private val from: LocalDate,
    private val to: LocalDate,
    private val presensiRepository: PresensiRepository,
    private val childRepository: ChildRepository,
    private val profileRepository: ProfileRepository,
) : ViewModel() {

    constructor(
        relawanId: String,
        from: LocalDate,
        to: LocalDate,
        presensiRepository: PresensiRepository,
        childRepository: ChildRepository,
        profileRepository: ProfileRepository,
    ) : this(
        relawanId = relawanId,
        anakId = null,
        from = from,
        to = to,
        presensiRepository = presensiRepository,
        childRepository = childRepository,
        profileRepository = profileRepository,
    )

    private val _uiState = MutableStateFlow(RelawanKunjunganUiState())
    val uiState: StateFlow<RelawanKunjunganUiState> = _uiState.asStateFlow()

    val download = MediaDownloadHandler(viewModelScope)

    init {
        refresh()
    }

    private data class ChildModePayload(
        val childName: String?,
        val visits: List<Presensi>,
        val relawanNames: Map<String, String>,
        val assignedVolunteers: List<String>,
    )

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            if (anakId != null) {
                runCatching {
                    coroutineScope {
                        val visitsDef = async { presensiRepository.listForAnak(anakId, from, to) }
                        val childDef = async { runCatching { childRepository.getChild(anakId)?.nama }.getOrNull() }
                        val relawanDef = async {
                            runCatching {
                                profileRepository.profilesByRoleFull(UserRole.RELAWAN.name.lowercase())
                            }.getOrDefault(emptyList())
                        }
                        val assignedIdsDef = async {
                            runCatching { childRepository.assignedVolunteerIds(anakId) }.getOrDefault(emptyList())
                        }
                        val relawanList = relawanDef.await()
                        val relawanMap = relawanList.associate { it.id to it.fullName }
                        val assignedNames = assignedIdsDef.await().mapNotNull { relawanMap[it] }.sorted()
                        ChildModePayload(
                            childName = childDef.await(),
                            visits = visitsDef.await(),
                            relawanNames = relawanMap,
                            assignedVolunteers = assignedNames,
                        )
                    }
                }.onSuccess { payload ->
                    _uiState.update {
                        it.copy(
                            childName = payload.childName,
                            visits = payload.visits,
                            relawanNames = payload.relawanNames,
                            assignedVolunteers = payload.assignedVolunteers,
                            isLoading = false,
                        )
                    }
                    payload.visits.forEach(::ensurePhotoUrlLoaded)
                }.onFailure { e ->
                    _uiState.update {
                        it.copy(isLoading = false, error = ErrorText.of(e, "Gagal memuat detail kunjungan anak"))
                    }
                }
            } else {
                val targetRelawanId = relawanId ?: return@launch
                runCatching {
                    coroutineScope {
                        val visitsDef = async { presensiRepository.listForRelawan(targetRelawanId, from, to) }
                        val childrenDef = async {
                            runCatching { childRepository.visibleChildOptions() }.getOrDefault(emptyList())
                        }
                        val profileDef = async {
                            runCatching { profileRepository.getProfile(targetRelawanId)?.fullName }.getOrNull()
                        }
                        Triple(visitsDef.await(), childrenDef.await(), profileDef.await())
                    }
                }.onSuccess { (list, children, relawanName) ->
                    _uiState.update {
                        it.copy(
                            relawanName = relawanName,
                            visits = list,
                            childNames = children.associate { c -> c.id to c.nama },
                            isLoading = false,
                        )
                    }
                    list.forEach(::ensurePhotoUrlLoaded)
                }.onFailure { e ->
                    _uiState.update {
                        it.copy(isLoading = false, error = ErrorText.of(e, "Gagal memuat detail kunjungan"))
                    }
                }
            }
        }
    }

    private fun ensurePhotoUrlLoaded(visit: Presensi) {
        val path = visit.fotoPath?.takeIf { it.isNotBlank() } ?: return
        if (_uiState.value.photoUrls.containsKey(visit.id)) return
        viewModelScope.launch {
            runCatching { presensiRepository.signedFotoUrl(path) }
                .onSuccess { url ->
                    _uiState.update { it.copy(photoUrls = it.photoUrls + (visit.id to url)) }
                }
        }
    }

    fun photoRef(path: String): MediaRef = MediaRef(MediaBucket.PRESENSI, path)

    companion object {
        fun factory(
            relawanId: String,
            from: LocalDate,
            to: LocalDate,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RelawanKunjunganViewModel(
                    relawanId = relawanId,
                    anakId = null,
                    from = from,
                    to = to,
                    presensiRepository = ServiceLocator.presensiRepository,
                    childRepository = ServiceLocator.childRepository,
                    profileRepository = ServiceLocator.profileRepository,
                )
            }
        }

        fun factoryForAnak(
            anakId: String,
            from: LocalDate,
            to: LocalDate,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RelawanKunjunganViewModel(
                    relawanId = null,
                    anakId = anakId,
                    from = from,
                    to = to,
                    presensiRepository = ServiceLocator.presensiRepository,
                    childRepository = ServiceLocator.childRepository,
                    profileRepository = ServiceLocator.profileRepository,
                )
            }
        }
    }
}
