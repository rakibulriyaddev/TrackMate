package com.trackmate.app.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.trackmate.app.R
import com.trackmate.app.ui.theme.TrackMateTheme

/** Two-button confirmation; [destructive] tints the confirm action with the danger color. */
@Composable
fun TmConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    dismissLabel: String = stringResource(R.string.action_cancel),
) {
    val colors = TrackMateTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = { TmTextButton(text = confirmLabel, onClick = onConfirm, destructive = destructive) },
        dismissButton = { TmTextButton(text = dismissLabel, onClick = onDismiss) },
    )
}

/** Shared "Log out?" confirmation used by Profile and the Home drawer. */
@Composable
fun TmLogoutDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    TmConfirmDialog(
        title = stringResource(R.string.logout_confirm_title),
        body = stringResource(R.string.logout_confirm_body),
        confirmLabel = stringResource(R.string.action_logout),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = true,
    )
}
