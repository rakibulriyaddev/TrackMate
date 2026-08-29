package com.trackmate.app.ui.conversation.map

import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.view.MotionEvent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.trackmate.app.domain.model.GroupMember
import kotlinx.coroutines.launch
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.gestures.RotationGestureOverlay
import kotlin.math.roundToLong

/**
 * Ports `map_tab.dart`'s `MapTab` — OSMdroid map with member markers, an OSRM in-app navigation
 * route overlay, a member-count chip, a nav banner, a "no locations shared" empty state, a
 * toast, and a bottom sheet with a selected-member detail row + horizontal avatar list.
 *
 * `conversationId`/`groupId`/`isGroup` are read by [MapViewModel] from the same nav-arg
 * `SavedStateHandle` this composable's call site is scoped to (see `ConversationScreen.kt`).
 */
@Composable
fun MapTab(viewModel: MapViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val myUserId = viewModel.myUserId
    val members = uiState.group.members
    val withLocation = uiState.membersWithLocation

    val mapView = remember { mutableStateOf<MapView?>(null) }

    // Avatar bitmaps for member pins, keyed by photoUrl — mirrors `map_tab.dart`'s `_UserMarker`
    // showing the member's real photo (`Image.network`) instead of initials-only. osmdroid
    // markers need a synchronously-available `Drawable`, so each distinct photoUrl among the
    // currently-visible members is prefetched here via Coil's `ImageLoader.execute` (suspend)
    // and cached in this map; the `update` block below re-runs (and rebuilds marker icons in
    // place) whenever this state changes, same as any other Compose state read there.
    val avatarBitmaps = remember { mutableStateMapOf<String, android.graphics.Bitmap>() }
    val context = LocalContext.current
    LaunchedEffect(withLocation.mapNotNull { it.photoUrl }.distinct()) {
        withLocation.mapNotNull { it.photoUrl }.distinct().forEach { url ->
            if (avatarBitmaps.containsKey(url)) return@forEach
            launch {
                val result = context.imageLoader.execute(
                    ImageRequest.Builder(context).data(url).allowHardware(false).build(),
                )
                if (result is SuccessResult) {
                    val drawable = result.drawable
                    if (drawable is android.graphics.drawable.BitmapDrawable) {
                        avatarBitmaps[url] = drawable.bitmap
                    }
                }
            }
        }
    }

    val pulseAnim = rememberInfiniteTransition(label = "me_pulse")
    val pulseScale by pulseAnim.animateFloat(
        initialValue = 0.82f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "me_pulse_scale",
    )

    // ── Camera commands from the view model ────────
    LaunchedEffect(Unit) {
        viewModel.cameraEvents.collect { event ->
            val view = mapView.value ?: return@collect
            when (event) {
                is MapCameraEvent.MoveTo -> {
                    view.controller.animateTo(event.point)
                    view.controller.setZoom(event.zoom)
                }
                is MapCameraEvent.FitPoints -> {
                    val box = org.osmdroid.util.BoundingBox.fromGeoPoints(event.points)
                    // Mirrors map_tab.dart's asymmetric CameraFit padding (48/120/48/240) —
                    // clears the nav banner (top) and bottom sheet, not just a uniform margin.
                    // osmdroid's zoomToBoundingBox only takes one uniform border, so fit with the
                    // smaller left/right value first, then shift the resulting center by the
                    // top/bottom difference converted to pixels at the now-settled zoom.
                    view.zoomToBoundingBox(box, false, 48)
                    view.post {
                        val density = view.context.resources.displayMetrics.density
                        val shiftPx = ((240 - 120) / 2f) * density
                        val proj = view.projection
                        val centerPx = proj.toPixels(view.mapCenter, null)
                        val shiftedCenter = proj.fromPixels(centerPx.x, (centerPx.y + shiftPx).toInt())
                        view.controller.setCenter(shiftedCenter)
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                MapView(context).apply {
                    // CartoDB Voyager (`map_tab.dart`'s tile source) now gates its raster tiles
                    // behind an API key — every tile came back as a rejection watermark instead
                    // of imagery. Switched to osmdroid's built-in Mapnik (standard OSM), free and
                    // keyless.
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
            update = { view ->
                // Rebuild the marker/route overlays from scratch on every state change — simplest
                // way to stay correct given osmdroid has no declarative diffing, at the cost of
                // recreating bitmaps each tick (acceptable at these member-list sizes).
                val keep = view.overlays.take(2) // RotationGestureOverlay + MapEventsOverlay
                view.overlays.clear()
                view.overlays.addAll(keep)

                if (uiState.routePoints.size >= 2) {
                    val outline = Polyline(view).apply {
                        setPoints(uiState.routePoints)
                        outlinePaint.color = AndroidColor.WHITE
                        outlinePaint.strokeWidth = 9f * view.context.resources.displayMetrics.density
                        outlinePaint.strokeCap = Paint.Cap.ROUND
                        outlinePaint.strokeJoin = Paint.Join.ROUND
                    }
                    view.overlays.add(outline)
                    val line = Polyline(view).apply {
                        setPoints(uiState.routePoints)
                        outlinePaint.color = AndroidColor.parseColor("#111111")
                        outlinePaint.strokeWidth = 5f * view.context.resources.displayMetrics.density
                        outlinePaint.strokeCap = Paint.Cap.ROUND
                        outlinePaint.strokeJoin = Paint.Join.ROUND
                    }
                    view.overlays.add(line)
                }

                withLocation.forEach { member ->
                    val isMe = member.userId == myUserId
                    val location = member.location ?: return@forEach
                    val point = GeoPoint(location.latitude, location.longitude)
                    if (isMe) {
                        view.overlays.add(MeMarkerOverlay(point, pulseScale) { viewModel.selectMember(member) })
                    } else {
                        val isSelected = uiState.selected?.userId == member.userId
                        val marker = Marker(view)
                        marker.position = point
                        marker.setAnchor(Marker.ANCHOR_CENTER, MapMarkerRenderer.anchorYFraction(isSelected))
                        val photoBitmap = member.photoUrl?.let { avatarBitmaps[it] }
                        marker.icon = BitmapDrawable(
                            view.context.resources,
                            MapMarkerRenderer.createUserMarkerBitmap(view.context, member, isSelected, photoBitmap),
                        )
                        marker.setOnMarkerClickListener { _, _ -> viewModel.selectMember(member); true }
                        view.overlays.add(marker)
                    }
                }

                view.invalidate()
            },
        )

        // ── Top-left: member count chip ─────────
        MemberCountChip(
            total = members.size,
            withLocation = withLocation.size,
            modifier = Modifier.align(Alignment.TopStart).padding(top = 16.dp, start = 16.dp),
        )

        // ── Navigation banner ───────────────────
        val navTarget = uiState.navTarget
        if (navTarget != null) {
            NavBanner(
                targetName = navTarget.name,
                loading = uiState.routeLoading,
                distanceM = uiState.routeDistanceM,
                durationS = uiState.routeDurationS,
                onStop = { viewModel.stopNavigation() },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(top = 64.dp, start = 16.dp, end = 16.dp),
            )
        }

        // ── No location empty state ─────────────
        if (withLocation.isEmpty()) {
            NoLocationOverlay(modifier = Modifier.align(Alignment.Center))
        }

        // ── Toast — just above bottom sheet ────
        if (uiState.toastMessage != null) {
            Toast(
                message = uiState.toastMessage.orEmpty(),
                visible = uiState.toastVisible,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 140.dp),
            )
        }

        // ── Bottom sheet ────────────────────────
        val selected = uiState.selected
        val isNavigating = selected != null && navTarget?.userId == selected.userId
        val onNavigate: (() -> Unit)? = if (selected != null && !viewModel.isMe(selected) && selected.hasLocation) {
            {
                if (navTarget?.userId == selected.userId) {
                    viewModel.stopNavigation()
                } else {
                    viewModel.startNavigation(selected)
                }
            }
        } else {
            null
        }
        MapBottomSheet(
            members = members,
            myUserId = myUserId,
            selected = selected,
            onMemberTap = { viewModel.selectMember(it) },
            distanceLabelFor = { viewModel.distanceLabelFor(it) },
            isNavigating = isNavigating,
            onNavigate = onNavigate,
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(),
        )
    }
}

/** Custom overlay for the pulsing black "me" dot — mirrors `map_tab.dart`'s `_MeMarker`. */
private class MeMarkerOverlay(
    private val point: GeoPoint,
    private val pulseScale: Float,
    private val onTap: () -> Unit,
) : Overlay() {
    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow) return
        val density = mapView.context.resources.displayMetrics.density
        val p = mapView.projection.toPixels(point, null)
        val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.argb(0x1F, 0x11, 0x11, 0x11) }
        canvas.drawCircle(p.x.toFloat(), p.y.toFloat(), 22f * density * pulseScale, pulsePaint)
        // Mirrors _MeMarker's BoxShadow(color: 0x33000000, blurRadius: 6, offset: (0, 2)). A real
        // Paint.setShadowLayer/BlurMaskFilter blur silently no-ops on osmdroid's hardware-
        // accelerated Canvas (a well-known Android limitation — it only works on a
        // software-rendered layer), so this uses a RadialGradient shader instead: gradients (unlike
        // mask filters) render correctly under hardware acceleration and produce a genuinely
        // soft-edged falloff rather than a hard-edged low-alpha circle.
        val shadowCenterY = p.y.toFloat() + 2f * density
        val shadowRadius = 10f * density + 6f * density
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(
                p.x.toFloat(),
                shadowCenterY,
                shadowRadius,
                intArrayOf(AndroidColor.argb(0x33, 0, 0, 0), AndroidColor.argb(0, 0, 0, 0)),
                floatArrayOf(0f, 1f),
                android.graphics.Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(p.x.toFloat(), shadowCenterY, shadowRadius, shadowPaint)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#111111") }
        canvas.drawCircle(p.x.toFloat(), p.y.toFloat(), 10f * density, fillPaint)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * density
        }
        canvas.drawCircle(p.x.toFloat(), p.y.toFloat(), 10f * density - 1.25f * density, borderPaint)
    }

    override fun onSingleTapConfirmed(e: MotionEvent, mapView: MapView): Boolean {
        val density = mapView.context.resources.displayMetrics.density
        val p = mapView.projection.toPixels(point, null)
        val dx = e.x - p.x
        val dy = e.y - p.y
        val hitRadius = 28f * density
        if (dx * dx + dy * dy <= hitRadius * hitRadius) {
            onTap()
            return true
        }
        return false
    }
}

