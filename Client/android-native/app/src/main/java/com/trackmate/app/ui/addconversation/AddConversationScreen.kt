package com.trackmate.app.ui.addconversation

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.trackmate.app.domain.model.Conversation
import com.trackmate.app.domain.model.NearbyUser
import kotlinx.coroutines.launch

// ─────────────────────────────────────────────
//  Design tokens — mirrors add_conversation_screen.dart's `_C`
// ─────────────────────────────────────────────
private object AddConversationColors {
    val bg = Color(0xFFF0F2F5)
    val surface = Color(0xFFFFFFFF)
    val surface2 = Color(0xFFE8ECF2)
    val border = Color(0xFFD4DAE6)
    val accent = Color(0xFF2C4A8F)
    val textPrimary = Color(0xFF0F1F3D)
    val textSub = Color(0xFF5A6A85)
    val textMuted = Color(0xFFAAB4C8)
}

/**
 * Ports `add_conversation_screen.dart` — a search field for starting a DM by username, plus a
 * "nearby" banner/sheet fed by 30s-polled `GET /api/social/users/nearby`, gated on
 * [AddConversationViewModel.locationAvailable] (mirrors `locationAvailableNotifier`) with an
 * "enable location" prompt shown in its place when location is off. No group-creation UI here —
 * that's not part of the Dart screen (see `AddConversationViewModel` doc comment).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddConversationScreen(
    onBack: () -> Unit,
    onDmStarted: (Conversation) -> Unit,
    viewModel: AddConversationViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val locationAvailable by viewModel.locationAvailable.collectAsState()
    var showNearbySheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val locationSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { viewModel.recheckLocation() }

    fun startDm(userId: String) {
        viewModel.startDm(userId) { result ->
            result.onSuccess(onDmStarted)
            result.onFailure {
                scope.launch { snackbarHostState.showSnackbar("Could not open conversation") }
            }
        }
    }

    Scaffold(
        containerColor = AddConversationColors.bg,
        snackbarHost = { SnackbarHost(snackbarHostState, modifier = Modifier.padding(16.dp)) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            "New Message",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                            color = AddConversationColors.textPrimary,
                        )
                    },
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
                HorizontalDivider(color = AddConversationColors.border, thickness = 1.dp)
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = uiState.query,
                onValueChange = viewModel::onQueryChanged,
                modifier = Modifier.fillMaxWidth().padding(16.dp, 14.dp, 16.dp, 0.dp),
                placeholder = { Text("Search by name...", color = AddConversationColors.textMuted, fontSize = 14.sp) },
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, color = AddConversationColors.textPrimary),
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AddConversationColors.textMuted, modifier = Modifier.size(20.dp)) },
                singleLine = true,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = AddConversationColors.surface,
                    unfocusedContainerColor = AddConversationColors.surface,
                    focusedBorderColor = AddConversationColors.accent.copy(alpha = 0.5f),
                    unfocusedBorderColor = AddConversationColors.border,
                    cursorColor = AddConversationColors.accent,
                ),
            )

            if (!locationAvailable) {
                LocationPrompt(
                    onEnable = {
                        locationSettingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    },
                )
            } else if (uiState.nearbyUsers.isNotEmpty()) {
                NearbyBanner(nearby = uiState.nearbyUsers, onClick = { showNearbySheet = true })
            }

            Box(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
                when {
                    uiState.isSearching -> CenteredProgress()
                    uiState.searchError != null -> CenteredMessage(uiState.searchError!!)
                    uiState.results.isEmpty() -> CenteredMessage(
                        if (uiState.query.isBlank()) "Type a name to search" else "No users found",
                    )
                    else -> LazyColumn(contentPadding = PaddingValues(vertical = 0.dp)) {
                        items(uiState.results, key = { it.id }) { user ->
                            PersonRow(
                                photoUrl = user.photoUrl,
                                initial = user.avatarInitial,
                                title = user.name,
                                subtitle = user.fullName,
                                isBusy = uiState.startingDmForUserId == user.id,
                                onClick = { startDm(user.id) },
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
            containerColor = AddConversationColors.surface,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
                        .background(AddConversationColors.border),
                )
            },
        ) {
            Text(
                text = nearbyCountLabel(uiState.nearbyUsers.size),
                modifier = Modifier.padding(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 8.dp),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = AddConversationColors.textPrimary,
            )
            LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(uiState.nearbyUsers, key = { it.id }) { user ->
                    PersonRow(
                        photoUrl = user.photoUrl,
                        initial = user.avatarInitial,
                        title = user.displayName,
                        subtitle = user.distanceLabel,
                        isBusy = uiState.startingDmForUserId == user.id,
                        trailing = { DistancePill(user.distanceLabel) },
                        onClick = {
                            showNearbySheet = false
                            startDm(user.id)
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
private fun LocationPrompt(onEnable: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp, 12.dp, 16.dp, 0.dp)
            .border(1.dp, AddConversationColors.border, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                .background(AddConversationColors.surface2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.LocationOff, contentDescription = null, tint = AddConversationColors.textMuted, modifier = Modifier.size(16.dp))
        }
        Text(
            "Allow location \"all the time\" to see who's nearby",
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = AddConversationColors.textSub,
        )
        TextButton(onClick = onEnable) {
            Text("Enable", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = AddConversationColors.accent)
        }
    }
}

@Composable
private fun CenteredProgress() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = AddConversationColors.accent, strokeWidth = 2.dp)
    }
}

@Composable
private fun CenteredMessage(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = AddConversationColors.textMuted, fontSize = 14.sp)
    }
}

@Composable
private fun NearbyBanner(nearby: List<NearbyUser>, onClick: () -> Unit) {
    val closest = nearby.first()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp, 12.dp, 16.dp, 0.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .background(AddConversationColors.accent.copy(alpha = 0.08f))
            .border(1.dp, AddConversationColors.accent.copy(alpha = 0.25f), androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(AddConversationColors.accent),
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(
                nearbyCountLabel(nearby.size),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = AddConversationColors.accent,
            )
            Text(
                "Closest: ${closest.displayName} · ${closest.distanceLabel}",
                fontSize = 11.sp,
                color = AddConversationColors.textSub,
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.NavigateNext,
            contentDescription = null,
            tint = AddConversationColors.accent,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun DistancePill(label: String) {
    Box(
        modifier = Modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(999.dp))
            .background(AddConversationColors.accent.copy(alpha = 0.1f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = AddConversationColors.accent)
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
    trailing: (@Composable () -> Unit)? = null,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isBusy, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                    .background(AddConversationColors.accent.copy(alpha = 0.1f))
                    .border(1.dp, AddConversationColors.accent.copy(alpha = 0.2f), androidx.compose.foundation.shape.RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (!photoUrl.isNullOrEmpty()) {
                    SubcomposeAsyncImage(
                        model = photoUrl,
                        contentDescription = null,
                        modifier = Modifier.size(46.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.5.dp)),
                    ) {
                        if (painter.state is AsyncImagePainter.State.Error) {
                            Text(initial, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AddConversationColors.accent)
                        } else {
                            SubcomposeAsyncImageContent()
                        }
                    }
                } else {
                    Text(initial, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AddConversationColors.accent)
                }
            }

            Column(
                modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AddConversationColors.textPrimary)
                if (!subtitle.isNullOrEmpty()) {
                    Text(subtitle, fontSize = 12.sp, color = AddConversationColors.textSub)
                }
            }

            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = AddConversationColors.accent, strokeWidth = 2.dp)
            } else if (trailing != null) {
                trailing()
            } else {
                Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = null, tint = AddConversationColors.textMuted, modifier = Modifier.size(18.dp))
            }
        }
        HorizontalDivider(color = AddConversationColors.border, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
    }
}
