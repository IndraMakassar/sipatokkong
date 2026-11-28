package com.antoniusindra.sipatokkong.ui.volunteer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.antoniusindra.sipatokkong.core.auth.SessionManager
import com.antoniusindra.sipatokkong.core.di.ServiceLocator
import com.antoniusindra.sipatokkong.core.media.MediaBucket
import com.antoniusindra.sipatokkong.core.media.MediaDownloadHandler
import com.antoniusindra.sipatokkong.core.media.MediaRef
import com.antoniusindra.sipatokkong.core.util.ErrorText
import com.antoniusindra.sipatokkong.data.model.ChildOption
import com.antoniusindra.sipatokkong.data.model.Task
import com.antoniusindra.sipatokkong.data.model.TaskTemplateInsert
import com.antoniusindra.sipatokkong.data.repository.ChildRepository
import com.antoniusindra.sipatokkong.data.repository.ProfileRepository
import com.antoniusindra.sipatokkong.data.repository.TaskRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

data class ProgramListUiState(
    val programs: List<Task> = emptyList(),
    val children: List<ChildOption> = emptyList(),
    val childNames: Map<String, String> = emptyMap(),
    val volunteerNames: Map<String, String> = emptyMap(),
    val currentVolunteerId: String? = null,
    val selectedAnakId: String? = null,
    val demoUrls: Map<String, String> = emptyMap(),
    val today: LocalDate = LocalDate.now(ZoneId.of("Asia/Makassar")),
    val isLoading: Boolean = true,
    val stoppingId: String? = null,
    /** Id of the program currently being turned into a template, if any. */
    val savingTemplateFor: String? = null,
    /** Set briefly after a template is saved, so the screen can confirm it. */
    val templateSavedName: String? = null,
    /** A failed *load*. Replaces the list, because there is nothing to show. */
    val error: String? = null,
    /**
     * A failed *action*, kept apart from [error] on purpose so a failed stop/cancel does not wipe
     * the list off screen.
     */
    val actionError: String? = null,
) {
    fun childNameOf(task: Task): String = childNames[task.anakId] ?: "Anak tidak dikenal"

    /**
     * True when the signed-in volunteer authored [task] (or when no session id is bound in tests).
     * Only the author may edit, cancel, or stop a task under RLS `tugas_update`.
     */
    fun isMine(task: Task): Boolean =
        currentVolunteerId == null || task.relawanId == currentVolunteerId

    fun authorLabelOf(task: Task): String? {
        if (currentVolunteerId == null) return null
        if (task.relawanId == currentVolunteerId) return "Oleh Anda"
        val peer = volunteerNames[task.relawanId]?.takeIf { it.isNotBlank() }
        return if (peer != null) "Oleh $peer" else "Oleh relawan lain"
    }

    val selectedChildName: String?
        get() = selectedAnakId?.let { childNames[it] }

    val filteredPrograms: List<Task>
        get() = if (selectedAnakId == null) programs else programs.filter { it.anakId == selectedAnakId }

    /** Recurring programs first — those are the ones that can be stopped. */
    val recurringPrograms: List<Task> get() = filteredPrograms.filter { it.isRecurring }
    val oneOffTasks: List<Task> get() = filteredPrograms.filter { !it.isRecurring }
}

