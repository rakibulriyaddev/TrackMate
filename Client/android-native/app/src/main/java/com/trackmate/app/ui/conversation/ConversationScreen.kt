package com.trackmate.app.ui.conversation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import com.trackmate.app.R
import com.trackmate.app.domain.model.ChatMessage
import com.trackmate.app.ui.components.TmAvatar
import com.trackmate.app.ui.components.TmTopBar
import com.trackmate.app.ui.conversation.map.MapTab
import com.trackmate.app.ui.theme.TmShapes
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme
import kotlinx.coroutines.launch

/**
 * Conversation shell: top bar (avatar, live title, member count / distance subtitle, Chat/Map
 * toggle, group-manage action) over a two-page pager hosting [ChatTab] and [MapTab].
 *
 * `isGroup`/`groupId` travel as nav-arg query params (see `MainActivity.Routes`); the title
 * prefers [ConversationViewModel.resolvedTitle] — the live conversation-list entry — falling back
 * to the nav-arg snapshot only until the list resolves.
 *
 * The Scaffold's content insets are zeroed: the top bar handles the status bar itself, and each
 * tab handles the bottom (ChatTab's composer pads for gesture nav + IME, MapTab pads its own
 * bottom strip), so the map can draw edge-to-edge behind the navigation bar.
 */
@Composable
fun ConversationScreen(
    isGroup: Boolean,
    onBack: () -> Unit,
    onManageGroup: () -> Unit,
    onLoggedOut: () -> Unit,
    onOpenThread: (ChatMessage) -> Unit,
    viewModel: ConversationViewModel = hiltViewModel(),
) {
    val colors = TrackMateTheme.colors
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()
    val header by viewModel.headerState.collectAsState()
    val title by viewModel.resolvedTitle.collectAsState()

    // Force-close this route the moment auth is lost mid-session (e.g. a refresh-token failure),
    // same as Home's reactive `user == null -> onLoggedOut()` guard.
    val user by viewModel.user.collectAsState()
    LaunchedEffect(user) {
        if (user == null) onLoggedOut()
    }

    Scaffold(
        containerColor = colors.bg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TmTopBar(
                onBack = onBack,
                titleContent = {
                    ConversationTitle(
                        title = title,
                        isGroup = isGroup,
                        memberCount = header.memberCount,
                        peerPhotoUrl = header.peerPhotoUrl,
                        peerIsActive = header.peerIsActive,
                        distanceLabel = header.distanceLabel,
                    )
                },
                actions = {
                    ChatMapToggle(
                        selectedIndex = pagerState.currentPage,
                        onSelect = { index -> scope.launch { pagerState.animateScrollToPage(index) } },
                    )
                    if (isGroup) {
                        IconButton(onClick = onManageGroup) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = stringResource(R.string.conv_cd_manage_group),
                                tint = colors.textPrimary,
                            )
                        }
                    } else {
                        Spacer(Modifier.width(TmSpacing.sm))
                    }
                },
            )
        },
    ) { padding ->
        // Swipe is deliberately disabled — the map consumes horizontal drags, and chat rows use
        // them for swipe-to-reply; the toggle above is the only way to switch tabs.
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) { page ->
            when (page) {
                0 -> ChatTab(
                    conversationId = viewModel.conversationId,
                    isGroup = isGroup,
                    onOpenThread = onOpenThread,
                    viewModel = viewModel,
                )
                else -> MapTab()
            }
        }
    }
}

/**
 * Top-bar title: avatar (the DM peer's photo with a presence dot, or the group's initial) plus
 * the title and a subtitle — member count for a group, distance status for a DM.
 */
@Composable
private fun ConversationTitle(
    title: String,
    isGroup: Boolean,
    memberCount: Int,
    peerPhotoUrl: String?,
    peerIsActive: Boolean?,
    distanceLabel: String?,
) {
    val colors = TrackMateTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        TmAvatar(
            name = title,
            photoUrl = if (isGroup) null else peerPhotoUrl,
            size = TmSize.avatarSm,
            online = if (isGroup) null else peerIsActive,
        )
        Column(modifier = Modifier.padding(start = TmSpacing.md)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = if (isGroup) {
                pluralStringResource(R.plurals.conv_member_count, memberCount, memberCount)
            } else {
                distanceLabel
            }
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Icon-only Chat/Map segmented toggle living in the top bar's actions. Each segment is a 48dp
 * tab-role target with its own label; the selected one gets a brand-filled indicator.
 */
@Composable
private fun ChatMapToggle(selectedIndex: Int, onSelect: (Int) -> Unit) {
    val colors = TrackMateTheme.colors
    Row(
        modifier = Modifier
            .clip(TmShapes.pill)
            .background(colors.surface2)
            .selectableGroup(),
    ) {
        ToggleSegment(
            icon = Icons.Outlined.ChatBubbleOutline,
            label = stringResource(R.string.conv_tab_chat),
            selected = selectedIndex == 0,
            onClick = { onSelect(0) },
        )
        ToggleSegment(
            icon = Icons.Outlined.Map,
            label = stringResource(R.string.conv_tab_map),
            selected = selectedIndex == 1,
            onClick = { onSelect(1) },
        )
    }
}

@Composable
private fun ToggleSegment(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = TrackMateTheme.colors
    val bg by animateColorAsState(if (selected) colors.primary else Color.Transparent, label = "toggleBg")
    val fg by animateColorAsState(if (selected) colors.onPrimary else colors.textSecondary, label = "toggleFg")
    Box(
        modifier = Modifier
            .size(TmSize.minTouch)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(TmSize.avatarSm)
                .clip(CircleShape)
                .background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(TmSize.iconSm))
        }
    }
}
