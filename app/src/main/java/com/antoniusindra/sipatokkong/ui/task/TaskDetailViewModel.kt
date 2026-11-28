package com.antoniusindra.sipatokkong.ui.task

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.antoniusindra.sipatokkong.data.model.Profile
import com.antoniusindra.sipatokkong.core.auth.SessionManager
import com.antoniusindra.sipatokkong.core.di.ServiceLocator
import com.antoniusindra.sipatokkong.core.media.ImageCompressor
import com.antoniusindra.sipatokkong.core.media.MediaBucket
import com.antoniusindra.sipatokkong.core.media.MediaDownloadHandler
import com.antoniusindra.sipatokkong.core.media.MediaRef
import com.antoniusindra.sipatokkong.core.media.MediaUploadLimits
import com.antoniusindra.sipatokkong.core.media.VideoCompressorHelper
import com.antoniusindra.sipatokkong.core.net.Connectivity
import com.antoniusindra.sipatokkong.core.util.ErrorText
import com.antoniusindra.sipatokkong.core.util.UserFacingException
import com.antoniusindra.sipatokkong.data.model.ChildResponse
import com.antoniusindra.sipatokkong.data.model.Documentation
import com.antoniusindra.sipatokkong.data.model.DocumentationInsert
import com.antoniusindra.sipatokkong.data.model.MediaKind
import com.antoniusindra.sipatokkong.data.model.Task
import com.antoniusindra.sipatokkong.data.model.TaskCompletionInsert
import com.antoniusindra.sipatokkong.data.model.WorkDuration
import com.antoniusindra.sipatokkong.data.repository.TaskRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class TaskDetailUiState(
    val isLoading: Boolean = true,
    val tugas: Task? = null,
    /** Which due date of the task is being worked on. */
    val occurrenceDate: LocalDate? = null,
    val mediaUrl: String? = null,
    val loadError: String? = null,
    /** True when this specific date has already been completed. */
    val alreadyDone: Boolean = false,
    /** The proof the parent already submitted for this date, once it has been read back. */
    val submittedProof: Documentation? = null,
    val submittedProofUrl: String? = null,
    val feedbackRelawan: String? = null,
    // completion form
    val response: ChildResponse? = null,
    val duration: WorkDuration? = null,
    val catatan: String = "",
    val proofUri: String? = null,
    val proofName: String? = null,
    val proofKind: MediaKind? = null,
    val rawProofSizeBytes: Long? = null,
    val isProofMp4: Boolean = false,
    val proofError: String? = null,
    val proofToastEvent: String? = null,
    val uploadStage: String? = null,
    val uploadProgress: Float? = null,
    val isSubmitting: Boolean = false,
    val isSuccess: Boolean = false,
    val submitError: String? = null,
)

