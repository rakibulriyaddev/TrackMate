package com.trackmate.app.ui.groupmanage

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.trackmate.app.R
import com.trackmate.app.ui.components.TmConfirmDialog

/** Destructive confirmation before removing [name] from the group. */
@Composable
internal fun RemoveMemberDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    TmConfirmDialog(
        title = stringResource(R.string.group_remove_title),
        body = stringResource(R.string.group_remove_body, name),
        confirmLabel = stringResource(R.string.group_remove),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = true,
    )
}