class ProgramListViewModel(
    private val taskRepository: TaskRepository,
    private val childRepository: ChildRepository,
    private val sessionManager: SessionManager,
    private val profileRepository: ProfileRepository? = null,
    initialAnakId: String? = null,
    private val currentVolunteerIdOverride: String? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ProgramListUiState(
            selectedAnakId = initialAnakId,
            currentVolunteerId = currentVolunteerIdOverride,
        )
    )
    val uiState: StateFlow<ProgramListUiState> = _uiState.asStateFlow()

    val download = MediaDownloadHandler(viewModelScope)

    fun onChildFilterSelected(anakId: String?) {
        _uiState.update { it.copy(selectedAnakId = anakId) }
    }

    fun refresh() {
        val currentUid = currentVolunteerIdOverride ?: if (profileRepository != null) {
            (sessionManager.state.value as? SessionManager.State.SignedIn)?.profile?.id
        } else {
            null
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, currentVolunteerId = currentUid) }
            runCatching {
                coroutineScope {
                    val programsDef = async { taskRepository.programsForCurrentVolunteer() }
                    val childrenDef = async { childRepository.childrenForCurrentVolunteer() }
                    val volunteersDef = async {
                        runCatching { profileRepository?.profilesByRoleFull("relawan").orEmpty() }
                            .getOrDefault(emptyList())
                    }
                    Triple(programsDef.await(), childrenDef.await(), volunteersDef.await())
                }
            }.onSuccess { (programs, children, volunteers) ->
                val sortedChildren = children.sortedBy { it.nama.lowercase() }
                _uiState.update {
                    it.copy(
                        programs = programs,
                        children = sortedChildren,
                        childNames = sortedChildren.associate { c -> c.id to c.nama },
                        volunteerNames = volunteers.associate { v -> v.id to v.fullName },
                        currentVolunteerId = currentUid,
                        today = LocalDate.now(ZoneId.of("Asia/Makassar")),
                        isLoading = false,
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(isLoading = false, error = ErrorText.of(e, "Gagal memuat program ajar"))
                }
            }
        }
    }

    /** Lazily resolves a signed URL for a task's demo media (image or video) only when the card is expanded. */
    fun ensureDemoUrlLoaded(task: Task) {
        if (_uiState.value.demoUrls.containsKey(task.id)) return
        viewModelScope.launch {
            runCatching { taskRepository.signedDemoUrl(task.mediaPath) }
                .onSuccess { url ->
                    _uiState.update { it.copy(demoUrls = it.demoUrls + (task.id to url)) }
                }
        }
    }

    fun demoRef(task: Task): MediaRef = MediaRef(MediaBucket.DEMO, task.mediaPath)

    /** Stops a program; from today on it produces no further occurrences. */
    fun stopProgram(tugasId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(stoppingId = tugasId, actionError = null) }
            runCatching { taskRepository.stopProgram(tugasId) }
                .onSuccess {
                    _uiState.update { it.copy(stoppingId = null) }
                    refresh()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            stoppingId = null,
                            actionError = ErrorText.of(e, "Gagal menghentikan program"),
                        )
                    }
                }
        }
    }

    fun cancelTask(task: Task) {
        if (_uiState.value.stoppingId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(stoppingId = task.id, actionError = null) }
            try {
                taskRepository.cancelOneOff(task)
                _uiState.update { it.copy(stoppingId = null) }
                refresh()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(stoppingId = null, actionError = ErrorText.of(e, "Gagal membatalkan tugas"))
                }
            }
        }
    }

    fun saveAsTemplate(task: Task, nama: String) {
        val relawanId = (sessionManager.state.value as? SessionManager.State.SignedIn)?.profile?.id
        if (relawanId == null) {
            _uiState.update { it.copy(actionError = "Sesi tidak valid. Silakan login ulang.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(savingTemplateFor = task.id, actionError = null) }
            runCatching {
                val path = taskRepository.copyDemoToTemplate(task.mediaPath, relawanId)
                taskRepository.createTemplate(TaskTemplateInsert.from(task, nama, relawanId, path))
            }.onSuccess {
                _uiState.update {
                    it.copy(savingTemplateFor = null, templateSavedName = nama.trim())
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        savingTemplateFor = null,
                        actionError = ErrorText.of(e, "Gagal membuat template"),
                    )
                }
            }
        }
    }

    fun dismissTemplateSaved() = _uiState.update { it.copy(templateSavedName = null) }

    fun dismissActionError() = _uiState.update { it.copy(actionError = null) }

    companion object {
        fun factory(initialAnakId: String? = null): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ProgramListViewModel(
                    taskRepository = ServiceLocator.taskRepository,
                    childRepository = ServiceLocator.childRepository,
                    sessionManager = ServiceLocator.sessionManager,
                    profileRepository = ServiceLocator.profileRepository,
                    initialAnakId = initialAnakId,
                )
            }
        }

        val Factory: ViewModelProvider.Factory = factory(null)
    }
}