class TaskDetailViewModel(
    private val taskRepository: TaskRepository,
    private val currentProfile: () -> Profile?,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TaskDetailUiState())
    val uiState: StateFlow<TaskDetailUiState> = _uiState.asStateFlow()

    /** Saving media to the gallery, shared with every other screen that shows media. */
    val download = MediaDownloadHandler(viewModelScope)

    private var proofExt: String? = null
    private var loaded = false
    private var taskId: String? = null
    private var requestedDate: LocalDate? = null
    private var completionId: String? = null
    private var loadJob: Job? = null

    /** The volunteer's demo media, as a downloadable reference. */
    fun demoRef(): MediaRef? =
        _uiState.value.tugas?.let { MediaRef(MediaBucket.DEMO, it.mediaPath) }

    /** The parent's own submitted proof, as a downloadable reference. */
    fun proofRef(): MediaRef? =
        _uiState.value.submittedProof?.let { MediaRef(MediaBucket.DOKUMENTASI, it.mediaPath) }

    /**
     * @param occurrenceDate the day being worked on, or null when the caller has none.
     *
     * Null arrives from a notification tap: `notifications` has no date column, so the route
     * declares that argument optional. Resolving it here is free -- the recurrence rule needed to
     * answer it lives on the `Task` this function fetches on its first line anyway, so the
     * notification path costs exactly the same round trips as the ordinary one.
     */
    fun load(id: String, occurrenceDate: LocalDate?) {
        if (loaded) return
        loaded = true
        taskId = id
        requestedDate = occurrenceDate
        retry()
    }

    /** Notifications carry the completion id, preserving the exact day of a recurring task. */
    fun loadCompletion(id: String) {
        if (loaded) return
        loaded = true
        completionId = id
        retry()
    }

    fun retry() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadError = null) }
            runCatching {
                val completion = completionId?.let {
                    taskRepository.submissionFor(it) ?: error("Setoran tugas tidak ditemukan.")
                }
                val id = completion?.tugasId ?: taskId ?: error("Tugas tidak ditemukan.")
                val tugas = taskRepository.getTask(id) ?: error("Tugas tidak ditemukan.")
                val date = completion?.occurrenceDate?.let(LocalDate::parse) ?: requestedDate
                    ?: (if (tugas.cancelledAt != null) tugas.deadline?.let(LocalDate::parse) ?: LocalDate.now() else tugas.toRecurrenceRule().occurrenceNearest(LocalDate.now()))
                    ?: error(NO_OCCURRENCE)
                val url = runCatching { taskRepository.signedDemoUrl(tugas.mediaPath) }.getOrNull()
                // Completion is per date, so a recurring program stays open on other days.
                val saved = taskRepository.completionFor(id, date.toString())
                val proof = saved?.dokumentasiId?.let { loadProof(it) }
                Loaded(tugas, date, url, saved != null, proof?.first, proof?.second, saved?.feedbackRelawan)
            }.onSuccess { loaded ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        tugas = loaded.tugas,
                        mediaUrl = loaded.mediaUrl,
                        occurrenceDate = loaded.date,
                        alreadyDone = loaded.done,
                        submittedProof = loaded.proof,
                        submittedProofUrl = loaded.proofUrl,
                        feedbackRelawan = loaded.feedbackRelawan,
                    )
                }
            }.onFailure { e ->
                if (e is CancellationException) throw e
                _uiState.update { it.copy(isLoading = false, loadError = ErrorText.of(e, "Gagal memuat tugas")) }
            }
        }
    }

    /** Bundles what one load produced; a Triple stopped being readable at five values. */
    private data class Loaded(
        val tugas: Task,
        val date: LocalDate,
        val mediaUrl: String?,
        val done: Boolean,
        val proof: Documentation?,
        val proofUrl: String?,
        val feedbackRelawan: String?,
    )

    /** Media is optional; a media read failure must not discard a successfully read evaluation. */
    private suspend fun loadProof(documentationId: String): Pair<Documentation?, String?>? = try {
        val doc = taskRepository.getDocumentation(documentationId)
        val url = doc?.let { taskRepository.signedDocumentationUrl(it.mediaPath) }
        doc to url
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    fun onResponseChange(r: ChildResponse) = _uiState.update { it.copy(response = r) }
    fun onDurationChange(d: WorkDuration) = _uiState.update { it.copy(duration = d) }
    fun onCatatanChange(v: String) = _uiState.update { it.copy(catatan = v) }

    fun consumeProofToast() = _uiState.update { it.copy(proofToastEvent = null) }

    /**
     * Accepts a proof from either source, gallery or camera (photo `.jpg` or video `.mp4`).
     */
    fun onProofPicked(uri: Uri) {
        val resolver = ServiceLocator.appContext.contentResolver
        val mime = resolver.getType(uri)
        val sizeBytes = MediaUploadLimits.querySizeBytes(resolver, uri)
        val displayName = MediaUploadLimits.queryDisplayName(resolver, uri)
        when (val result = MediaUploadLimits.validatePickedMedia(mime, sizeBytes, displayName)) {
            is MediaUploadLimits.PickValidation.Invalid -> {
                _uiState.update {
                    it.copy(
                        proofError = result.message,
                        proofToastEvent = result.message,
                        submitError = result.message,
                    )
                }
            }

            is MediaUploadLimits.PickValidation.Valid -> {
                proofExt = result.ext
                _uiState.update {
                    it.copy(
                        proofUri = uri.toString(),
                        proofName = result.displayLabel,
                        proofKind = result.kind,
                        rawProofSizeBytes = result.sizeBytes,
                        isProofMp4 = result.isAlreadyMp4,
                        proofError = null,
                        proofToastEvent = null,
                        submitError = null,
                    )
                }
            }
        }
    }

    fun submit() {
        val s = _uiState.value
        val tugas = s.tugas ?: return
        val occurrenceDate = s.occurrenceDate ?: return
        if (s.tugas?.cancelledAt != null) return
        val orangtuaId = currentProfile()?.id
        if (s.proofUri == null || s.proofKind == null || proofExt == null) {
            val msg = "Pilih foto/video bukti terlebih dahulu."
            _uiState.update { it.copy(submitError = msg, proofError = msg, proofToastEvent = msg) }
            return
        }
        if (orangtuaId == null) {
            _uiState.update { it.copy(submitError = "Sesi tidak valid. Silakan login ulang.") }
            return
        }

        val note = s.catatan.trim().ifBlank { null }

        if (!Connectivity.isOnline(ServiceLocator.appContext)) {
            _uiState.update { it.copy(submitError = ErrorText.OFFLINE, proofToastEvent = ErrorText.OFFLINE) }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    submitError = null,
                    proofError = null,
                    uploadStage = null,
                    uploadProgress = null,
                )
            }
            try {
                val context = ServiceLocator.appContext
                val pickedUri = Uri.parse(s.proofUri)
                val isImage = s.proofKind == MediaKind.IMAGE
                val path = if (isImage) {
                    _uiState.update { it.copy(uploadStage = "Memperkecil ukuran foto...", uploadProgress = null) }
                    val bytes = ImageCompressor.compressToJpeg(context, pickedUri)
                    if (bytes.size > MediaUploadLimits.MAX_IMAGE_UPLOAD_BYTES) {
                        throw UserFacingException("Foto bukti terlalu besar untuk diunggah (maks. 6 MB).")
                    }
                    _uiState.update { it.copy(uploadStage = "Mengunggah foto...", uploadProgress = null) }
                    taskRepository.uploadDocumentation(tugas.anakId, bytes, "jpg")
                } else {
                    _uiState.update { it.copy(uploadStage = "Memperkecil ukuran video...", uploadProgress = 0f) }
                    val videoFile = VideoCompressorHelper.prepareForUpload(
                        context = context,
                        uri = pickedUri,
                        isAlreadyMp4 = s.isProofMp4,
                        rawSizeBytes = s.rawProofSizeBytes,
                        onProgress = { p -> _uiState.update { it.copy(uploadProgress = p) } },
                    )
                    try {
                        if (videoFile.length() > MediaUploadLimits.MAX_VIDEO_UPLOAD_BYTES) {
                            throw UserFacingException(
                                "Ukuran video hasil kompresi (${MediaUploadLimits.formatSizeMb(videoFile.length())}) " +
                                    "masih melebihi batas 50 MB. Gunakan video berdurasi lebih pendek."
                            )
                        }
                        _uiState.update { it.copy(uploadStage = "Mengunggah video...", uploadProgress = 0f) }
                        taskRepository.uploadDocumentationFile(
                            anakId = tugas.anakId,
                            file = videoFile,
                            ext = "mp4",
                            onProgress = { p -> _uiState.update { it.copy(uploadProgress = p) } },
                        )
                    } finally {
                        videoFile.delete()
                    }
                }

                _uiState.update { it.copy(uploadStage = "Menyimpan bukti pengerjaan...", uploadProgress = null) }

                val dokumentasiId = taskRepository.createDocumentation(
                    DocumentationInsert(
                        anakId = tugas.anakId,
                        orangtuaId = orangtuaId,
                        tugasId = tugas.id,
                        mediaKind = s.proofKind!!.dbValue,
                        mediaPath = path,
                        keterangan = note,
                    )
                )

                taskRepository.completeTask(
                    TaskCompletionInsert(
                        tugasId = tugas.id,
                        orangtuaId = orangtuaId,
                        occurrenceDate = occurrenceDate.toString(),
                        dokumentasiId = dokumentasiId,
                        catatan = note,
                        kemandirian = s.response?.dbValue,
                        durasi = s.duration?.dbValue,
                    )
                )
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        isSuccess = true,
                        uploadStage = null,
                        uploadProgress = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = ErrorText.of(e, "Gagal mengirim bukti")
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        uploadStage = null,
                        uploadProgress = null,
                        submitError = msg,
                        proofError = if (e is UserFacingException) msg else it.proofError,
                        proofToastEvent = if (e is UserFacingException) msg else null,
                    )
                }
            }
        }
    }

    companion object {
        /**
         * Shown when a notification points at a task whose rule yields no occurrence at all.
         *
         * Reachable only from the dateless path, and phrased as a statement rather than a failure
         * because it is one: the programme really has nothing to open. The screen's error pane is
         * the right home for it -- there is no content behind it to preserve, so this is not
         * banner territory -- though retrying it will always produce the same answer.
         */
        const val NO_OCCURRENCE = "Tugas ini tidak punya jadwal yang bisa dibuka."

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TaskDetailViewModel(
                    taskRepository = ServiceLocator.taskRepository,
                    currentProfile = { (ServiceLocator.sessionManager.state.value as? SessionManager.State.SignedIn)?.profile },
                )
            }
        }
    }
}
