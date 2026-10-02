package com.trackmate.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.trackmate.app.core.network.GlobalErrorBus
import com.trackmate.app.ui.components.TmSnackbarHost
import com.trackmate.app.ui.theme.TmSpacing
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class GlobalErrorSnackbarViewModel @Inject constructor(
    val globalErrorBus: GlobalErrorBus,
) : ViewModel()

/**
 * Root-level snackbar host for [com.trackmate.app.core.network.GlobalErrorInterceptor]'s events
 * — any non-2xx/non-401 API failure app-wide, independent of the current screen. Rendered once
 * at the NavHost's root (see MainActivity.kt), same placement as
 * [com.trackmate.app.ui.update.UpdateOverlay], so it survives navigation.
 */
@Composable
fun GlobalErrorSnackbarHost(viewModel: GlobalErrorSnackbarViewModel = hiltViewModel()) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.globalErrorBus.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        TmSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(TmSpacing.sm),
        )
    }
}
