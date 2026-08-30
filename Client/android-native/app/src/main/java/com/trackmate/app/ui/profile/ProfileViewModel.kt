package com.trackmate.app.ui.profile

import androidx.lifecycle.ViewModel
import com.trackmate.app.domain.model.AuthUser
import com.trackmate.app.ui.auth.AuthStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authStateHolder: AuthStateHolder,
) : ViewModel() {
    val user: StateFlow<AuthUser?> = authStateHolder.user

    fun logout() {
        authStateHolder.signOut()
    }
}