// ─────────────────────────────────────────────
//  Member Count Chip
// ─────────────────────────────────────────────
@Composable
private fun MemberCountChip(total: Int, withLocation: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MapColors.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MapColors.border),
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.People, contentDescription = null, tint = MapColors.iconDefault, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "$withLocation / $total on map",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MapColors.textPrimary,
            )
        }
    }
}

// ─────────────────────────────────────────────
//  Nav Banner
// ─────────────────────────────────────────────
private fun fmtDistance(m: Double): String =
    if (m < 1000) "${m.roundToLong()} m" else "%.1f km".format(m / 1000)

private fun fmtDuration(s: Double): String {
    val min = kotlin.math.ceil(s / 60).toLong()
    if (min < 60) return "$min min"
    return "${min / 60} hr ${min % 60} min"
}

@Composable
private fun NavBanner(
    targetName: String,
    loading: Boolean,
    distanceM: Double?,
    durationS: Double?,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val subtitle = when {
        loading -> "Finding route…"
        distanceM == null || durationS == null -> "Route unavailable"
        else -> "${fmtDistance(distanceM)} · ${fmtDuration(durationS)}"
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MapColors.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MapColors.border),
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 10.dp, end = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).background(MapColors.navBtnBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Navigation, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "To $targetName",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MapColors.textPrimary,
                )
                Text(subtitle, fontSize = 11.5.sp, color = MapColors.textSecondary)
            }
            IconButton(onClick = onStop) {
                Icon(Icons.Rounded.Close, contentDescription = "Stop navigation", tint = MapColors.iconDefault, modifier = Modifier.size(18.dp))
            }
        }
    }
}

