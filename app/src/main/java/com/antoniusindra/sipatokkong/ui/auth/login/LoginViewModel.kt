package com.antoniusindra.sipatokkong.ui.auth.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.antoniusindra.sipatokkong.core.di.ServiceLocator
import com.antoniusindra.sipatokkong.core.net.Connectivity
import com.antoniusindra.sipatokkong.core.util.ErrorText
import com.antoniusindra.sipatokkong.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false,
    // ---- forgot password dialog ----
    val showForgotDialog: Boolean = false,
    val resetEmail: String = "",
    val isSendingReset: Boolean = false,
    val resetError: String? = null,
    val resetSentMessage: String? = null,
)

class LoginViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(email: String) {
        _uiState.update { it.copy(email = email, error = null) }
    }

    fun onPasswordChange(password: String) {
        _uiState.update { it.copy(password = password, error = null) }
    }

    fun openForgotPassword() {
        _uiState.update {
            it.copy(
                showForgotDialog = true,
                resetEmail = it.email.trim(),
                resetError = null,
                resetSentMessage = null,
            )
        }
    }

    fun dismissForgotPassword() {
        if (_uiState.value.isSendingReset) return
        _uiState.update {
            it.copy(showForgotDialog = false, resetError = null, resetSentMessage = null)
        }
    }

    fun onResetEmailChange(email: String) {
        _uiState.update { it.copy(resetEmail = email, resetError = null, resetSentMessage = null) }
    }

    fun sendResetEmail() {
        val targetEmail = _uiState.value.resetEmail.trim()
        if (targetEmail.isBlank() || !targetEmail.contains("@")) {
            _uiState.update { it.copy(resetError = "Masukkan alamat email akun yang valid.") }
            return
        }
        if (!Connectivity.isOnline(ServiceLocator.appContext)) {
            _uiState.update { it.copy(resetError = ErrorText.OFFLINE) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSendingReset = true, resetError = null, resetSentMessage = null) }
            runCatching {
                repository.sendPasswordResetEmail(targetEmail)
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isSendingReset = false,
                        resetSentMessage = "Email telah dikirim ke $targetEmail. Tolong periksa kotak masuk atau Spam — " +
                            "jika tidak ada, pastikan email sudah terdaftar atau hubungi Admin.",
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        isSendingReset = false,
                        resetError = ErrorText.of(e, "Gagal mengirim email reset password."),
                    )
                }
            }
        }
    }

    fun login() {
        val currentState = _uiState.value
        if (currentState.email.isBlank() || currentState.password.isBlank()) {
            _uiState.update { it.copy(error = "Email dan password tidak boleh kosong") }
            return
        }

        if (!Connectivity.isOnline(ServiceLocator.appContext)) {
            _uiState.update { it.copy(error = ErrorText.OFFLINE) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatching {
                repository.signIn(currentState.email, currentState.password)
            }.onSuccess {
                _uiState.update { it.copy(isLoading = false, isSuccess = true) }
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, error = ErrorText.of(e, "Terjadi kesalahan")) }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LoginViewModel(ServiceLocator.authRepository)
            }
        }
    }
}
