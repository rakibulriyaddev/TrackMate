package com.trackmate.app.ui.home

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil.compose.AsyncImage
import com.trackmate.app.domain.model.Conversation
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

// ─────────────────────────────────────────────
//  Design tokens — mirrors home_screen.dart's `_AppColors` as closely as Compose allows
// ─────────────────────────────────────────────
private object HomeColors {
    val bg = Color(0xFFF0F2F5)
    val surface = Color(0xFFFFFFFF)
    val surface2 = Color(0xFFE8ECF2)
    val border = Color(0xFFD4DAE6)
    val accent = Color(0xFF2C4A8F)
    val accentDeep = Color(0xFF1A306B)
    val textPrimary = Color(0xFF0F1F3D)
    val textSub = Color(0xFF5A6A85)
    val textMuted = Color(0xFFAAB4C8)
    val danger = Color(0xFFC0392B)
    val onlineGreen = Color(0xFF4CAF50)
}

/**
 * Real Home screen — replaces the Phase 1 placeholder. Replicates the Dart client's
 * `home_screen.dart` layout: app bar with logout overflow menu, All/Unread segmented
 * tabs over the conversation list, per-tile unread badge + last-message preview +
 * active dot for DM peers, and a FAB opening a compose sheet (new message / new group).
 *
 * Write paths (Phase 3): "New message" opens the real `AddConversationScreen` (search + start
 * DM); "New group" opens a local name-only `CreateGroupSheet` — matching the Dart source, group
 * creation has no member picker at creation time, members are added afterward via Group Manage.
 * Tapping a conversation still navigates to a stub Conversation route (real screen: Phase 4).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onLoggedOut: () -> Unit,
    onOpenConversation: (Conversation) -> Unit,
    onAddConversation: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val user by viewModel.user.collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(user) {
        if (user == null) onLoggedOut()
    }

    // Location permission requests happen on Splash now, before Home is ever reached — mirrors
    // the Dart client, where `home_screen.dart` never requests location permission itself (only
    // `splash_screen.dart`'s blocking gate does; Home just starts the upload service/monitor
    // which are already running app-wide by the time Home is shown). See SplashScreen.kt.

    // Re-pull the conversation list whenever Home comes back to the foreground (e.g. returning
    // from Add Conversation or Group Manage after a mutation) — mirrors the Dart client's habit
    // of eagerly `ref.invalidate(conversationListProvider)` after any write from those screens.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showComposeSheet by remember { mutableStateOf(false) }
    var showCreateGroupSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = HomeColors.bg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "TrackMate",
                        fontWeight = FontWeight.Bold,
                        color = HomeColors.textPrimary,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = HomeColors.bg,
                    titleContentColor = HomeColors.textPrimary,
                    actionIconContentColor = HomeColors.textSub,
                ),
                actions = {
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Logout", color = HomeColors.danger) },
                                leadingIcon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = null,
                                        tint = HomeColors.danger,
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.logout()
                                },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showComposeSheet = true },
                containerColor = HomeColors.accent,
                contentColor = Color.White,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("New")
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                listOf("All", "Unread").forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = HomeColors.accent,
                            activeContentColor = Color.White,
                            inactiveContainerColor = HomeColors.surface2,
                            inactiveContentColor = HomeColors.textSub,
                            activeBorderColor = HomeColors.accent,
                            inactiveBorderColor = HomeColors.border,
                        ),
                    ) {
                        Text(label)
                    }
                }
            }

            val section = uiState.conversations
            when {
                section.isLoading && section.data == null -> LoadingState()
                section.error != null && section.data == null -> ErrorState(onRetry = viewModel::refresh)
                else -> {
                    val items = section.data.orEmpty()
                    val filtered = if (selectedTab == 1) items.filter { it.hasUnread } else items
                    ConversationList(items = filtered, onTap = onOpenConversation)
                }
            }
        }
    }

    if (showComposeSheet) {
        ComposeSheet(
            onDismiss = { showComposeSheet = false },
            onNewMessage = {
                showComposeSheet = false
                onAddConversation()
            },
            onNewGroup = {
                showComposeSheet = false
                showCreateGroupSheet = true
            },
        )
    }

    if (showCreateGroupSheet) {
        CreateGroupSheet(
            onDismiss = { showCreateGroupSheet = false },
            onConfirm = { name ->
                viewModel.createGroup(name) { result ->
                    result.onSuccess { showCreateGroupSheet = false }
                    result.onFailure {
                        scope.launch { snackbarHostState.showSnackbar("Failed to create group") }
                    }
                }
            },
        )
    }
}

/** Ports `home_screen.dart`'s `_CreateGroupSheet` — name-only, no member picker at creation time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateGroupSheet(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState()) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text("Create a group", fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                placeholder = { Text("e.g. Weekend Hikers") },
                singleLine = true,
            )
            Row(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = HomeColors.accent,
                    ),
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                ) {
                    Text("Create Group")
                }
            }
        }
    }
}

@Composable
private fun LoadingState() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun ErrorState(onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.WifiOff, contentDescription = null)
            Text("Failed to load", modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))
            Button(onClick = onRetry) { Text("Retry") }
        }
    }
}

@Composable
private fun ConversationList(items: List<Conversation>, onTap: (Conversation) -> Unit) {
    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Nothing here yet")
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        items(items, key = { it.conversationId }) { item ->
            ConversationTile(conversation = item, onTap = { onTap(item) })
        }
    }
}

private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun ConversationTile(conversation: Conversation, onTap: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTap)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            if (!conversation.photoUrl.isNullOrEmpty()) {
                AsyncImage(
                    model = conversation.photoUrl,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp).clip(CircleShape),
                )
            } else {
                Surface(shape = CircleShape, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(conversation.avatarInitial, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (!conversation.isGroup && conversation.isActive) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .align(Alignment.BottomEnd)
                        .background(color = Color(0xFF4CAF50), shape = CircleShape),
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = conversation.title,
                fontWeight = if (conversation.hasUnread) FontWeight.Bold else FontWeight.SemiBold,
                color = HomeColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            conversation.lastMessagePreview?.let {
                Text(text = it, color = HomeColors.textSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = conversation.updatedAt.atZone(ZoneId.systemDefault()).format(timeFormatter),
                color = HomeColors.textMuted,
            )
            if (conversation.hasUnread) {
                Badge(
                    modifier = Modifier.padding(top = 6.dp),
                    containerColor = HomeColors.danger,
                    contentColor = Color.White,
                ) {
                    Text(
                        text = "${conversation.unreadCount}",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComposeSheet(
    onDismiss: () -> Unit,
    onNewMessage: () -> Unit,
    onNewGroup: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            ComposeOption(label = "New message", onClick = onNewMessage)
            ComposeOption(label = "New group", onClick = onNewGroup)
        }
    }
}

@Composable
private fun ComposeOption(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}
