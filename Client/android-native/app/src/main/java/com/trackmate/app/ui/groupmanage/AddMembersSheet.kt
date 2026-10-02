package com.trackmate.app.ui.groupmanage

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.trackmate.app.R
import com.trackmate.app.domain.model.Friend
import com.trackmate.app.ui.components.TmAvatar
import com.trackmate.app.ui.components.TmListRow
import com.trackmate.app.ui.components.TmModalSheet
import com.trackmate.app.ui.components.TmPrimaryButton
import com.trackmate.app.ui.components.TmSearchField
import com.trackmate.app.ui.theme.TmShapes
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/**
 * Search-and-select sheet for adding members: selected people as removable chips, a search
 * field with inline results, and a confirm button that bulk-adds everyone selected.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddMembersSheet(
    uiState: GroupManageUiState,
    onQueryChanged: (String) -> Unit,
    onSelect: (Friend) -> Unit,
    onDeselect: (Friend) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = TrackMateTheme.colors
    TmModalSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = TmSpacing.xl),
        ) {
            Text(
                stringResource(R.string.group_add_members),
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
            )
            Text(
                stringResource(R.string.group_add_members_body),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = TmSpacing.xs),
            )

            if (uiState.selectedNewMembers.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.padding(top = TmSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(TmSpacing.sm),
                ) {
                    uiState.selectedNewMembers.forEach { friend ->
                        SelectedMemberChip(friend = friend, onRemove = { onDeselect(friend) })
                    }
                }
            }

            TmSearchField(
                value = uiState.memberSearchQuery,
                onValueChange = onQueryChanged,
                placeholder = stringResource(R.string.group_search_hint),
                modifier = Modifier.fillMaxWidth().padding(top = TmSpacing.md),
            )
            if (uiState.memberSearchLoading) {
                LinearProgressIndicator(
                    color = colors.primary,
                    trackColor = colors.surface2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = TmSpacing.md)
                        .clip(TmShapes.pill),
                )
            }

            if (uiState.memberSearchResults.isNotEmpty()) {
                val shape = MaterialTheme.shapes.medium
                Column(
                    modifier = Modifier
                        .padding(top = TmSpacing.sm)
                        .fillMaxWidth()
                        .clip(shape)
                        .border(TmSize.hairline, colors.border, shape),
                ) {
                    val results = uiState.memberSearchResults
                    results.forEachIndexed { index, user ->
                        TmListRow(
                            title = user.name,
                            subtitle = user.fullName?.takeIf { it.isNotEmpty() },
                            onClick = { onSelect(user) },
                            leading = {
                                TmAvatar(
                                    name = user.name,
                                    photoUrl = user.photoUrl,
                                    initial = user.avatarInitial,
                                    size = TmSize.avatarSm,
                                )
                            },
                            trailing = {
                                Icon(
                                    Icons.Filled.AddCircleOutline,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(TmSize.iconMd),
                                )
                            },
                            divider = index < results.lastIndex,
                            dividerInset = TmSpacing.gutter + TmSize.avatarSm + TmSpacing.md,
                        )
                    }
                }
            }

            val selectedCount = uiState.selectedNewMembers.size
            TmPrimaryButton(
                text = if (selectedCount == 0) {
                    stringResource(R.string.group_add_to_group)
                } else {
                    pluralStringResource(R.plurals.group_add_count_to_group, selectedCount, selectedCount)
                },
                onClick = onConfirm,
                enabled = selectedCount > 0,
                loading = uiState.isAddingMembers,
                leadingIcon = Icons.Filled.Add,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = TmSpacing.lg, bottom = TmSpacing.xl),
            )
        }
    }
}

/** Selected-user chip; tapping anywhere on it (48dp target) removes the user from the selection. */
@Composable
private fun SelectedMemberChip(friend: Friend, onRemove: () -> Unit) {
    val colors = TrackMateTheme.colors
    val handle = stringResource(R.string.group_selected_handle, friend.name)
    InputChip(
        selected = false,
        onClick = onRemove,
        label = { Text(handle, style = MaterialTheme.typography.labelMedium) },
        avatar = {
            TmAvatar(
                name = friend.name,
                photoUrl = friend.photoUrl,
                initial = friend.avatarInitial,
                size = InputChipDefaults.AvatarSize,
            )
        },
        trailingIcon = {
            Icon(
                Icons.Filled.Close,
                contentDescription = stringResource(R.string.group_cd_remove_selected, handle),
                modifier = Modifier.size(InputChipDefaults.IconSize),
            )
        },
        shape = TmShapes.pill,
        colors = InputChipDefaults.inputChipColors(
            containerColor = colors.primarySoft,
            labelColor = colors.onPrimarySoft,
            trailingIconColor = colors.onPrimarySoft,
        ),
        border = null,
    )
}
