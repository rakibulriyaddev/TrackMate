package com.trackmate.app.ui.conversation.map

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.trackmate.app.ui.components.TmLoading
import com.trackmate.app.ui.components.TmSnackbarHost
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.gestures.RotationGestureOverlay

private const val CAMERA_ANIM_MS = 600L

/** Marker photos are drawn at ≤44dp; fetch at roughly that many pixels, not full size. */
private const val MARKER_PHOTO_PX = 160

/**
 * Map tab: osmdroid map with member pins, a pulsing "me" dot and the OSRM navigation route;
 * member-count chip, nav banner and refresh-error banner on top; camera buttons and the member
 * bottom sheet below; loading overlay until the first fetch lands.
 *
 * `conversationId`/`groupId`/`isGroup` are read by [MapViewModel] from the same nav-arg
 * `SavedStateHandle` this composable's call site is scoped to (see `ConversationScreen.kt`).
 */
@Composable
fun MapTab(viewModel: MapViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val colors = TrackMateTheme.colors
    val context = LocalContext.current
    val density = LocalDensity.current
    val myUserId = viewModel.myUserId
    val members = uiState.group.members
    val withLocation = uiState.membersWithLocation

    val mapView = remember { mutableStateOf<MapView?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    var sheetHeightPx by remember { mutableIntStateOf(0) }
    var topChromeHeightPx by remember { mutableIntStateOf(0) }

    // ── Avatar photos for member pins ───────────
    // osmdroid markers need a synchronously-available Drawable, so each distinct photoUrl is
    // prefetched once via Coil and kept here; a new entry changes the overlay model below.
    val avatarBitmaps = remember { mutableStateMapOf<String, Bitmap>() }
    val photoUrls = withLocation.mapNotNull { it.photoUrl }.distinct()
    LaunchedEffect(photoUrls) {
        photoUrls.forEach { url ->
            if (avatarBitmaps.containsKey(url)) return@forEach
            launch {
                val result = context.imageLoader.execute(
                    ImageRequest.Builder(context)
                        .data(url)
                        .size(MARKER_PHOTO_PX)
                        .allowHardware(false)
                        .build(),
                )
                val drawable = (result as? SuccessResult)?.drawable
                if (drawable is BitmapDrawable) avatarBitmaps[url] = drawable.bitmap
            }
        }
    }

    // ── "Me" pulse ──────────────────────────────
    // Only MeMarkerOverlay.draw() and the snapshotFlow below read this — never composition or
    // the AndroidView update block — so each animation frame is a MapView redraw, not a
    // recomposition + overlay rebuild.
    val pulseTransition = rememberInfiniteTransition(label = "me_pulse")
    val pulseScale = pulseTransition.animateFloat(
        initialValue = 0.82f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "me_pulse_scale",
    )
    val overlayController = remember { MapOverlayController(pulse = { pulseScale.value }) }
    val showsMe = withLocation.any { it.userId == myUserId }
    LaunchedEffect(showsMe) {
        if (!showsMe) return@LaunchedEffect
        snapshotFlow { pulseScale.value }.collect { mapView.value?.invalidate() }
    }

    val latestWithLocation by rememberUpdatedState(withLocation)
    SideEffect {
        overlayController.onMemberTap = { userId ->
            latestWithLocation.firstOrNull { it.userId == userId }?.let(viewModel::selectMember)
        }
    }

    // ── MapView lifecycle ───────────────────────
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.value?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.value?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // ── Camera commands from the view model ────────
    LaunchedEffect(Unit) {
        viewModel.cameraEvents.collect { event ->
            val view = mapView.value ?: return@collect
            when (event) {
                is MapCameraEvent.MoveTo -> view.controller.animateTo(event.point, event.zoom, CAMERA_ANIM_MS)
                is MapCameraEvent.FitPoints -> {
                    val side = with(density) { TmSpacing.xxxl.roundToPx() }
                    val gap = with(density) { TmSpacing.lg.roundToPx() }
                    view.fitPoints(
                        points = event.points,
                        insets = MapInsetsPx(
                            left = side,
                            top = topChromeHeightPx + gap,
                            right = side,
                            bottom = sheetHeightPx + gap,
                        ),
                        maxZoom = event.maxZoom,
                    )
                }
            }
        }
    }

    // ── Transient messages ──────────────────────
    LaunchedEffect(Unit) {
        viewModel.messages.collectLatest { snackbarHostState.showSnackbar(it) }
    }

    // Data-driven overlay inputs; MapOverlayController.sync no-ops while this stays equal.
    val palette = remember(colors) { MapPalette.from(colors) }
    val selectedId = uiState.selected?.userId
    val overlayModel = MapOverlayModel(
        route = uiState.routePoints,
        markers = withLocation.map { member ->
            MemberMarkerModel(
                member = member,
                isMe = member.userId == myUserId,
                isSelected = member.userId == selectedId,
                avatarFill = colors.avatarColorFor(member.userId).toArgb(),
                photo = member.photoUrl?.let { avatarBitmaps[it] },
            )
        },
        palette = palette,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                MapView(ctx).apply {
                    // Lifetime is managed explicitly (onRelease below), not on window detach.
                    setDestroyMode(false)
                    // Built-in Mapnik (standard OSM) — free and keyless.
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                    overlays.add(RotationGestureOverlay(this).apply { isEnabled = true })
                    overlays.add(
                        MapEventsOverlay(
                            object : MapEventsReceiver {
                                override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                                    viewModel.clearSelection()
                                    return false
                                }

                                override fun longPressHelper(p: GeoPoint?): Boolean = false
                            },
                        ),
                    )
                    controller.setZoom(13.5)
                    controller.setCenter(viewModel.initialCenter)
                    mapView.value = this
                }
            },
            update = { view -> overlayController.sync(view, overlayModel) },
            onRelease = { view ->
                overlayController.release(view)
                view.onDetach()
                if (mapView.value === view) mapView.value = null
            },
        )

        // ── Top chrome: count chip, nav banner, error banner ──
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .onSizeChanged { topChromeHeightPx = it.height }
                .padding(horizontal = TmSpacing.gutter, vertical = TmSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TmSpacing.sm),
        ) {
            MapCountChip(total = members.size, withLocation = withLocation.size)

            val navTarget = uiState.navTarget
            if (navTarget != null) {
                MapNavBanner(
                    targetName = navTarget.name,
                    loading = uiState.routeLoading,
                    distanceM = uiState.routeDistanceM,
                    durationS = uiState.routeDurationS,
                    onStop = viewModel::stopNavigation,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            val error = uiState.error
            if (error != null) {
                MapErrorBanner(message = error, onRetry = viewModel::retry, modifier = Modifier.fillMaxWidth())
            }
        }

        // ── Empty state (only once loading has finished cleanly) ──
        if (!uiState.isLoading && uiState.error == null && withLocation.isEmpty()) {
            MapNoLocationsCard(modifier = Modifier.align(Alignment.Center))
        }

        val sheetHeight = with(density) { sheetHeightPx.toDp() }

        // ── Camera buttons, just above the sheet ──
        MapCameraButtons(
            onRecenter = viewModel::recenterOnMe,
            onFitEveryone = viewModel::fitEveryone,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = TmSpacing.gutter, bottom = sheetHeight + TmSpacing.md),
        )

        // ── Bottom sheet ────────────────────────
        // Resolve the selection against the latest poll so the detail row's distance stays fresh.
        val selected = uiState.selected?.let { s -> members.firstOrNull { it.userId == s.userId } ?: s }
        val navTarget = uiState.navTarget
        val isNavigating = selected != null && navTarget?.userId == selected.userId
        val onNavigate: (() -> Unit)? = if (selected != null && !viewModel.isMe(selected) && selected.hasLocation) {
            {
                if (isNavigating) viewModel.stopNavigation() else viewModel.startNavigation(selected)
            }
        } else {
            null
        }
        MapBottomSheet(
            members = members,
            myUserId = myUserId,
            selected = selected,
            onMemberTap = viewModel::selectMember,
            distanceLabelFor = viewModel::distanceLabelFor,
            isNavigating = isNavigating,
            onNavigate = onNavigate,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { sheetHeightPx = it.height },
        )

        // ── Snackbar, above the sheet ───────────
        TmSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = TmSpacing.gutter, end = TmSpacing.gutter, bottom = sheetHeight + TmSpacing.md),
        )

        // ── First-load overlay ──────────────────
        if (uiState.isLoading) {
            TmLoading(modifier = Modifier.background(colors.bg.copy(alpha = 0.7f)))
        }
    }
}
