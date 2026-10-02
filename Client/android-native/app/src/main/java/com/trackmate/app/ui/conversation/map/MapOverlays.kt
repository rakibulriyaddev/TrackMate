package com.trackmate.app.ui.conversation.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.view.MotionEvent
import com.trackmate.app.domain.model.GroupMember
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.TilesOverlay

/** One member pin as the map should draw it. Equality drives [MapOverlayController]'s diffing. */
internal data class MemberMarkerModel(
    val member: GroupMember,
    val isMe: Boolean,
    val isSelected: Boolean,
    val avatarFill: Int,
    /** Prefetched photo; compared by identity (Bitmap doesn't override equals). */
    val photo: Bitmap?,
)

/** Everything the data-driven overlays depend on. */
internal data class MapOverlayModel(
    val route: List<GeoPoint>,
    val markers: List<MemberMarkerModel>,
    val palette: MapPalette,
)

/** Pixel insets of map chrome (top bar chips, bottom sheet) that camera fits should avoid. */
internal data class MapInsetsPx(val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * Owns the route + member overlays on one [MapView]. [sync] is cheap to call on every
 * recomposition: it no-ops unless the [MapOverlayModel] actually changed, and reuses cached marker
 * icons for members whose look didn't change. The pulsing "me" dot animates by redraw only (its
 * overlay reads [pulse] in `draw`), never by rebuilding overlays.
 */
internal class MapOverlayController(private val pulse: () -> Float) {

    /** Called with the tapped member's userId; reassigned by the screen so it never goes stale. */
    var onMemberTap: (String) -> Unit = {}

    private var boundView: MapView? = null
    private var applied: MapOverlayModel? = null
    private val dynamic = ArrayList<Overlay>()

    private data class IconKey(
        val userId: String,
        val initials: String,
        val isSelected: Boolean,
        val hasLocation: Boolean,
        val isActive: Boolean,
        val avatarFill: Int,
        val photo: Bitmap?,
    )

    private var iconPalette: MapPalette? = null
    private val iconCache = HashMap<IconKey, BitmapDrawable>()

    fun sync(view: MapView, model: MapOverlayModel) {
        if (view !== boundView) {
            // A fresh MapView (e.g. after release/recreate) — nothing of ours is on it yet.
            dynamic.clear()
            iconCache.clear()
            applied = null
            boundView = view
        }
        if (model == applied) return

        if (applied?.palette != model.palette) applyTiles(view, model.palette)
        if (iconPalette != model.palette) {
            iconCache.clear()
            iconPalette = model.palette
        }

        view.overlays.removeAll(dynamic.toSet())
        dynamic.clear()

        val density = view.context.resources.displayMetrics.density
        if (model.route.size >= 2) {
            dynamic += routePolyline(view, model.route, model.palette.surface, 9f * density)
            dynamic += routePolyline(view, model.route, model.palette.primary, 5f * density)
        }

        val usedKeys = HashSet<IconKey>()
        // Others first so the "me" dot draws on top of nearby pins.
        model.markers.filter { !it.isMe }.forEach { m ->
            val location = m.member.location ?: return@forEach
            val key = IconKey(
                userId = m.member.userId,
                initials = m.member.initials,
                isSelected = m.isSelected,
                hasLocation = m.member.hasLocation,
                isActive = m.member.isActive,
                avatarFill = m.avatarFill,
                photo = m.photo,
            )
            usedKeys += key
            val markerIcon = iconCache.getOrPut(key) {
                BitmapDrawable(
                    view.context.resources,
                    MapMarkerRenderer.createUserMarkerBitmap(
                        context = view.context,
                        member = m.member,
                        isSelected = m.isSelected,
                        avatarFill = m.avatarFill,
                        palette = model.palette,
                        photoBitmap = m.photo,
                    ),
                )
            }
            val userId = m.member.userId
            dynamic += Marker(view).apply {
                position = GeoPoint(location.latitude, location.longitude)
                setAnchor(Marker.ANCHOR_CENTER, MapMarkerRenderer.anchorYFraction(m.isSelected))
                setIcon(markerIcon)
                setOnMarkerClickListener { _, _ -> onMemberTap(userId); true }
            }
        }
        model.markers.filter { it.isMe }.forEach { m ->
            val location = m.member.location ?: return@forEach
            val userId = m.member.userId
            dynamic += MeMarkerOverlay(
                point = GeoPoint(location.latitude, location.longitude),
                pulse = pulse,
                palette = model.palette,
                density = density,
                onTap = { onMemberTap(userId) },
            )
        }
        iconCache.keys.retainAll(usedKeys)

        view.overlays.addAll(dynamic)
        applied = model
        view.invalidate()
    }

