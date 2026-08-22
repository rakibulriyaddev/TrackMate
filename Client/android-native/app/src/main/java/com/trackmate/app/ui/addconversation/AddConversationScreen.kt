package com.trackmate.app.ui.addconversation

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
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.trackmate.app.domain.model.Conversation
import com.trackmate.app.domain.model.NearbyUser

// ─────────────────────────────────────────────
//  Design tokens — mirrors add_conversation_screen.dart's `_C`
// ─────────────────────────────────────────────
private object AddConversationColors {
    val bg = Color(0xFFF0F2F5)
    val surface = Color(0xFFFFFFFF)
    val accent = Color(0xFF2C4A8F)
    val textPrimary = Color(0xFF0F1F3D)
    val textSub = Color(0xFF5A6A85)
    val textMuted = Color(0xFFAAB4C8)
}

/**
 * Ports `add_conversation_screen.dart` — a search field for starting a DM by username, plus a
 * "nearby" banner/sheet fed by 30s-polled `GET /api/social/users/nearby`. No group-creation UI
 * here — that's not part of the Dart screen (see `AddConversationViewModel` doc comment).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddConversationScreen(
    onBack: () -> Unit,
    onDmStarted: (Conversation) -> Unit,
    viewModel: AddConversationViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var showNearbySheet by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = AddConversationColors.bg,
        topBar = {
            TopAppBar(
                title = { Text("New Message", color = AddConversationColors.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = AddConversationColors.textPrimary,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AddConversationColors.bg,
                    titleContentColor = AddConversationColors.textPrimary,
                ),
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = uiState.query,
                onValueChange = viewModel::onQueryChanged,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                placeholder = { Text("Search by name...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
            )

            if (uiState.nearbyUsers.isNotEmpty()) {
                NearbyBanner(nearby = uiState.nearbyUsers, onClick = { showNearbySheet = true })
            }

            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    uiState.isSearching -> CenteredProgress()
                    uiState.searchError != null -> CenteredMessage(uiState.searchError!!)
                    uiState.results.isEmpty() -> CenteredMessage(
                        if (uiState.query.isBlank()) "Type a name to search" else "No users found",
                    )
                    else -> LazyColumn(contentPadding = PaddingValues(vertical = 4.dp)) {
                        items(uiState.results, key = { it.id }) { user ->
                            PersonRow(
                                photoUrl = user.photoUrl,
                                initial = user.avatarInitial,
                                title = user.name,
                                subtitle = user.fullName,
                                isBusy = uiState.startingDmForUserId == user.id,
                                onClick = {
                                    viewModel.startDm(user.id) { result -> result.onSuccess(onDmStarted) }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNearbySheet) {
        ModalBottomSheet(
            onDismissRequest = { showNearbySheet = false },
            sheetState = rememberModalBottomSheetState(),
        ) {
            Text(
                text = nearbyCountLabel(uiState.nearbyUsers.size),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                fontWeight = FontWeight.Bold,
            )
            LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(uiState.nearbyUsers, key = { it.id }) { user ->
                    PersonRow(
                        photoUrl = user.photoUrl,
                        initial = user.avatarInitial,
                        title = user.displayName,
                        subtitle = user.distanceLabel,
                        isBusy = uiState.startingDmForUserId == user.id,
                        onClick = {
                            showNearbySheet = false
                            viewModel.startDm(user.id) { result -> result.onSuccess(onDmStarted) }
                        },
                    )
                }
            }
        }
    }
}

private fun nearbyCountLabel(count: Int): String =
    if (count == 1) "1 person near you" else "$count people near you"

@Composable
private fun NearbyBanner(nearby: List<NearbyUser>, onClick: () -> Unit) {
    val closest = nearby.first()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                nearbyCountLabel(nearby.size),
                fontWeight = FontWeight.Bold,
                color = AddConversationColors.textPrimary,
            )
            Text(
                "Closest: ${closest.displayName} · ${closest.distanceLabel}",
                color = AddConversationColors.textSub,
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.NavigateNext,
            contentDescription = null,
            tint = AddConversationColors.textMuted,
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
private fun CenteredMessage(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text)
    }
}

/** Shared row for a person entry — used by search results and the nearby-users sheet. */
@Composable
fun PersonRow(
    photoUrl: String?,
    initial: String,
    title: String,
    subtitle: String?,
    isBusy: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isBusy, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!photoUrl.isNullOrEmpty()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = null,
                modifier = Modifier.size(44.dp).clip(CircleShape),
            )
        } else {
            Surface(shape = CircleShape, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(initial, fontWeight = FontWeight.Bold)
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(title, fontWeight = FontWeight.SemiBold, color = AddConversationColors.textPrimary)
            if (!subtitle.isNullOrEmpty()) {
                Text(subtitle, color = AddConversationColors.textSub)
            }
        }

        if (isBusy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp))
        }
    }
}
