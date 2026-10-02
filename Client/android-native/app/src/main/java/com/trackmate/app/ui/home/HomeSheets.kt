package com.trackmate.app.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.trackmate.app.R
import com.trackmate.app.ui.components.TmIconTile
import com.trackmate.app.ui.components.TmListRow
import com.trackmate.app.ui.components.TmModalSheet
import com.trackmate.app.ui.components.TmPrimaryButton
import com.trackmate.app.ui.components.TmSecondaryButton
import com.trackmate.app.ui.components.TmTextField
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/** FAB sheet: new message (DM) or new group. */
@Composable
internal fun ComposeSheet(
    onDismiss: () -> Unit,
    onNewMessage: () -> Unit,
    onNewGroup: () -> Unit,
) {
    TmModalSheet(onDismiss = onDismiss) {
        Column(modifier = Modifier.navigationBarsPadding().padding(bottom = TmSpacing.lg)) {
            TmListRow(
                title = stringResource(R.string.home_compose_new_message),
                subtitle = stringResource(R.string.home_compose_new_message_sub),
                leading = { TmIconTile(Icons.Outlined.PersonAddAlt1) },
                onClick = onNewMessage,
            )
            TmListRow(
                title = stringResource(R.string.home_compose_new_group),
                subtitle = stringResource(R.string.home_compose_new_group_sub),
                leading = { TmIconTile(Icons.Outlined.GroupAdd) },
                onClick = onNewGroup,
            )
        }
    }
}

/** Name-only group creation; members are added afterward via Group Manage. */
@Composable
internal fun CreateGroupSheet(creating: Boolean, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val nameRequired = stringResource(R.string.home_create_group_name_required)

    val submit = {
        if (name.isBlank()) showError = true else if (!creating) onConfirm(name.trim())
    }

    TmModalSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .padding(horizontal = TmSpacing.xl)
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Text(
                stringResource(R.string.home_create_group_title),
                style = MaterialTheme.typography.titleLarge,
                color = TrackMateTheme.colors.textPrimary,
            )
            Spacer(Modifier.height(TmSpacing.lg))
            TmTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (it.isNotBlank()) showError = false
                },
                placeholder = stringResource(R.string.home_create_group_hint),
                errorText = if (showError) nameRequired else null,
                onImeAction = submit,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
            Spacer(Modifier.height(TmSpacing.lg))
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = TmSpacing.xl)) {
                TmSecondaryButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(TmSpacing.md))
                TmPrimaryButton(
                    text = stringResource(R.string.home_create_group_action),
                    onClick = submit,
                    loading = creating,
                    enabled = name.isNotBlank(),
                    modifier = Modifier.weight(2f),
                )
            }
        }
    }
}
