package com.trackmate.app.ui.conversation.map

import android.annotation.SuppressLint
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.trackmate.app.R
import com.trackmate.app.core.util.GeoUtils
import com.trackmate.app.data.repository.RouteRepository
import com.trackmate.app.data.repository.SocialRepository
import com.trackmate.app.domain.model.Group
import com.trackmate.app.domain.model.GroupMember
import com.trackmate.app.ui.auth.AuthStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import org.osmdroid.util.GeoPoint
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** One-shot camera commands the Composable side consumes to drive the underlying `MapView`. */
sealed class MapCameraEvent {
    data class MoveTo(val point: GeoPoint, val zoom: Double) : MapCameraEvent()

    /** Fit [points] inside the area not covered by the map chrome, never zooming past [maxZoom]. */
    data class FitPoints(val points: List<GeoPoint>, val maxZoom: Double = MapCameraEvent.MAX_FIT_ZOOM) : MapCameraEvent()

    companion object {
        const val MAX_FIT_ZOOM = 17.0
    }
}

data class MapUiState(
    val group: Group = Group(id = "", name = ""),
    /** True until the first member fetch has finished (successfully or not). */
    val isLoading: Boolean = true,
    /** Set when the latest fetch failed; the last good [group] stays visible underneath. */
    val error: String? = null,
    val selected: GroupMember? = null,
    val navTarget: GroupMember? = null,
    val routePoints: List<GeoPoint> = emptyList(),
    val routeDistanceM: Double? = null,
    val routeDurationS: Double? = null,
    val routeLoading: Boolean = false,
) {
    val membersWithLocation: List<GroupMember> get() = group.membersWithLocation
}

/**
 * Map tab state: member-location polling (30s), selection, transient messages, camera commands,
 * and OSRM in-app navigation routing. `conversationId`/`groupId`/`isGroup` come from the same
 * nav-arg `SavedStateHandle` as [com.trackmate.app.ui.conversation.ConversationViewModel].
 *
 * DMs are polled here too (`getDmLocation`), since `ConversationScreen` doesn't own a shared
 * location poll — if it ever does, drop this one to avoid two 30s pollers on the same endpoint.
 */
