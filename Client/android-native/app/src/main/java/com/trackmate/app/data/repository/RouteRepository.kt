package com.trackmate.app.data.repository

import com.trackmate.app.data.remote.OsrmApi
import org.osmdroid.util.GeoPoint
import javax.inject.Inject
import javax.inject.Singleton

/** A driving route between two points, as returned by OSRM. */
data class RouteResult(
    val points: List<GeoPoint>,
    val distanceMeters: Double,
    val durationSeconds: Double,
)

/**
 * Wraps [OsrmApi] for in-app navigation routing. Mirrors `map_tab.dart::_refreshRoute`'s direct
 * OSRM call — same public demo server, same `overview=full&geometries=geojson` params.
 */
@Singleton
class RouteRepository @Inject constructor(
    private val osrmApi: OsrmApi,
) {
    suspend fun getRoute(from: GeoPoint, to: GeoPoint): RouteResult {
        val coordinates = "${from.longitude},${from.latitude};${to.longitude},${to.latitude}"
        val response = osrmApi.getRoute(coordinates)
        val route = response.routes.firstOrNull() ?: throw IllegalStateException("no route")
        val points = route.geometry.coordinates.map { c -> GeoPoint(c[1], c[0]) }
        return RouteResult(
            points = points,
            distanceMeters = route.distance,
            durationSeconds = route.duration,
        )
    }
}