// ─────────────────────────────────────────────
//  No Location Overlay
// ─────────────────────────────────────────────
@Composable
private fun NoLocationOverlay(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MapColors.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MapColors.border),
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.LocationOff, contentDescription = null, tint = MapColors.iconSubtle, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("No locations shared yet", fontSize = 13.sp, color = MapColors.textSecondary)
        }
    }
}

// ─────────────────────────────────────────────
//  Toast
// ─────────────────────────────────────────────
@Composable
private fun Toast(message: String, visible: Boolean, modifier: Modifier = Modifier) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        // Mirrors map_tab.dart's explicit AnimatedOpacity(200ms) + AnimatedSlide from
        // Offset(0, 0.3) with Curves.easeOut — a rise-and-fade-in, not Compose's default
        // fade+expand.
        enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)) +
            androidx.compose.animation.slideInVertically(
                animationSpec = androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.LinearOutSlowInEasing),
                initialOffsetY = { (it * 0.3f).toInt() },
            ),
        exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(200)) +
            androidx.compose.animation.slideOutVertically(
                animationSpec = androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.LinearOutSlowInEasing),
                targetOffsetY = { (it * 0.3f).toInt() },
            ),
    ) {
        Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF111111), shadowElevation = 6.dp) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.LocationOff, contentDescription = null, tint = Color(0xFFAAAAAA), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(8.dp))
                Text(message, fontSize = 13.sp, color = Color.White)
            }
        }
    }
}