@HiltViewModel
class MapViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val socialRepository: SocialRepository,
    private val routeRepository: RouteRepository,
    private val authStateHolder: AuthStateHolder,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    val conversationId: String = savedStateHandle.get<String>("conversationId").orEmpty()
    val groupId: String = savedStateHandle.get<String>("groupId").orEmpty()
    val isGroup: Boolean = savedStateHandle.get<Boolean>("isGroup") ?: false

    private val _uiState = MutableStateFlow(
        MapUiState(group = Group(id = conversationId, name = "")),
    )
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    private val _cameraEvents = MutableSharedFlow<MapCameraEvent>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val cameraEvents: SharedFlow<MapCameraEvent> = _cameraEvents.asSharedFlow()

    private val _messages = MutableSharedFlow<String>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Transient snackbar messages ("X hasn't shared their location yet", route failures…). */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val fusedLocationClient: FusedLocationProviderClient by lazy {
        LocationServices.getFusedLocationProviderClient(appContext)
    }

    val myUserId: String? get() = authStateHolder.user.value?.userId

    private var pollJob: Job? = null

    /** Whether the camera has been framed on the members once — done after the first fetch with locations. */
    private var framedInitial = false

    /** Camera start point before any data arrives: first member with a location, else Dhaka. */
    val initialCenter: GeoPoint
        get() {
            val withLoc = _uiState.value.group.members.firstOrNull { it.hasLocation }
            return withLoc?.location?.let { GeoPoint(it.latitude, it.longitude) }
                ?: GeoPoint(23.8103, 90.4125)
        }

    init {
        startPolling()
    }

    /** Fetch now, then every [POLL_INTERVAL_MS]. Restarting resets the cadence. */
    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            refreshMembers()
            while (isActive) {
                delay(POLL_INTERVAL_MS)
                refreshMembers()
            }
        }
    }

    /** Re-fetch immediately after a failure (the error banner's Retry). */
    fun retry() {
        _uiState.update { it.copy(error = null) }
        startPolling()
    }

    private suspend fun refreshMembers() {
        try {
            val fresh = when {
                isGroup && groupId.isNotEmpty() -> socialRepository.getGroup(groupId)
                !isGroup && conversationId.isNotEmpty() -> {
                    val members = socialRepository.getDmLocation(conversationId)
                    Group(id = conversationId, name = _uiState.value.group.name, members = members)
                }
                else -> {
                    _uiState.update { it.copy(isLoading = false) }
                    return
                }
            }
            _uiState.update { it.copy(group = fresh, isLoading = false, error = null) }
            syncNavTarget()
            if (!framedInitial && fresh.membersWithLocation.isNotEmpty()) {
                framedInitial = true
                frameMembers(fresh.membersWithLocation)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _uiState.update {
                it.copy(isLoading = false, error = appContext.getString(R.string.map_error_refresh))
            }
        }
    }

    fun isMe(member: GroupMember): Boolean = member.userId == myUserId

    fun selectMember(member: GroupMember) {
        _uiState.update { it.copy(selected = member) }
        val location = member.location
        if (location != null) {
            viewModelScope.launch {
                _cameraEvents.emit(MapCameraEvent.MoveTo(GeoPoint(location.latitude, location.longitude), 15.5))
            }
        } else {
            showMessage(
                if (isMe(member)) {
                    appContext.getString(R.string.map_toast_me_no_location)
                } else {
                    appContext.getString(R.string.map_toast_member_no_location, member.name)
                },
            )
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selected = null) }
    }

    /** Animate to my last uploaded location, or explain why there's nothing to center on. */
    fun recenterOnMe() {
        val mine = _uiState.value.group.members.firstOrNull { it.userId == myUserId }?.location
        if (mine == null) {
            showMessage(appContext.getString(R.string.map_toast_my_location_unknown))
            return
        }
        viewModelScope.launch {
            _cameraEvents.emit(MapCameraEvent.MoveTo(GeoPoint(mine.latitude, mine.longitude), 16.0))
        }
    }

    /** Fit every member with a location on screen (just centers when there's only one). */
    fun fitEveryone() {
        val withLocation = _uiState.value.membersWithLocation
        if (withLocation.isEmpty()) {
            showMessage(appContext.getString(R.string.map_empty_no_locations))
            return
        }
        frameMembers(withLocation)
    }

    private fun frameMembers(members: List<GroupMember>) {
        val points = members.mapNotNull { m -> m.location?.let { GeoPoint(it.latitude, it.longitude) } }
        val distinct = points.distinctBy { it.latitude to it.longitude }
        viewModelScope.launch {
            when {
                distinct.isEmpty() -> Unit
                distinct.size == 1 -> _cameraEvents.emit(MapCameraEvent.MoveTo(distinct.first(), 15.5))
                else -> _cameraEvents.emit(MapCameraEvent.FitPoints(distinct))
            }
        }
    }

    fun distanceLabelFor(member: GroupMember): String? {
        val mine = _uiState.value.group.members.firstOrNull { it.userId == myUserId && it.hasLocation }
            ?.location ?: return null
        val theirs = member.location ?: return null
        val meters = GeoUtils.haversineMeters(mine.latitude, mine.longitude, theirs.latitude, theirs.longitude)
        return GeoUtils.formatDistanceStatus(meters, isActive = member.isActive, updatedAt = theirs.updatedAt)
    }

    // ── In-app navigation ─────────────────────────

    fun startNavigation(member: GroupMember) {
        if (!member.hasLocation) return
        _uiState.update {
            it.copy(
                navTarget = member,
                routePoints = emptyList(),
                routeDistanceM = null,
                routeDurationS = null,
                routeLoading = true,
            )
        }
        viewModelScope.launch { refreshRoute(fitCamera = true) }
    }

    fun stopNavigation() {
        _uiState.update {
            it.copy(
                navTarget = null,
                routePoints = emptyList(),
                routeDistanceM = null,
                routeDurationS = null,
                routeLoading = false,
            )
        }
    }

    /** Re-points [MapUiState.navTarget] at the freshly polled member and redraws the route. */
    private fun syncNavTarget() {
        val target = _uiState.value.navTarget ?: return
        val fresh = _uiState.value.group.members.firstOrNull { it.userId == target.userId }
        if (fresh == null || !fresh.hasLocation) {
            val name = target.name
            stopNavigation()
            showMessage(appContext.getString(R.string.map_toast_member_stopped_sharing, name))
            return
        }
        _uiState.update { it.copy(navTarget = fresh) }
        viewModelScope.launch { refreshRoute() }
    }

    /** Own position for routing — live GPS fix first, last uploaded location as fallback. */
    @SuppressLint("MissingPermission")
    private suspend fun myPosition(): GeoPoint? {
        try {
            val location = withTimeout(8_000) {
                suspendCancellableCoroutine { cont ->
                    val request = CurrentLocationRequest.Builder()
                        .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                        .build()
                    fusedLocationClient.getCurrentLocation(request, null)
                        .addOnSuccessListener { loc ->
                            if (loc != null) cont.resume(loc) else cont.resumeWithException(IllegalStateException("no fix"))
                        }
                        .addOnFailureListener { e -> cont.resumeWithException(e) }
                }
            }
            return GeoPoint(location.latitude, location.longitude)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            val me = _uiState.value.group.members.firstOrNull { it.userId == myUserId && it.hasLocation }
                ?: return null
            val loc = me.location ?: return null
            return GeoPoint(loc.latitude, loc.longitude)
        }
    }

    private suspend fun refreshRoute(fitCamera: Boolean = false) {
        val target = _uiState.value.navTarget ?: return
        val targetLocation = target.location ?: return

        try {
            val from = myPosition() ?: throw IllegalStateException("own position unavailable")
            val to = GeoPoint(targetLocation.latitude, targetLocation.longitude)
            val result = routeRepository.getRoute(from, to)

            // Bail if navigation was cancelled or retargeted mid-fetch.
            if (_uiState.value.navTarget?.userId != target.userId) return

            _uiState.update {
                it.copy(
                    routePoints = result.points,
                    routeDistanceM = result.distanceMeters,
                    routeDurationS = result.durationSeconds,
                    routeLoading = false,
                )
            }

            if (fitCamera && result.points.size >= 2) {
                _cameraEvents.emit(MapCameraEvent.FitPoints(result.points))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (_uiState.value.navTarget?.userId != target.userId) return
            _uiState.update { it.copy(routeLoading = false) }
            // Only surface the error on the initial tap — silent on background refreshes so a
            // flaky network doesn't spam a message every 30s.
            if (fitCamera) {
                stopNavigation()
                showMessage(appContext.getString(R.string.map_toast_route_failed))
            }
        }
    }

    private fun showMessage(message: String) {
        _messages.tryEmit(message)
    }

    companion object {
        private const val POLL_INTERVAL_MS = 30_000L
    }
}
