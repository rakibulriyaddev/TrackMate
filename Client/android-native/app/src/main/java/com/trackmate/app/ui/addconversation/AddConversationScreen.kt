package com.trackmate.app.ui.addconversation

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.trackmate.app.R
import com.trackmate.app.domain.model.Conversation
import com.trackmate.app.domain.model.NearbyUser
import com.trackmate.app.ui.components.TmAvatar
import com.trackmate.app.ui.components.TmEmpty
import com.trackmate.app.ui.components.TmError
import com.trackmate.app.ui.components.TmIconTile
import com.trackmate.app.ui.components.TmListRow
import com.trackmate.app.ui.components.TmLoading
import com.trackmate.app.ui.components.TmSearchField
import com.trackmate.app.ui.components.TmSnackbarHost
import com.trackmate.app.ui.components.TmTextButton
import com.trackmate.app.ui.components.TmTopBar
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme
import kotlinx.coroutines.launch

/**
 * New message: a debounced username search for starting a DM, plus a "nearby" banner/sheet fed
 * by the 30s-polled nearby-users endpoint. The banner is gated on
 * [AddConversationViewModel.locationAvailable]; when location is off an "enable location" prompt
 * takes its place. Group creation lives on Home's compose sheet, not here.
 */
@Composable
fun AddConversationScreen(
    onBack: () -> Unit,
    onDmStarted: (Conversation) -> Unit,
    viewModel: AddConversationViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val locationAvailable by viewModel.locationAvailable.collectAsState()
    val colors = TrackMateTheme.colors
    val context = LocalContext.current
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
                scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.addconv_open_failed)) }
            }
        }
    }

    Scaffold(
        containerColor = colors.bg,
        snackbarHost = { TmSnackbarHost(snackbarHostState) },
        topBar = { TmTopBar(title = stringResource(R.string.addconv_title), onBack = onBack) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TmSearchField(
                value = uiState.query,
                onValueChange = viewModel::onQueryChanged,
                placeholder = stringResource(R.string.addconv_search_hint),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = TmSpacing.gutter, top = TmSpacing.md, end = TmSpacing.gutter),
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

            val phase = when {
                uiState.isSearching -> SearchPhase.Searching
                uiState.searchError != null -> SearchPhase.Error
                uiState.results.isEmpty() && uiState.query.isBlank() -> SearchPhase.Hint
                uiState.results.isEmpty() -> SearchPhase.NoResults
                else -> SearchPhase.Results
            }
            AnimatedContent(
                targetState = phase,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "addConversationState",
                modifier = Modifier.fillMaxSize().padding(top = TmSpacing.sm),
            ) { state ->
                when (state) {
                    SearchPhase.Searching -> TmLoading()
                    SearchPhase.Error -> TmError(
                        onRetry = { viewModel.onQueryChanged(uiState.query) },
                        message = stringResource(R.string.addconv_search_failed),
                    )
                    SearchPhase.Hint -> TmEmpty(
                        icon = Icons.Outlined.PersonSearch,
                        title = stringResource(R.string.addconv_hint_title),
                        body = stringResource(R.string.addconv_hint_body),
                    )
                    SearchPhase.NoResults -> TmEmpty(
                        icon = Icons.Outlined.SearchOff,
                        title = stringResource(R.string.addconv_no_results_title),
                        body = stringResource(R.string.addconv_no_results_body),
                    )
                    SearchPhase.Results -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = TmSpacing.lg),
                    ) {
                        items(uiState.results, key = { it.id }) { user ->
                            PersonRow(
                                photoUrl = user.photoUrl,
                                initial = user.avatarInitial,
                                title = user.name,
                                subtitle = user.fullName,
                                isBusy = uiState.startingDmForUserId == user.id,
                                onClick = { startDm(user.id) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNearbySheet) {
        NearbySheet(
            nearby = uiState.nearbyUsers,
            startingDmForUserId = uiState.startingDmForUserId,
            onSelect = { user ->
                showNearbySheet = false
                startDm(user.id)
            },
            onDismiss = { showNearbySheet = false },
        )
    }
}

private enum class SearchPhase { Searching, Error, Hint, NoResults, Results }

/** Shown in place of the nearby banner while location is unavailable. */
@Composable
private fun LocationPrompt(onEnable: () -> Unit) {
    val colors = TrackMateTheme.colors
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = TmSpacing.gutter, top = TmSpacing.md, end = TmSpacing.gutter)
            .clip(shape)
            .background(colors.surface)
            .border(TmSize.hairline, colors.border, shape)
            .padding(start = TmSpacing.md, top = TmSpacing.sm, bottom = TmSpacing.sm, end = TmSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TmIconTile(Icons.Filled.LocationOff, tint = colors.textMuted, container = colors.surface2)
        Text(
            text = stringResource(R.string.addconv_location_prompt),
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textSecondary,
            modifier = Modifier.weight(1f).padding(horizontal = TmSpacing.md),
        )
        TmTextButton(text = stringResource(R.string.addconv_location_enable), onClick = onEnable)
    }
}

/** Tappable summary of nearby users (count + closest) that opens [NearbySheet]. */
@Composable
private fun NearbyBanner(nearby: List<NearbyUser>, onClick: () -> Unit) {
    val colors = TrackMateTheme.colors
    val shape = MaterialTheme.shapes.medium
    val closest = nearby.first()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = TmSpacing.gutter, top = TmSpacing.md, end = TmSpacing.gutter)
            .clip(shape)
            .background(colors.primarySoft)
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.addconv_cd_show_nearby),
                onClick = onClick,
            )
            .padding(horizontal = TmSpacing.md, vertical = TmSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(colors.primary))
        Column(modifier = Modifier.weight(1f).padding(horizontal = TmSpacing.md)) {
            Text(
                text = pluralStringResource(R.plurals.addconv_nearby_count, nearby.size, nearby.size),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onPrimarySoft,
            )
            Text(
                text = stringResource(R.string.addconv_nearby_closest, closest.displayName, closest.distanceLabel),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.NavigateNext,
            contentDescription = null,
            tint = colors.onPrimarySoft,
            modifier = Modifier.size(TmSize.iconSm),
        )
    }
}

/**
 * Shared row for a person entry — search results and the nearby-users sheet. Shows a spinner
 * while a DM with this person is being opened ([isBusy]), otherwise [trailing] or a chevron.
 */
@Composable
fun PersonRow(
    photoUrl: String?,
    initial: String,
    title: String,
    subtitle: String?,
    isBusy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = TrackMateTheme.colors
    TmListRow(
        modifier = modifier,
        title = title,
        subtitle = subtitle?.takeIf { it.isNotEmpty() },
        onClick = if (isBusy) null else onClick,
        divider = true,
        leading = { TmAvatar(name = title, photoUrl = photoUrl, initial = initial) },
        trailing = {
            when {
                isBusy -> CircularProgressIndicator(
                    color = colors.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(TmSize.iconSm),
                )
                trailing != null -> trailing()
                else -> Icon(
                    Icons.AutoMirrored.Filled.NavigateNext,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(TmSize.iconSm),
                )
            }
        },
    )
}