// ─────────────────────────────────────────────
//  Bottom Sheet
// ─────────────────────────────────────────────
@Composable
private fun MapBottomSheet(
    members: List<GroupMember>,
    myUserId: String?,
    selected: GroupMember?,
    onMemberTap: (GroupMember) -> Unit,
    distanceLabelFor: (GroupMember) -> String?,
    isNavigating: Boolean,
    onNavigate: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val showDetail = selected != null && selected.userId != myUserId && selected.hasLocation

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = MapColors.surface,
        shadowElevation = 10.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 3.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MapColors.sheetHandle),
            )

            if (showDetail && selected != null) {
                SelectedMemberRow(member = selected, isNavigating = isNavigating, onNavigate = onNavigate)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(1.dp)
                        .background(MapColors.divider),
                )
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth().height(100.dp),
                contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 8.dp),
            ) {
                items(members, key = { it.userId }) { member ->
                    val isMe = member.userId == myUserId
                    AvatarChip(
                        member = member,
                        isMe = isMe,
                        isSelected = selected?.userId == member.userId,
                        distanceLabel = if (isMe) null else distanceLabelFor(member),
                        onTap = { onMemberTap(member) },
                    )
                }
            }

            // windowInsetsPadding must be OUTER (applied first) so it adds space around the
            // fixed 8dp box rather than being squeezed to redistribute within an already-capped
            // 8dp total — mirrors Dart's additive `MediaQuery.padding.bottom + 8`.
            Spacer(
                Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(8.dp),
            )
        }
    }
}

@Composable
private fun AvatarInitial(initials: String, isSelected: Boolean, fontSize: androidx.compose.ui.unit.TextUnit = 15.sp) {
    Text(
        initials,
        fontSize = fontSize,
        fontWeight = FontWeight.SemiBold,
        color = if (isSelected) Color.White else MapColors.textPrimary,
    )
}

@Composable
private fun MemberAvatar(member: GroupMember, size: androidx.compose.ui.unit.Dp, isSelected: Boolean) {
    Box(contentAlignment = Alignment.Center) {
        if (!member.photoUrl.isNullOrEmpty()) {
            // SubcomposeAsyncImage (not AsyncImage) so a failed load can fall back to the
            // initials composable — mirrors _SelectedMemberRow/_AvatarChip's `errorBuilder`.
            SubcomposeAsyncImage(
                model = member.photoUrl,
                contentDescription = null,
                modifier = Modifier.size(size).clip(CircleShape),
            ) {
                val state = painter.state
                if (state is AsyncImagePainter.State.Error) {
                    AvatarInitial(member.initials, isSelected)
                } else {
                    SubcomposeAsyncImageContent()
                }
            }
        } else {
            AvatarInitial(member.initials, isSelected)
        }
    }
}

// ─────────────────────────────────────────────
//  Selected Member Row
// ─────────────────────────────────────────────
@Composable
private fun SelectedMemberRow(member: GroupMember, isNavigating: Boolean, onNavigate: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MapColors.background)
                .border(1.dp, MapColors.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            MemberAvatar(member, 40.dp, isSelected = false)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            member.name,
            modifier = Modifier.weight(1f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MapColors.textPrimary,
        )
        if (onNavigate != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(MapColors.navBtnBg)
                    .clickable(onClick = onNavigate)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (isNavigating) Icons.Rounded.Close else Icons.Rounded.Navigation,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    if (isNavigating) "Stop" else "Navigate",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                )
            }
        }
    }
}

// ─────────────────────────────────────────────
//  Avatar Chip (bottom scroll)
// ─────────────────────────────────────────────
@Composable
private fun AvatarChip(
    member: GroupMember,
    isMe: Boolean,
    isSelected: Boolean,
    distanceLabel: String?,
    onTap: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(end = 14.dp).clickable(onClick = onTap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(44.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Circular clip lives on this inner box, not the outer one — the status dot below
            // is aligned BottomEnd against the *outer* box, i.e. into the bounding square's
            // corner, which a circular clip on that same box would cut almost entirely away
            // (the inscribed circle doesn't reach its bounding square's corners).
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(if (isSelected) MapColors.textPrimary else MapColors.background)
                    .border(if (isSelected) 2.dp else 1.dp, if (isSelected) MapColors.textPrimary else MapColors.border, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                MemberAvatar(member, 44.dp, isSelected)
            }
            if (member.hasLocation) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (member.isActive) MapColors.onlineGreen else MapColors.offlineGray)
                        .border(1.5.dp, MapColors.surface, CircleShape),
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            if (isMe) "You" else member.name,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isSelected) MapColors.textPrimary else MapColors.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (distanceLabel != null) {
            Text(
                distanceLabel,
                fontSize = 9.sp,
                color = if (isSelected) MapColors.textSecondary else MapColors.textTertiary,
            )
        }
    }
}
