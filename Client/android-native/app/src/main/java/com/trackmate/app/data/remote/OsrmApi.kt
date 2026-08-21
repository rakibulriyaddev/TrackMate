package com.trackmate.app.data.remote

import com.trackmate.app.data.remote.dto.OsrmRouteResponse
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit interface for the public OSRM demo server, mirroring `map_tab.dart::_refreshRoute`'s
 * direct `Dio` GET to `https://router.project-osrm.org/route/v1/driving/{lon,lat};{lon,lat}`.
 * Bound to its own unauthenticated Retrofit instance (see `NetworkModule`'s `@OsrmClient`) —
 * no Bearer header, no 401 retry, matching the Dart client's fresh unshared `Dio()` instance.
 */
interface OsrmApi {

    @GET("route/v1/driving/{coordinates}")
    suspend fun getRoute(
        // Not percent-encoded: OSRM requires the literal "lon,lat;lon,lat" path shape.
        @Path("coordinates", encoded = true) coordinates: String,
        @Query("overview") overview: String = "full",
        @Query("geometries") geometries: String = "geojson",
    ): OsrmRouteResponse
}
