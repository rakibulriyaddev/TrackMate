package com.trackmate.app.ui.groupmanage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.trackmate.app.domain.model.Friend
import com.trackmate.app.domain.model.GroupMember
import com.trackmate.app.domain.model.GroupRole
import kotlinx.coroutines.launch

// ─────────────────────────────────────────────
//  Design tokens — mirrors group_manage_screen.dart's `_K`
// ─────────────────────────────────────────────
private object GroupManageColors {
    val bg = Color(0xFFF0F2F5)
    val surface = Color(0xFFFFFFFF)
    val surface2 = Color(0xFFE8ECF2)
    val border = Color(0xFFD4DAE6)
    val indigo = Color(0xFF2C4A8F)
    val indigoSft = Color(0xFFDDE4F5)
    val gold = Color(0xFF1A306B)
    val goldSft = Color(0xFFD6DDF0)
    val red = Color(0xFFC0392B)
    val redSft = Color(0xFFFCE8E8)
    val textPrimary = Color(0xFF0F1F3D)
    val textSub = Color(0xFF5A6A85)
    val textMut = Color(0xFFAAB4C8)
}

private val avatarPalette = listOf(
    Color(0xFF7B8CDE), Color(0xFFA78BFA), Color(0xFF34D1BF),
    Color(0xFFFFBF47), Color(0xFFFF8FAB), Color(0xFF5BE3A4),
)

/** Mirrors `_MemberCard._avatarColor` — sum of the userId's char codes, mod palette size. */
private fun avatarColorFor(userId: String): Color =
    avatarPalette[userId.sumOf { it.code } % avatarPalette.size]

private fun roleColor(role: GroupRole) = if (role == GroupRole.ADMIN) GroupManageColors.gold else GroupManageColors.indigo
private fun roleSoft(role: GroupRole) = if (role == GroupRole.ADMIN) GroupManageColors.goldSft else GroupManageColors.indigoSft
private val roleIcon = { role: GroupRole -> if (role == GroupRole.ADMIN) Icons.Rounded.Shield else Icons.Rounded.Person }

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
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                groupName,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.4).sp,
                                color = GroupManageColors.textPrimary,
                            )
                            Text(
                                "Manage members",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = GroupManageColors.textSub,
                            )
                        }
                    },
                    navigationIcon = {
                        // No explicit size here — mirrors Flutter's Container, which has no
                        // width/height set either and shrink-wraps tightly around its 15dp icon
                        // (plus a 1px border) rather than sitting in a fixed 34dp box.
                        Box(
                            modifier = Modifier
                                .padding(start = 16.dp, top = 10.dp, bottom = 10.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(GroupManageColors.surface)
                                .border(1.dp, GroupManageColors.border, RoundedCornerShape(10.dp))
                                .clickable(onClick = onBack),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.ArrowBackIosNew,
                                contentDescription = "Back",
                                tint = GroupManageColors.textSub,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = GroupManageColors.bg,
                        titleContentColor = GroupManageColors.textPrimary,
                    ),
                )
                HorizontalDivider(color = GroupManageColors.border, thickness = 1.dp)
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddMembersSheet = true },
                containerColor = GroupManageColors.indigo,
                contentColor = Color.White,
            ) {
                Icon(Icons.Filled.PersonAddAlt1, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    "Add members",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.isLoading && uiState.members.isEmpty() -> CenteredProgress()
                uiState.error != null && uiState.members.isEmpty() -> CenteredError(onRetry = viewModel::load)
                else -> LazyColumn(contentPadding = PaddingValues(16.dp, 20.dp, 16.dp, 100.dp)) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 12.dp),
                        ) {
                            Text(
                                "MEMBERS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.8.sp,
                                color = GroupManageColors.textMut,
                            )
                            Box(
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(GroupManageColors.surface2)
                                    .border(1.dp, GroupManageColors.border, RoundedCornerShape(20.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    "${uiState.members.size}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = GroupManageColors.textSub,
                                )
                            }
                        }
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
        CircularProgressIndicator(color = GroupManageColors.indigo, strokeWidth = 2.dp)
    }
}

