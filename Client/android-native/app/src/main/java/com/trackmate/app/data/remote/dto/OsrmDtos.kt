package com.trackmate.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Response shape for the public OSRM demo server's `/route/v1/driving/{coords}` endpoint,
 * requested with `overview=full&geometries=geojson` — mirrors what `map_tab.dart`'s
 * `_refreshRoute` parses out of the raw JSON body by hand.
 */
@Serializable
data class OsrmRouteResponse(
    @SerialName("routes") val routes: List<OsrmRoute> = emptyList(),
)

@Serializable
data class OsrmRoute(
    @SerialName("geometry") val geometry: OsrmGeometry,
    @SerialName("distance") val distance: Double,
    @SerialName("duration") val duration: Double,
)

@Serializable
data class OsrmGeometry(
    // GeoJSON coordinates are [longitude, latitude] pairs, per-point.
    @SerialName("coordinates") val coordinates: List<List<Double>> = emptyList(),
)
