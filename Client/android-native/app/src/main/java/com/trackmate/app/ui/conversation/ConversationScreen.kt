package com.trackmate.app.ui.conversation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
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
}

/**
 * Real Conversation screen — replaces the Phase 3 stub in `MainActivity`. Hosts the two-tab
 * swipeable shell (`Chat` / `Map`) mirroring `conversation_screen.dart`'s `TabBarView` over
 * `ChatTab`/`MapTab`. `MapTab` (Phase 6) is the real OSMdroid + marker/route overlay port;
 * `ChatTab` is the real REST-only chat from Phase 5.
 *
 * `title`/`isGroup`/`groupId` still travel as nav-arg query params (see `MainActivity.Routes`),
 * same as the Phase 3 stub — the live conversation-list-driven title/photo/distance subtitle
 * from the Dart source's `_resolvedItem` is Phase 5+ scope (needs the conversation list's
 * SignalR-kept-fresh data); this phase keeps the simpler nav-arg title, matching the stub it
 * replaces.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
    title: String,
    isGroup: Boolean,
    onBack: () -> Unit,
    onManageGroup: () -> Unit,
    viewModel: ConversationViewModel = hiltViewModel(),
) {
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()
    val tabTitles = listOf("Chat", "Map")

    Scaffold(
        containerColor = ConversationScreenColors.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            title,
                            fontWeight = FontWeight.SemiBold,
                            color = ConversationScreenColors.textPrimary,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = ConversationScreenColors.textPrimary,
                            )
                        }
                    },
                    actions = {
                        if (isGroup) {
                            IconButton(onClick = onManageGroup) {
                                Icon(
                                    Icons.Filled.Settings,
                                    contentDescription = "Manage group",
                                    tint = ConversationScreenColors.textPrimary,
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = ConversationScreenColors.background,
                        titleContentColor = ConversationScreenColors.textPrimary,
                    ),
                )
                TabRow(
                    selectedTabIndex = pagerState.currentPage,
                    containerColor = ConversationScreenColors.background,
                    contentColor = ConversationScreenColors.textTertiary,
                ) {
                    tabTitles.forEachIndexed { index, label ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                            text = { Text(label) },
                            selectedContentColor = ConversationScreenColors.textPrimary,
                            unselectedContentColor = ConversationScreenColors.inactiveTab,
                            icon = {
                                if (index == 1) Icon(Icons.Filled.Map, contentDescription = null)
                            },
                        )
                    }
                }
            }
        },
    ) { padding ->
        HorizontalPager(
            state = pagerState,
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
