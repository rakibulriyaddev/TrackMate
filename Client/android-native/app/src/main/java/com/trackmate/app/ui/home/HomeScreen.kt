package com.trackmate.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDrawerState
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil.compose.SubcomposeAsyncImage
import com.trackmate.app.domain.model.AuthUser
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
 * `home_screen.dart` layout: branded app bar (logo badge + bottom divider) with logout overflow
 * menu, All/Unread pill tabs over the conversation list, per-tile unread badge/chevron + last-
 * message preview + active dot for DM peers, pull-to-refresh, and a gradient FAB opening a
 * compose sheet (new message / new group).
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
    onOpenProfile: () -> Unit,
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
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            HomeDrawerContent(
                user = user,
                onNewConversation = {
                    scope.launch { drawerState.close() }
                    onAddConversation()
                },
                onOpenProfile = {
                    scope.launch { drawerState.close() }
                    onOpenProfile()
                },
                onLogout = {
                    scope.launch { drawerState.close() }
                    viewModel.logout()
                },
            )
        },
    ) {
        Scaffold(
            containerColor = HomeColors.bg,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .shadow(
                                            elevation = 10.dp,
                                            shape = RoundedCornerShape(10.dp),
                                            ambientColor = HomeColors.accent.copy(alpha = 0.3f),
                                            spotColor = HomeColors.accent.copy(alpha = 0.3f),
                                        )
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Brush.linearGradient(listOf(HomeColors.accent, HomeColors.accentDeep))),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("📍", fontSize = 17.sp)
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "TrackMate",
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp,
                                    color = HomeColors.textPrimary,
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = HomeColors.bg,
                            titleContentColor = HomeColors.textPrimary,
                            actionIconContentColor = HomeColors.textSub,
                        ),
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, contentDescription = "Menu")
                            }
                        },
                    )
                    HorizontalDivider(color = HomeColors.border, thickness = 1.dp)
                }
            },
            floatingActionButton = {
                Box(
                    modifier = Modifier
                        .shadow(
                            elevation = 16.dp,
                            shape = RoundedCornerShape(16.dp),
                            ambientColor = HomeColors.accent.copy(alpha = 0.4f),
                            spotColor = HomeColors.accent.copy(alpha = 0.4f),
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(HomeColors.accent, HomeColors.accentDeep))),
                ) {
                    FloatingActionButton(
                        onClick = { showComposeSheet = true },
                        containerColor = Color.Transparent,
                        contentColor = Color.White,
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(26.dp))
                    }
                }
            },
        ) { padding ->
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                HomeTabBar(
                    selectedTab = selectedTab,
                    onSelect = { selectedTab = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp),
                )

                val section = uiState.conversations
                when {
                    section.isLoading && section.data == null -> LoadingState()
                    section.error != null && section.data == null -> ErrorState(onRetry = viewModel::refresh)
                    else -> {
                        val items = section.data.orEmpty()
                        val filtered = if (selectedTab == 1) items.filter { it.hasUnread } else items
                        PullToRefreshBox(
                            isRefreshing = section.isLoading,
                            onRefresh = viewModel::refresh,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            ConversationList(items = filtered, onTap = onOpenConversation)
                        }
                    }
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

/** Home's side navigation drawer — user header, a shortcut into the same "new conversation" flow
 * the FAB opens, a link to the Profile screen, and Logout (moved here from the old `⋮` overflow
 * menu, which is now gone). */
@Composable
private fun HomeDrawerContent(
    user: AuthUser?,
    onNewConversation: () -> Unit,
    onOpenProfile: () -> Unit,
    onLogout: () -> Unit,
) {
    ModalDrawerSheet(drawerContainerColor = HomeColors.surface) {
        Column(modifier = Modifier.fillMaxSize().padding(vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(HomeColors.accent.copy(alpha = 0.1f))
                        .border(1.dp, HomeColors.accent.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = user?.displayName?.trim()?.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = HomeColors.accent,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = user?.displayName.orEmpty(),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HomeColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HorizontalDivider(color = HomeColors.border, thickness = 1.dp)
            Spacer(Modifier.height(8.dp))
            NavigationDrawerItem(
                label = { Text("New Conversation") },
                icon = { Icon(Icons.Outlined.PersonAddAlt1, contentDescription = null) },
                selected = false,
                onClick = onNewConversation,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            NavigationDrawerItem(
                label = { Text("Profile") },
                icon = { Icon(Icons.Default.Person, contentDescription = null) },
                selected = false,
                onClick = onOpenProfile,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            Spacer(Modifier.weight(1f))
            HorizontalDivider(color = HomeColors.border, thickness = 1.dp)
            NavigationDrawerItem(
                label = { Text("Logout", color = HomeColors.danger) },
                icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = HomeColors.danger) },
                selected = false,
                onClick = onLogout,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

/** Ports `home_screen.dart`'s `_SegmentedTabBar` — two pill chips with a gap between them, not a
 * joined Material3 segmented-button bar (whose unselected fill is also the wrong color). */
@Composable
private fun HomeTabBar(selectedTab: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val labels = listOf("All", "Unread")
    Row(modifier = modifier) {
        labels.forEachIndexed { index, label ->
            if (index > 0) Spacer(Modifier.width(8.dp))
            val selected = selectedTab == index
            val containerColor by animateColorAsState(
                if (selected) HomeColors.accent else HomeColors.surface,
                label = "tabBg",
            )
            val contentColor by animateColorAsState(
                if (selected) Color.White else HomeColors.textSub,
                label = "tabFg",
            )
            val borderColor by animateColorAsState(
                if (selected) HomeColors.accent else HomeColors.border,
                label = "tabBorder",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(containerColor)
                    .border(1.dp, borderColor, RoundedCornerShape(20.dp))
                    .clickable(onClick = { onSelect(index) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp,
                    color = contentColor,
                )
            }
        }
    }
}

/** Ports `home_screen.dart`'s `_CreateGroupSheet` — name-only, no member picker at creation time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateGroupSheet(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        containerColor = HomeColors.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(HomeColors.border),
            )
        },
    ) {
        Column(modifier = Modifier.padding(horizontal = 24.dp).imePadding()) {
            Text(
                "Create a group",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                color = HomeColors.textPrimary,
            )
            Spacer(Modifier.height(16.dp))
            TextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                placeholder = { Text("e.g. Weekend Hikers", color = HomeColors.textMuted) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = HomeColors.surface2,
                    unfocusedContainerColor = HomeColors.surface2,
                    focusedIndicatorColor = HomeColors.accent.copy(alpha = 0.5f),
                    unfocusedIndicatorColor = HomeColors.border,
                    cursorColor = HomeColors.accent,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = { if (name.isNotBlank()) onConfirm(name.trim()) },
                ),
            )
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = HomeColors.textSub),
                    border = BorderStroke(1.dp, HomeColors.border),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                ) {
                    Text("Cancel")
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .weight(2f)
                        .shadow(
                            elevation = 12.dp,
                            shape = RoundedCornerShape(12.dp),
                            ambientColor = HomeColors.accent.copy(alpha = 0.35f),
                            spotColor = HomeColors.accent.copy(alpha = 0.35f),
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(HomeColors.accent, HomeColors.accentDeep))),
                ) {
                    Button(
                        onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.White,
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 14.dp),
                    ) {
                        Text("Create Group", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingState() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = HomeColors.accent, strokeWidth = 2.dp)
    }
}

@Composable
private fun ErrorState(onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.WifiOff, contentDescription = null, tint = HomeColors.textMuted, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(12.dp))
            Text(
                "Failed to load",
                color = HomeColors.textSub,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onRetry,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = HomeColors.accent),
                border = BorderStroke(1.dp, HomeColors.accent),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
            ) {
                Text("Retry")
            }
        }
    }
}

@Composable
private fun ConversationList(items: List<Conversation>, onTap: (Conversation) -> Unit) {
    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Nothing here yet", color = HomeColors.textMuted, fontSize = 14.sp)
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
private fun ConversationAvatarInitial(conversation: Conversation) {
    Text(
        text = conversation.avatarInitial,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = HomeColors.accent,
    )
}

@Composable
private fun ConversationTile(conversation: Conversation, onTap: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTap)
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box {
                val avatarRingModifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(HomeColors.accent.copy(alpha = 0.1f))
                    .border(1.dp, HomeColors.accent.copy(alpha = 0.2f), CircleShape)

                if (!conversation.photoUrl.isNullOrEmpty()) {
                    SubcomposeAsyncImage(
                        model = conversation.photoUrl,
                        contentDescription = null,
                        modifier = avatarRingModifier,
                        loading = {},
                        error = {
                            Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                                ConversationAvatarInitial(conversation)
                            }
                        },
                    )
                } else {
                    Box(modifier = avatarRingModifier, contentAlignment = Alignment.Center) {
                        ConversationAvatarInitial(conversation)
                    }
                }
                if (!conversation.isGroup && conversation.isActive) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .align(Alignment.BottomEnd)
                            .offset(x = 1.dp, y = 1.dp)
                            .border(2.dp, Color.White, CircleShape)
                            .background(color = HomeColors.onlineGreen, shape = CircleShape),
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
                    fontSize = 14.sp,
                    fontWeight = if (conversation.hasUnread) FontWeight.Bold else FontWeight.SemiBold,
                    color = HomeColors.textPrimary,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                conversation.lastMessagePreview?.let {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = it,
                        fontSize = 12.sp,
                        color = if (conversation.hasUnread) HomeColors.textSub else HomeColors.textMuted,
                        fontWeight = if (conversation.hasUnread) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = conversation.updatedAt.atZone(ZoneId.systemDefault()).format(timeFormatter),
                    fontSize = 10.5.sp,
                    color = HomeColors.textMuted,
                )
                Spacer(Modifier.height(6.dp))
                if (conversation.hasUnread) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(HomeColors.danger)
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "${conversation.unreadCount}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                } else {
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = HomeColors.textMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .padding(start = 56.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(HomeColors.border),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComposeSheet(
    onDismiss: () -> Unit,
    onNewMessage: () -> Unit,
    onNewGroup: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        containerColor = HomeColors.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(HomeColors.border),
            )
        },
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            ComposeOption(icon = Icons.Outlined.PersonAddAlt1, label = "New message", onClick = onNewMessage)
            ComposeOption(icon = Icons.Outlined.GroupAdd, label = "New group", onClick = onNewGroup)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ComposeOption(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(HomeColors.accent.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = HomeColors.accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = HomeColors.textPrimary)
    }
}
