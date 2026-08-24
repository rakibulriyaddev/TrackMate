package com.trackmate.app.ui.conversation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.SubcomposeAsyncImage
import com.trackmate.app.ui.conversation.map.MapTab
import kotlinx.coroutines.launch

// ─────────────────────────────────────────────
//  Design tokens — mirrors conversation_screen.dart's `_C`
// ─────────────────────────────────────────────
private object ConversationScreenColors {
    val background = Color(0xFFF3F8EC)
    val surface = Color(0xFFFFFFFF)
    val border = Color(0xFFE3EFD3)
    val textPrimary = Color(0xFF173404)
    val textTertiary = Color(0xFF639922)
    val inactiveTab = Color(0xFF639922)
    val iconDefault = Color(0xFF3B6D11)
    val avatarBg = Color(0xFFEAF3DE)
    val avatarGradientStart = Color(0xFF97C459)
    val avatarGradientEnd = Color(0xFF639922)
    val onlineGreen = Color(0xFF4CAF50)
    val offlineGray = Color(0xFFBDBDBD)
    val shadow = Color(0x14173404)
}

/**
 * Real Conversation screen — replaces the Phase 3 stub in `MainActivity`. Hosts the two-tab
 * swipeable shell (`Chat` / `Map`) mirroring `conversation_screen.dart`'s `TabBarView` over
 * `ChatTab`/`MapTab`. `MapTab` (Phase 6) is the real OSMdroid + marker/route overlay port;
 * `ChatTab` is the real REST-only chat from Phase 5.
 *
 * `isGroup`/`groupId` still travel as nav-arg query params (see `MainActivity.Routes`). `title`
 * used to as well, but now prefers [ConversationViewModel.resolvedTitle] — the live
 * conversation-list-driven title, kept fresh the same way `conversation_screen.dart`'s
 * `_resolvedItem` is, falling back to the nav-arg snapshot only until the list resolves.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
    isGroup: Boolean,
    onBack: () -> Unit,
    onManageGroup: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: ConversationViewModel = hiltViewModel(),
) {
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()
    val header by viewModel.headerState.collectAsState()
    val title by viewModel.resolvedTitle.collectAsState()

    // Mirrors the Dart router's redirect guard, which force-kicks the user off this route the
    // moment auth is lost mid-session (e.g. a refresh-token failure) — this screen had no
    // equivalent before, unlike Home's own reactive `user == null -> onLoggedOut()` guard.
    val user by viewModel.user.collectAsState()
    LaunchedEffect(user) {
        if (user == null) onLoggedOut()
    }

    Scaffold(
        containerColor = ConversationScreenColors.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        ConversationAppBarTitle(
                            title = title,
                            isGroup = isGroup,
                            memberCount = header.memberCount,
                            peerPhotoUrl = header.peerPhotoUrl,
                            peerIsActive = header.peerIsActive,
                            distanceLabel = header.distanceLabel,
                        )
                    },
                    navigationIcon = {
                        Box(
                            modifier = Modifier
                                .padding(start = 12.dp)
                                .size(34.dp)
                                .shadow(6.dp, RoundedCornerShape(10.dp), ambientColor = ConversationScreenColors.shadow, spotColor = ConversationScreenColors.shadow)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ConversationScreenColors.surface)
                                .border(1.dp, ConversationScreenColors.border, RoundedCornerShape(10.dp))
                                .clickable(onClick = onBack),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.ArrowBackIosNew,
                                contentDescription = "Back",
                                tint = ConversationScreenColors.iconDefault,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    },
                    actions = {
                        InlineTabToggle(
                            selectedIndex = pagerState.currentPage,
                            onSelect = { index -> scope.launch { pagerState.animateScrollToPage(index) } },
                        )
                        if (isGroup) {
                            IconButton(onClick = onManageGroup) {
                                Icon(
                                    Icons.Outlined.Info,
                                    contentDescription = "Manage group",
                                    tint = ConversationScreenColors.iconDefault,
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = ConversationScreenColors.surface,
                        titleContentColor = ConversationScreenColors.textPrimary,
                    ),
                )
            }
        },
    ) { padding ->
        // Swipe is deliberately disabled — mirrors conversation_screen.dart's `TabBarView`
        // (`physics: const NeverScrollableScrollPhysics()`); the only way to switch tabs is
        // tapping the toggle above.
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) { page ->
            when (page) {
                0 -> ChatTab(
                    conversationId = viewModel.conversationId,
                    isGroup = isGroup,
                    viewModel = viewModel,
                )
                else -> MapTab()
            }
        }
    }
}

/**
 * App-bar title row — mirrors `conversation_screen.dart`'s `_AppBarTitle`: an avatar (group icon,
 * or the DM peer's photo with an active/offline dot) plus the title and a subtitle (member count
 * for a group, distance status for a DM).
 */
