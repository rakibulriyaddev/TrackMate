package com.trackmate.app.ui.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import com.trackmate.app.R
import com.trackmate.app.ui.components.TmAvatar
import com.trackmate.app.ui.components.TmLogoutDialog
import com.trackmate.app.ui.components.TmPrimaryButton
import com.trackmate.app.ui.components.TmTopBar
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/**
 * Profile, reachable from the Home drawer: the signed-in user's avatar and display name, plus a
 * confirmed Log out. Reacts to logout itself (rather than relying on HomeScreen's own
 * [LaunchedEffect]) since Navigation Compose disposes Home's composition while this screen is on
 * top of it.
 */
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val user by viewModel.user.collectAsState()
    val colors = TrackMateTheme.colors
    var showLogoutConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(user) {
        if (user == null) onLoggedOut()
    }

    Scaffold(
        containerColor = colors.bg,
        topBar = { TmTopBar(title = stringResource(R.string.profile_title), onBack = onBack) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = TmSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(TmSpacing.xxl))
            TmAvatar(name = user?.displayName, photoUrl = null, size = TmSize.avatarXl)
            Spacer(Modifier.height(TmSpacing.lg))
            Text(
                text = user?.displayName.orEmpty(),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f))
            TmPrimaryButton(
                text = stringResource(R.string.action_logout),
                onClick = { showLogoutConfirm = true },
                destructive = true,
                leadingIcon = Icons.AutoMirrored.Filled.Logout,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = TmSpacing.xl),
            )
        }
    }

    if (showLogoutConfirm) {
        TmLogoutDialog(
            onConfirm = {
                showLogoutConfirm = false
                viewModel.logout()
            },
            onDismiss = { showLogoutConfirm = false },
        )
    }
}