@Composable
private fun CenteredError(onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(GroupManageColors.redSft)
                    .border(1.dp, GroupManageColors.red.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = GroupManageColors.red, modifier = Modifier.size(30.dp))
            }
            Text(
                "Failed to load members",
                modifier = Modifier.padding(top = 16.dp, bottom = 12.dp),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = GroupManageColors.textPrimary,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(GroupManageColors.indigoSft)
                    .border(1.dp, GroupManageColors.indigo.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onRetry)
                    .padding(horizontal = 24.dp, vertical = 11.dp),
            ) {
                Text("Try again", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = GroupManageColors.indigo)
            }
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
    val avatarColor = avatarColorFor(member.userId)
    val roleColorValue = roleColor(member.role)
    val roleSoftValue = roleSoft(member.role)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(GroupManageColors.surface)
            .border(1.dp, GroupManageColors.border, RoundedCornerShape(16.dp)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(avatarColor.copy(alpha = 0.12f))
                    .border(1.5.dp, avatarColor.copy(alpha = 0.3f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (!member.photoUrl.isNullOrEmpty()) {
                    SubcomposeAsyncImage(
                        model = member.photoUrl,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(11.5.dp)),
                    ) {
                        if (painter.state is AsyncImagePainter.State.Error) {
                            MemberAvatarInitial(member.name, avatarColor)
                        } else {
                            SubcomposeAsyncImageContent()
                        }
                    }
                } else {
                    MemberAvatarInitial(member.name, avatarColor)
                }
            }

            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        member.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        color = GroupManageColors.textPrimary,
                    )
                    if (isSelf) {
                        Text(
                            "(You)",
                            modifier = Modifier.padding(start = 5.dp),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GroupManageColors.textSub,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Icon(roleIcon(member.role), contentDescription = null, tint = roleColorValue, modifier = Modifier.size(11.dp))
                    Box(
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(roleSoftValue)
                            .border(1.dp, roleColorValue.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            member.roleLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp,
                            color = roleColorValue,
                        )
                    }
                }
            }

            if (isPending) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp))
            } else if (canManage && !isSelf) {
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Rounded.MoreHoriz, contentDescription = "Member actions", tint = GroupManageColors.textSub)
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        shape = RoundedCornerShape(14.dp),
                        containerColor = GroupManageColors.surface,
                        border = BorderStroke(1.dp, GroupManageColors.border),
                    ) {
                        if (member.role == GroupRole.MEMBER) {
                            RoleMenuItem(Icons.Rounded.Shield, "Make Admin", GroupManageColors.gold) {
                                showMenu = false; onChangeRole(GroupRole.ADMIN)
                            }
                        } else {
                            RoleMenuItem(Icons.Rounded.Person, "Make Member", GroupManageColors.indigo) {
                                showMenu = false; onChangeRole(GroupRole.MEMBER)
                            }
                        }
                        HorizontalDivider(color = GroupManageColors.border, thickness = 1.dp)
                        RoleMenuItem(Icons.Rounded.PersonRemove, "Remove", GroupManageColors.red) {
                            showMenu = false; onRemoveRequested()
                        }
                    }
                }
            }
        }
    }
}

/** Mirrors `_popupItem` — icon in a tinted chip, label colored to match (red for Remove). */
@Composable
private fun RoleMenuItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, color: Color, onClick: () -> Unit) {
    DropdownMenuItem(
        onClick = onClick,
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(color.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(15.dp))
                }
                Text(
                    label,
                    modifier = Modifier.padding(start = 10.dp),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = color,
                )
            }
        },
    )
}

@Composable
private fun MemberAvatarInitial(name: String, color: Color) {
    Text(
        if (name.isNotEmpty()) name[0].uppercaseChar().toString() else "?",
        fontSize = 17.sp,
        fontWeight = FontWeight.ExtraBold,
        color = color,
    )
}

