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
import com.trackmate.app.core.util.GeoUtils
import com.trackmate.app.data.repository.RouteRepository
import com.trackmate.app.data.repository.SocialRepository
import com.trackmate.app.domain.model.Group
import com.trackmate.app.domain.model.GroupMember
import com.trackmate.app.ui.auth.AuthStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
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
    data class FitPoints(val points: List<GeoPoint>) : MapCameraEvent()
}

data class MapUiState(
    val group: Group = Group(id = "", name = ""),
    val selected: GroupMember? = null,
    val navTarget: GroupMember? = null,
    val routePoints: List<GeoPoint> = emptyList(),
    val routeDistanceM: Double? = null,
    val routeDurationS: Double? = null,
    val routeLoading: Boolean = false,
    val toastMessage: String? = null,
    val toastVisible: Boolean = false,
) {
    val membersWithLocation: List<GroupMember> get() = group.membersWithLocation
}

/**
 * Ports `map_tab.dart`'s `_MapTabState` — member-location polling, member selection, toasts, and
 * OSRM in-app navigation routing. `conversationId`/`groupId`/`isGroup` are read from the same
 * nav-arg `SavedStateHandle` as [com.trackmate.app.ui.conversation.ConversationViewModel] (both
 * are `hiltViewModel()`-scoped to the same nav back-stack entry).
 *
 * Deviation from the Dart source (documented, not a bug): in `map_tab.dart`, only *group*
 * conversations are polled by this widget — a DM's location is polled by the surrounding
 * `ConversationScreen` (`_fetchDmLocation`, every 30s) and pushed down via `didUpdateWidget`,
 * shared with the app-bar distance subtitle. The native `ConversationScreen.kt` doesn't yet own
 * that shared poll (no app-bar distance subtitle has been ported), so this view model polls
 * `getDmLocation` itself every 30s for DM conversations too — otherwise the map would show a
 * single static snapshot with no live updates. Revisit once/if the app-bar subtitle is ported,
 * to avoid two independent 30s pollers hitting the same endpoint.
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

    private val fusedLocationClient: FusedLocationProviderClient by lazy {
        LocationServices.getFusedLocationProviderClient(appContext)
    }

    val myUserId: String? get() = authStateHolder.user.value?.userId

    private var toastJob: kotlinx.coroutines.Job? = null

    /** The Dhaka fallback used by `map_tab.dart::_initialCenter` when nobody has a location yet. */
    val initialCenter: GeoPoint
        get() {
            val withLoc = _uiState.value.group.members.firstOrNull { it.hasLocation }
            return withLoc?.location?.let { GeoPoint(it.latitude, it.longitude) }
                ?: GeoPoint(23.8103, 90.4125)
        }

    init {
        viewModelScope.launch {
            refreshMembers()
            // Mirrors Timer.periodic — the first tick fires 30s *after* the initial fetch above,
            // not immediately.
            while (isActive) {
                delay(POLL_INTERVAL_MS)
                refreshMembers()
            }
        }
    }

    private suspend fun refreshMembers() {
        try {
            val fresh = when {
                isGroup && groupId.isNotEmpty() -> socialRepository.getGroup(groupId)
                !isGroup && conversationId.isNotEmpty() -> {
                    val members = socialRepository.getDmLocation(conversationId)
                    Group(id = conversationId, name = _uiState.value.group.name, members = members)
                }
                else -> return
            }
            _uiState.update { it.copy(group = fresh) }
            syncNavTarget()
        } catch (_: Exception) {
            // Silently ignore polling errors, matching map_tab.dart::_pollLocations.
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
            showToast(
                if (isMe(member)) {
                    "You haven't shared your location yet"
                } else {
                    "${member.name} hasn't shared their location yet"
                },
            )
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selected = null) }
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
            showToast("$name is no longer sharing their location")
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
            // flaky network doesn't spam toasts every 30s.
            if (fitCamera) {
                stopNavigation()
                showToast("Could not calculate a route")
            }
        }
    }

    // ── Toast ──────────────────────────────────────

    private fun showToast(message: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = message, toastVisible = true) }
        toastJob = viewModelScope.launch {
            delay(2_200)
            _uiState.update { it.copy(toastVisible = false) }
        }
    }

    companion object {
        private const val POLL_INTERVAL_MS = 30_000L
    }
}