    /**
     * Pulls our overlays off [view] before it's destroyed. `Marker.onDetach` (run by
     * `MapView.onDetach`) recycles its icon bitmap, which would poison the shared icon cache.
     */
    fun release(view: MapView) {
        if (view === boundView) {
            view.overlays.removeAll(dynamic.toSet())
            boundView = null
        }
        dynamic.clear()
        iconCache.clear()
        applied = null
    }

    private fun applyTiles(view: MapView, palette: MapPalette) {
        val tiles = view.overlayManager.tilesOverlay
        tiles.setColorFilter(if (palette.isDark) TilesOverlay.INVERT_COLORS else null)
        tiles.loadingBackgroundColor = palette.bg
        tiles.loadingLineColor = palette.surface2
    }

    private fun routePolyline(view: MapView, points: List<GeoPoint>, color: Int, width: Float) =
        Polyline(view).apply {
            setPoints(points)
            outlinePaint.color = color
            outlinePaint.strokeWidth = width
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
            // Let taps on the route fall through to the map (tap-to-clear) instead of opening an
            // empty default info window.
            setOnClickListener { _, _, _ -> false }
        }
}

/**
 * The pulsing "me" dot: primary fill with a surface ring, soft shadow, and a translucent primary
 * pulse ring whose radius comes from [pulse] at draw time — so animating it only needs
 * `MapView.invalidate()`, not a new overlay.
 */
internal class MeMarkerOverlay(
    private val point: GeoPoint,
    private val pulse: () -> Float,
    palette: MapPalette,
    density: Float,
    private val onTap: () -> Unit,
) : Overlay() {

    private val dotRadius = 10f * density
    private val ringWidth = 2.5f * density
    private val pulseRadius = 22f * density
    private val shadowOffsetY = 2f * density
    private val shadowRadius = 16f * density
    private val hitRadius = 28f * density
    private val screen = Point()

    private val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(palette.primary, 0x33) }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.primary }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.surface
        style = Paint.Style.STROKE
        strokeWidth = ringWidth
    }

    // Blur mask filters no-op on osmdroid's hardware-accelerated canvas, so the shadow is a radial
    // gradient, built once around the origin and positioned with a canvas translate.
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            0f,
            shadowOffsetY,
            shadowRadius,
            intArrayOf(withAlpha(palette.shadow, 0x55), withAlpha(palette.shadow, 0)),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow) return
        mapView.projection.toPixels(point, screen)
        val x = screen.x.toFloat()
        val y = screen.y.toFloat()
        canvas.drawCircle(x, y, pulseRadius * pulse(), pulsePaint)
        canvas.save()
        canvas.translate(x, y)
        canvas.drawCircle(0f, shadowOffsetY, shadowRadius, shadowPaint)
        canvas.restore()
        canvas.drawCircle(x, y, dotRadius, fillPaint)
        canvas.drawCircle(x, y, dotRadius - ringWidth / 2f, ringPaint)
    }

    override fun onSingleTapConfirmed(e: MotionEvent, mapView: MapView): Boolean {
        mapView.projection.toPixels(point, screen)
        val dx = e.x - screen.x
        val dy = e.y - screen.y
        if (dx * dx + dy * dy <= hitRadius * hitRadius) {
            onTap()
            return true
        }
        return false
    }

    private companion object {
        fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)
    }
}

/**
 * Fits [points] into the part of the map not covered by [insets], capped at [maxZoom].
 * osmdroid's `zoomToBoundingBox` only takes one uniform border, so this computes the zoom for
 * the uncovered area, then shifts the center by the inset imbalance once the projection settles.
 */
internal fun MapView.fitPoints(points: List<GeoPoint>, insets: MapInsetsPx, maxZoom: Double) {
    if (points.isEmpty()) return
    val box = BoundingBox.fromGeoPoints(points)
    val cap = minOf(maxZoom, maxZoomLevel)
    val availW = width - insets.left - insets.right
    val availH = height - insets.top - insets.bottom
    if (availW <= 0 || availH <= 0) {
        zoomToBoundingBox(box, false, maxOf(insets.left, insets.right), cap, null)
        return
    }
    val fitted = MapView.getTileSystem().getBoundingBoxZoom(box, availW, availH)
    val zoom = if (fitted.isFinite()) fitted.coerceIn(minZoomLevel, cap) else cap
    val center = box.centerWithDateLine
    controller.setZoom(zoom)
    controller.setCenter(center)
    post {
        val proj = projection
        val px = proj.toPixels(center, null)
        val shifted = proj.fromPixels(
            px.x + (insets.right - insets.left) / 2,
            px.y + (insets.bottom - insets.top) / 2,
        )
        controller.setCenter(shifted)
    }
}
