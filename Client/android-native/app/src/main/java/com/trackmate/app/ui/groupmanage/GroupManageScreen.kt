package com.trackmate.app.ui.groupmanage

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.trackmate.app.R
import com.trackmate.app.domain.model.GroupMember
import com.trackmate.app.ui.components.TmError
import com.trackmate.app.ui.components.TmLoading
import com.trackmate.app.ui.components.TmSnackbarHost
import com.trackmate.app.ui.components.TmTag
import com.trackmate.app.ui.components.TmTopBar
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme
import kotlinx.coroutines.launch

/**
 * Group members with role badges, an admin-only actions menu per member (make admin/member,
 * remove with confirmation), pull-to-refresh, and an "Add members" FAB opening a
 * search-and-select sheet. [groupName] comes from the nav arg for the header rather than being
 * fetched.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupManageScreen(
    groupName: String,
    onBack: () -> Unit,
    viewModel: GroupManageViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val colors = TrackMateTheme.colors
    val context = LocalContext.current
    var showAddMembersSheet by remember { mutableStateOf(false) }
    var memberPendingRemoval by remember { mutableStateOf<GroupMember?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState.actionError) {
        uiState.actionError?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionError()
        }
    }

    Scaffold(
        containerColor = colors.bg,
        topBar = {
            TmTopBar(
                title = groupName,
                subtitle = stringResource(R.string.group_manage_subtitle),
                onBack = onBack,
            )
        },
        snackbarHost = { TmSnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddMembersSheet = true },
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
                shape = MaterialTheme.shapes.large,
            ) {
                Icon(Icons.Filled.PersonAddAlt1, contentDescription = null, modifier = Modifier.size(TmSize.iconSm))
                Spacer(Modifier.width(TmSpacing.sm))
                Text(stringResource(R.string.group_add_members), style = MaterialTheme.typography.labelLarge)
            }
        },
    ) { padding ->
        val phase = when {
            uiState.isLoading && uiState.members.isEmpty() -> GroupPhase.Loading
            uiState.error != null && uiState.members.isEmpty() -> GroupPhase.Error
            else -> GroupPhase.Content
        }
        AnimatedContent(
            targetState = phase,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "groupManageState",
            modifier = Modifier.fillMaxSize().padding(padding),
        ) { state ->
            when (state) {
                GroupPhase.Loading -> TmLoading()
                GroupPhase.Error -> TmError(
                    onRetry = viewModel::load,
                    message = stringResource(R.string.group_load_failed),
                )
                GroupPhase.Content -> PullToRefreshBox(
                    isRefreshing = uiState.isLoading,
                    onRefresh = viewModel::load,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        // Leave room under the last card for the FAB.
                        contentPadding = PaddingValues(
                            start = TmSpacing.gutter,
                            top = TmSpacing.xl,
                            end = TmSpacing.gutter,
                            bottom = 100.dp,
                        ),
                    ) {
                        item(key = "header") {
                            MembersHeader(count = uiState.members.size)
                        }
                        items(uiState.members, key = { it.userId }) { member ->
                            MemberCard(
                                member = member,
                                isSelf = member.userId == uiState.currentUserId,
                                canManage = uiState.canManage,
                                isPending = uiState.pendingUserId == member.userId,
                                onChangeRole = { role -> viewModel.changeRole(member.userId, role) },
                                onRemoveRequested = { memberPendingRemoval = member },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }

    memberPendingRemoval?.let { member ->
        RemoveMemberDialog(
            name = member.name,
            onConfirm = {
                viewModel.removeMember(member.userId)
                memberPendingRemoval = null
            },
            onDismiss = { memberPendingRemoval = null },
        )
    }

    if (showAddMembersSheet) {
        AddMembersSheet(
            uiState = uiState,
            onQueryChanged = viewModel::onMemberSearchQueryChanged,
            onSelect = viewModel::selectNewMember,
            onDeselect = viewModel::deselectNewMember,
            onConfirm = {
                viewModel.confirmAddMembers { result ->
                    result.onSuccess { count ->
                        showAddMembersSheet = false
                        val message = context.resources.getQuantityString(R.plurals.group_added_count, count, count)
                        scope.launch { snackbarHostState.showSnackbar(message) }
                    }
                    result.onFailure {
                        scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.group_add_failed)) }
                    }
                }
            },
            onDismiss = { showAddMembersSheet = false },
        )
    }
}

private enum class GroupPhase { Loading, Error, Content }

/** "MEMBERS" label with a member-count tag. */
@Composable
private fun MembersHeader(count: Int) {
    val colors = TrackMateTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = TmSpacing.xs, bottom = TmSpacing.md),
    ) {
        Text(
            text = stringResource(R.string.group_members_header).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
        )
        Spacer(Modifier.width(TmSpacing.sm))
        TmTag(text = "$count", container = colors.surface2, content = colors.textSecondary)
    }
}
