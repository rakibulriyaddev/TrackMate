package com.trackmate.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trackmate.app.core.network.RateLimitedException
import com.trackmate.app.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val signedIn: Boolean = false,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val authStateHolder: AuthStateHolder,
    val googleSignInHelper: GoogleSignInHelper,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun signIn(idToken: String) {
        _uiState.value = LoginUiState(isLoading = true)
        viewModelScope.launch {
            try {
                val user = authRepository.signInWithGoogle(idToken)
                authStateHolder.setSignedIn(user)
                _uiState.value = LoginUiState(signedIn = true)
            } catch (e: RateLimitedException) {
                _uiState.value = LoginUiState(error = e.message)
            } catch (e: Exception) {
                _uiState.value = LoginUiState(error = "Sign-in failed. Please try again.")
            }
        }
    }

    fun signInCancelledOrFailed() {
        _uiState.value = LoginUiState(error = "Sign-in failed. Please try again.")
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