@Composable
private fun ConversationAppBarTitle(
    title: String,
    isGroup: Boolean,
    memberCount: Int,
    peerPhotoUrl: String?,
    peerIsActive: Boolean?,
    distanceLabel: String?,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (isGroup) {
            GroupAvatar()
        } else {
            SingleAvatar(photoUrl = peerPhotoUrl, isActive = peerIsActive)
        }
        Column(modifier = Modifier.padding(start = 10.dp)) {
            Text(
                text = title,
                fontFamily = FontFamily.Serif,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
                lineHeight = 20.sp,
                color = ConversationScreenColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = if (isGroup) {
                if (memberCount == 1) "1 member" else "$memberCount members"
            } else {
                distanceLabel
            }
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    letterSpacing = 0.2.sp,
                    color = ConversationScreenColors.textTertiary,
                )
            }
        }
    }
}

private val avatarGradient = Brush.linearGradient(
    listOf(ConversationScreenColors.avatarGradientStart, ConversationScreenColors.avatarGradientEnd),
)

@Composable
private fun GroupAvatar() {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(avatarGradient)
            .border(1.dp, ConversationScreenColors.border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Group, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun PersonFallbackIcon() {
    // 34dp avatar * 0.44 (mirrors `_PersonIcon`'s `size * 0.44`) ≈ 15dp.
    Icon(Icons.Outlined.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
}

@Composable
private fun SingleAvatar(photoUrl: String?, isActive: Boolean?) {
    Box {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(avatarGradient)
                .border(1.dp, ConversationScreenColors.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (!photoUrl.isNullOrEmpty()) {
                SubcomposeAsyncImage(
                    model = photoUrl,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp).clip(CircleShape),
                    loading = {},
                    error = { PersonFallbackIcon() },
                )
            } else {
                PersonFallbackIcon()
            }
        }
        if (isActive != null) {
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(if (isActive) ConversationScreenColors.onlineGreen else ConversationScreenColors.offlineGray)
                    .border(2.dp, ConversationScreenColors.surface, CircleShape),
            )
        }
    }
}

/** Icon-only Chat/Map toggle — mirrors `conversation_screen.dart`'s `_InlineTabToggle`. Not a
 * labeled Material `TabRow`; this is a compact pill living in the app bar's actions row. */
@Composable
private fun InlineTabToggle(selectedIndex: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .padding(3.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ConversationScreenColors.avatarBg),
    ) {
        ToggleIcon(
            icon = Icons.Outlined.ChatBubbleOutline,
            isActive = selectedIndex == 0,
            onTap = { onSelect(0) },
        )
        Spacer(Modifier.width(4.dp))
        ToggleIcon(
            icon = Icons.Outlined.Map,
            isActive = selectedIndex == 1,
            onTap = { onSelect(1) },
        )
    }
}

@Composable
private fun ToggleIcon(icon: ImageVector, isActive: Boolean, onTap: () -> Unit) {
    val bg by animateColorAsState(
        if (isActive) ConversationScreenColors.textPrimary else Color.Transparent,
        label = "toggleBg",
    )
    val fg by animateColorAsState(
        if (isActive) Color.White else ConversationScreenColors.inactiveTab,
        label = "toggleFg",
    )
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onTap),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
    }
}
