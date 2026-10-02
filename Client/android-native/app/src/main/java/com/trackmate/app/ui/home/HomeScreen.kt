package com.trackmate.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.MarkChatRead
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.trackmate.app.R
import com.trackmate.app.domain.model.Conversation
import com.trackmate.app.ui.components.TmEmpty
import com.trackmate.app.ui.components.TmError
import com.trackmate.app.ui.components.TmGradientFab
import com.trackmate.app.ui.components.TmLoading
import com.trackmate.app.ui.components.TmLogoutDialog
import com.trackmate.app.ui.components.TmPillTabs
import com.trackmate.app.ui.components.TmSnackbarHost
import com.trackmate.app.ui.components.TmTopBar
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme
import kotlinx.coroutines.launch

/**
 * Home: end-side (right in LTR) drawer, branded top bar, All/Unread pill tabs over the pull-to-refresh conversation
 * list, and a gradient FAB opening the compose sheet (new message / new group). Group creation
 * is name-only; members are added afterward via Group Manage.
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
    val colors = TrackMateTheme.colors
    val context = LocalContext.current

    LaunchedEffect(user) {
        if (user == null) onLoggedOut()
    }

    // Location permission requests happen on Splash, before Home is ever reached. See SplashScreen.kt.

    // Re-pull the conversation list whenever Home comes back to the foreground (e.g. returning
    // from Add Conversation or Group Manage after a mutation).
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
    var creatingGroup by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    // M3's ModalNavigationDrawer only anchors to the start edge, so flip the layout direction
    // around it to slide in from the end, then restore it for the drawer body and the screen.
    val layoutDirection = LocalLayoutDirection.current
    val flippedDirection = if (layoutDirection == LayoutDirection.Ltr) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides flippedDirection) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                HomeDrawerContent(
                    user = user,
                    contentLayoutDirection = layoutDirection,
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
                        showLogoutConfirm = true
                    },
                )
            },
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                Scaffold(
                    containerColor = colors.bg,
                    snackbarHost = { TmSnackbarHost(snackbarHostState) },
                    topBar = {
                        TmTopBar(
                            titleContent = { HomeBrandTitle() },
                            actions = {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(
                                        Icons.Default.Menu,
                                        contentDescription = stringResource(R.string.cd_menu),
                                        tint = colors.textPrimary,
                                    )
                                }
                            },
                        )
                    },
                    floatingActionButton = {
                        TmGradientFab(
                            icon = Icons.Default.Add,
                            contentDescription = stringResource(R.string.home_cd_new_conversation),
                            onClick = { showComposeSheet = true },
                        )
                    },
                ) { padding ->
                    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                        TmPillTabs(
                            labels = listOf(stringResource(R.string.home_tab_all), stringResource(R.string.home_tab_unread)),
                            selectedIndex = selectedTab,
                            onSelect = { selectedTab = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = TmSpacing.gutter, top = TmSpacing.md, end = TmSpacing.gutter, bottom = TmSpacing.xs),
                        )

                        val section = uiState.conversations
                        val phase = when {
                            section.isLoading && section.data == null -> HomePhase.Loading
                            section.error != null && section.data == null -> HomePhase.Error
                            else -> HomePhase.Content
                        }
                        AnimatedContent(
                            targetState = phase,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "homeState",
                        ) { state ->
                            when (state) {
                                HomePhase.Loading -> TmLoading()
                                HomePhase.Error -> TmError(onRetry = viewModel::refresh)
                                HomePhase.Content -> {
                                    val items = section.data.orEmpty()
                                    val showUnread = selectedTab == 1
                                    val filtered = if (showUnread) items.filter { it.hasUnread } else items
                                    PullToRefreshBox(
                                        isRefreshing = section.isLoading,
                                        onRefresh = viewModel::refresh,
                                        modifier = Modifier.fillMaxSize(),
                                    ) {
                                        if (filtered.isEmpty()) {
                                            if (showUnread) {
                                                TmEmpty(
                                                    icon = Icons.Outlined.MarkChatRead,
                                                    title = stringResource(R.string.home_empty_unread_title),
                                                    body = stringResource(R.string.home_empty_unread_body),
                                                )
                                            } else {
                                                TmEmpty(
                                                    icon = Icons.Outlined.ChatBubbleOutline,
                                                    title = stringResource(R.string.home_empty_all_title),
                                                    body = stringResource(R.string.home_empty_all_body),
                                                    actionLabel = stringResource(R.string.home_empty_all_action),
                                                    onAction = { showComposeSheet = true },
                                                )
                                            }
                                        } else {
                                            ConversationList(items = filtered, onTap = onOpenConversation)
                                        }
                                    }
                                }
                            }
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
            creating = creatingGroup,
            onDismiss = { showCreateGroupSheet = false },
            onConfirm = { name ->
                creatingGroup = true
                viewModel.createGroup(name) { result ->
                    creatingGroup = false
                    result.onSuccess { showCreateGroupSheet = false }
                    result.onFailure {
                        scope.launch {
                            snackbarHostState.showSnackbar(context.getString(R.string.home_create_group_failed))
                        }
                    }
                }
            },
        )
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

private enum class HomePhase { Loading, Error, Content }

@Composable
private fun HomeBrandTitle() {
    val colors = TrackMateTheme.colors
    val shape = MaterialTheme.shapes.small
    Box(
        modifier = Modifier
            .size(34.dp)
            .shadow(8.dp, shape, ambientColor = colors.primary.copy(alpha = 0.3f), spotColor = colors.primary.copy(alpha = 0.3f))
            .clip(shape)
            .background(colors.primaryGradient),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Default.LocationOn, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(20.dp))
    }
    Spacer(Modifier.width(TmSpacing.md))
    Text(
        stringResource(R.string.app_name),
        style = MaterialTheme.typography.titleLarge,
        color = colors.textPrimary,
    )
}

@Composable
private fun ConversationList(items: List<Conversation>, onTap: (Conversation) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // Leave room under the last tile for the FAB.
        contentPadding = PaddingValues(top = TmSpacing.xs, bottom = 96.dp),
    ) {
        items(items, key = { it.conversationId }) { item ->
            ConversationTile(
                conversation = item,
                onTap = { onTap(item) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}