@Composable
private fun ConfirmRemoveDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GroupManageColors.surface,
        icon = {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(GroupManageColors.redSft)
                    .border(1.dp, GroupManageColors.red.copy(alpha = 0.3f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PersonRemove, contentDescription = null, tint = GroupManageColors.red, modifier = Modifier.size(26.dp))
            }
        },
        title = {
            Text(
                "Remove member",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp,
                color = GroupManageColors.textPrimary,
            )
        },
        text = {
            Text(
                "Remove $name from this group?",
                fontSize = 13.sp,
                lineHeight = 19.5.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                color = GroupManageColors.textSub,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        // Both buttons live in this one slot as a single full-width 50/50 row — mirrors
        // Flutter's `Row[Expanded(Cancel), gap, Expanded(Remove)]`. AlertDialog's stock
        // confirmButton/dismissButton slots would instead lay out as trailing-aligned,
        // content-hugging buttons, which is a different-looking dialog, not just a style tweak.
        confirmButton = {
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GroupManageColors.surface2)
                        .border(1.dp, GroupManageColors.border, RoundedCornerShape(12.dp))
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Cancel", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = GroupManageColors.textSub)
                }
                Box(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GroupManageColors.redSft)
                        .border(1.dp, GroupManageColors.red.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onConfirm)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Remove", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = GroupManageColors.red)
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AddMembersSheet(
    uiState: GroupManageUiState,
    onQueryChanged: (String) -> Unit,
    onSelect: (Friend) -> Unit,
    onDeselect: (Friend) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        containerColor = GroupManageColors.surface,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
    ) {
        Column(modifier = Modifier.padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 24.dp)) {
            Text(
                "Add members",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp,
                color = GroupManageColors.textPrimary,
            )
            Text(
                "Everyone added joins as Member. Promote them from the list afterward.",
                modifier = Modifier.padding(top = 4.dp),
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = GroupManageColors.textSub,
            )

            if (uiState.selectedNewMembers.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    uiState.selectedNewMembers.forEach { friend ->
                        SelectedMemberChip(friend = friend, onRemove = { onDeselect(friend) })
                    }
                }
            }

            OutlinedTextField(
                value = uiState.memberSearchQuery,
                onValueChange = onQueryChanged,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                placeholder = { Text("Search by name...", color = GroupManageColors.textMut, fontSize = 13.sp) },
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = GroupManageColors.textPrimary),
                leadingIcon = {
                    if (uiState.memberSearchLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.5.dp, color = GroupManageColors.indigo)
                    } else {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = GroupManageColors.textSub, modifier = Modifier.size(17.dp))
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GroupManageColors.surface2,
                    unfocusedContainerColor = GroupManageColors.surface2,
                    focusedBorderColor = GroupManageColors.indigo.copy(alpha = 0.6f),
                    unfocusedBorderColor = GroupManageColors.border,
                    cursorColor = GroupManageColors.indigo,
                ),
            )

            if (uiState.memberSearchResults.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GroupManageColors.surface)
                        .border(1.dp, GroupManageColors.border, RoundedCornerShape(12.dp))
                        .padding(vertical = 6.dp),
                ) {
                    uiState.memberSearchResults.forEachIndexed { index, user ->
                        if (index > 0) HorizontalDivider(color = GroupManageColors.border, thickness = 1.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(user) }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(GroupManageColors.indigoSft)
                                    .border(1.dp, GroupManageColors.indigo.copy(alpha = 0.2f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!user.photoUrl.isNullOrEmpty()) {
                                    SubcomposeAsyncImage(
                                        model = user.photoUrl,
                                        contentDescription = null,
                                        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.5.dp)),
                                    ) {
                                        if (painter.state is AsyncImagePainter.State.Error) {
                                            Text(user.avatarInitial, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = GroupManageColors.indigo)
                                        } else {
                                            SubcomposeAsyncImageContent()
                                        }
                                    }
                                } else {
                                    Text(user.avatarInitial, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = GroupManageColors.indigo)
                                }
                            }
                            Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                Text(user.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = GroupManageColors.textPrimary)
                                if (!user.fullName.isNullOrEmpty()) {
                                    Text(user.fullName!!, fontSize = 11.sp, color = GroupManageColors.textSub)
                                }
                            }
                            Icon(Icons.Filled.AddCircleOutline, contentDescription = null, tint = GroupManageColors.indigo, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }

            val hasSelection = uiState.selectedNewMembers.isNotEmpty()
            Box(
                modifier = Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth()
                    .height(46.dp)
                    .let {
                        if (hasSelection) {
                            it.shadow(
                                elevation = 12.dp,
                                shape = RoundedCornerShape(12.dp),
                                ambientColor = GroupManageColors.indigo.copy(alpha = 0.35f),
                                spotColor = GroupManageColors.indigo.copy(alpha = 0.35f),
                            )
                        } else {
                            it
                        }
                    }
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (hasSelection) {
                            androidx.compose.ui.graphics.Brush.linearGradient(listOf(GroupManageColors.indigo, GroupManageColors.gold))
                        } else {
                            androidx.compose.ui.graphics.Brush.linearGradient(listOf(GroupManageColors.surface2, GroupManageColors.surface2))
                        },
                    )
                    .clickable(enabled = !uiState.isAddingMembers && hasSelection, onClick = onConfirm),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.isAddingMembers) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = null,
                            tint = if (hasSelection) Color.White else GroupManageColors.textMut,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        when {
                            uiState.isAddingMembers -> "Adding..."
                            !hasSelection -> "Add to group"
                            else -> "Add ${uiState.selectedNewMembers.size} to group"
                        },
                        modifier = Modifier.padding(start = 8.dp),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (hasSelection) Color.White else GroupManageColors.textMut,
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedMemberChip(friend: Friend, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(GroupManageColors.indigoSft)
            .border(1.dp, GroupManageColors.indigo.copy(alpha = 0.3f), RoundedCornerShape(50))
            .padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(GroupManageColors.indigo.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            if (!friend.photoUrl.isNullOrEmpty()) {
                SubcomposeAsyncImage(
                    model = friend.photoUrl,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp).clip(CircleShape),
                ) {
                    if (painter.state is AsyncImagePainter.State.Error) {
                        Text(friend.avatarInitial, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = GroupManageColors.indigo)
                    } else {
                        SubcomposeAsyncImageContent()
                    }
                }
            } else {
                Text(friend.avatarInitial, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = GroupManageColors.indigo)
            }
        }
        Text(
            "@${friend.name}",
            modifier = Modifier.padding(start = 6.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = GroupManageColors.indigo,
        )
        Icon(
            Icons.Filled.Close,
            contentDescription = "Remove",
            tint = GroupManageColors.indigo,
            modifier = Modifier
                .padding(start = 4.dp)
                .size(14.dp)
                .clickable(onClick = onRemove),
        )
    }
}
