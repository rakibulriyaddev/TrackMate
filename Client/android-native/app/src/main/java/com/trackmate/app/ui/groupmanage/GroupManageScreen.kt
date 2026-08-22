package com.trackmate.app.ui.groupmanage

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.trackmate.app.domain.model.Friend
import com.trackmate.app.domain.model.GroupMember
import com.trackmate.app.domain.model.GroupRole
import kotlinx.coroutines.launch

// ─────────────────────────────────────────────
//  Design tokens — mirrors group_manage_screen.dart's palette (`bg`/`indigo`/`red`/`text*`)
// ─────────────────────────────────────────────
private object GroupManageColors {
    val bg = Color(0xFFF0F2F5)
    val surface = Color(0xFFFFFFFF)
    val accent = Color(0xFF2C4A8F)
    val danger = Color(0xFFC0392B)
    val textPrimary = Color(0xFF0F1F3D)
    val textSub = Color(0xFF5A6A85)
    val textMuted = Color(0xFFAAB4C8)
}

/**
 * Ports `group_manage_screen.dart` — member list with role badges, an admin-only "more" menu
 * per row (make admin/member, remove with confirmation), and an "Add members" FAB opening a
 * search-and-select sheet. `groupName` is passed in from the nav arg for the header, matching
 * how the Dart route (`/group/:id/manage`) receives it as `extra` rather than fetching it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupManageScreen(
    groupName: String,
    onBack: () -> Unit,
    viewModel: GroupManageViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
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
        containerColor = GroupManageColors.bg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(groupName, fontWeight = FontWeight.Bold, color = GroupManageColors.textPrimary)
                        Text(
                            "Manage members",
                            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                            color = GroupManageColors.textSub,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = GroupManageColors.textPrimary,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = GroupManageColors.bg,
                    titleContentColor = GroupManageColors.textPrimary,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddMembersSheet = true },
                containerColor = GroupManageColors.accent,
                contentColor = Color.White,
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = null)
                Text("Add members", modifier = Modifier.padding(start = 8.dp))
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.isLoading && uiState.members.isEmpty() -> CenteredProgress()
                uiState.error != null && uiState.members.isEmpty() -> CenteredError(onRetry = viewModel::load)
                else -> LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp)) {
                    item {
                        Text(
                            "MEMBERS (${uiState.members.size})",
                            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                            color = GroupManageColors.textSub,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    items(uiState.members, key = { it.userId }) { member ->
                        MemberCard(
                            member = member,
                            isSelf = member.userId == uiState.currentUserId,
                            canManage = uiState.canManage,
                            isPending = uiState.pendingUserId == member.userId,
                            onChangeRole = { role -> viewModel.changeRole(member.userId, role) },
                            onRemoveRequested = { memberPendingRemoval = member },
                        )
                    }
                }
            }
        }
    }

    memberPendingRemoval?.let { member ->
        ConfirmRemoveDialog(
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
                        scope.launch { snackbarHostState.showSnackbar("Added $count member(s)") }
                    }
                    result.onFailure {
                        scope.launch { snackbarHostState.showSnackbar("Failed to add members") }
                    }
                }
            },
            onDismiss = { showAddMembersSheet = false },
        )
    }
}

@Composable
private fun CenteredProgress() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun CenteredError(onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.WifiOff, contentDescription = null)
            Text("Failed to load members", modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))
            Button(onClick = onRetry) { Text("Retry") }
        }
    }
}

@Composable
private fun MemberCard(
    member: GroupMember,
    isSelf: Boolean,
    canManage: Boolean,
    isPending: Boolean,
    onChangeRole: (GroupRole) -> Unit,
    onRemoveRequested: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!member.photoUrl.isNullOrEmpty()) {
                AsyncImage(
                    model = member.photoUrl,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp).clip(CircleShape),
                )
            } else {
                Surface(shape = CircleShape, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(member.initials, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(member.name, fontWeight = FontWeight.SemiBold, color = GroupManageColors.textPrimary)
                    if (isSelf) {
                        Text(
                            " (You)",
                            modifier = Modifier.padding(start = 4.dp),
                            color = GroupManageColors.textMuted,
                        )
                    }
                }
                Text(
                    member.roleLabel,
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    color = GroupManageColors.textSub,
                )
            }

            if (isPending) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp))
            } else if (canManage && !isSelf) {
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Member actions")
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        if (member.role == GroupRole.MEMBER) {
                            DropdownMenuItem(
                                text = { Text("Make Admin") },
                                onClick = { showMenu = false; onChangeRole(GroupRole.ADMIN) },
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Make Member") },
                                onClick = { showMenu = false; onChangeRole(GroupRole.MEMBER) },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Remove", color = GroupManageColors.danger) },
                            onClick = { showMenu = false; onRemoveRequested() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmRemoveDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remove member") },
        text = { Text("Remove $name from this group?") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Remove") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddMembersSheet(
    uiState: GroupManageUiState,
    onQueryChanged: (String) -> Unit,
    onSelect: (Friend) -> Unit,
    onDeselect: (Friend) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text("Add members", fontWeight = FontWeight.Bold)
            Text("Everyone added joins as Member. Promote them from the list afterward.")

            if (uiState.selectedNewMembers.isNotEmpty()) {
                Row(modifier = Modifier.padding(top = 12.dp)) {
                    uiState.selectedNewMembers.forEach { friend ->
                        AssistChip(
                            onClick = { onDeselect(friend) },
                            label = { Text("@${friend.name}") },
                            trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Remove") },
                            modifier = Modifier.padding(end = 6.dp),
                            colors = AssistChipDefaults.assistChipColors(),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = uiState.memberSearchQuery,
                onValueChange = onQueryChanged,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                placeholder = { Text("Search by name...") },
                leadingIcon = {
                    if (uiState.memberSearchLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Filled.Search, contentDescription = null)
                    }
                },
                singleLine = true,
            )

            if (uiState.memberSearchResults.isNotEmpty()) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    uiState.memberSearchResults.forEach { user ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(user) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(shape = CircleShape, modifier = Modifier.size(34.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(user.avatarInitial, fontWeight = FontWeight.Bold)
                                }
                            }
                            Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                Text(user.name, fontWeight = FontWeight.SemiBold)
                                if (!user.fullName.isNullOrEmpty()) Text(user.fullName!!)
                            }
                            Icon(Icons.Filled.Add, contentDescription = null)
                        }
                    }
                }
            }

            Button(
                onClick = onConfirm,
                enabled = !uiState.isAddingMembers && uiState.selectedNewMembers.isNotEmpty(),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = GroupManageColors.accent,
                ),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
            ) {
                if (uiState.isAddingMembers) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp))
                } else {
                    Text(
                        if (uiState.selectedNewMembers.isEmpty()) {
                            "Add to group"
                        } else {
                            "Add ${uiState.selectedNewMembers.size} to group"
                        },
                    )
                }
            }
        }
    }
}
