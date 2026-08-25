package com.trackmate.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.trackmate.app.core.network.GlobalErrorBus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class GlobalErrorSnackbarViewModel @Inject constructor(
    val globalErrorBus: GlobalErrorBus,
) : ViewModel()

/**
 * Root-level snackbar host for [com.trackmate.app.core.network.GlobalErrorInterceptor]'s events
 * — mirrors the Dart client's single global Dio error interceptor snackbar
 * (`AuthApiClient.setupErrorInterceptor`), which fires for any non-2xx/non-401 API failure
 * app-wide, independent of the current screen. Rendered once at the NavHost's root (see
 * MainActivity.kt), same placement as [com.trackmate.app.ui.update.UpdateOverlay] — survives
 * navigation and isn't tied to any one route.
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
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        ) { data ->
            // Mirrors the Dart SnackBar's exact styling: floating, #111111, 10dp radius, 13sp
            // white text, 16dp margin (the outer Box padding above).
            Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF111111)) {
                Text(
                    data.visuals.message,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    color = Color.White,
                    fontSize = 13.sp,
                )
            }
        }
    }
}
