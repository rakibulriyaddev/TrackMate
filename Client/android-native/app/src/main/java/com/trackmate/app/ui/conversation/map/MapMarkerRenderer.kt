package com.trackmate.app.ui.conversation.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.toArgb
import com.trackmate.app.domain.model.GroupMember
import com.trackmate.app.ui.theme.TrackMateColors
import kotlin.math.roundToInt

/**
 * ARGB ints resolved from [TrackMateColors] for the non-composable map drawing code (marker
 * bitmaps, the "me" overlay, the route polyline, tile loading colors).
 */
@Immutable
internal data class MapPalette(
    val isDark: Boolean,
    val bg: Int,
    val surface: Int,
    val surface2: Int,
    val border: Int,
    val primary: Int,
    val onAvatar: Int,
    val online: Int,
    val offline: Int,
    val shadow: Int,
) {
    companion object {
        fun from(colors: TrackMateColors) = MapPalette(
            isDark = colors.isDark,
            bg = colors.bg.toArgb(),
            surface = colors.surface.toArgb(),
            surface2 = colors.surface2.toArgb(),
            border = colors.border.toArgb(),
            primary = colors.primary.toArgb(),
            onAvatar = colors.onAvatar.toArgb(),
            online = colors.online.toArgb(),
            offline = colors.offline.toArgb(),
            shadow = colors.shadow.toArgb(),
        )
    }
}

/**
 * Draws the "other member" pin bitmap for an osmdroid [org.osmdroid.views.overlay.Marker] icon:
 * avatar circle (photo, or initials on the member's avatar color) + presence dot + stem + base dot.
 *
 * osmdroid needs a synchronously-available `Drawable`, so photos are prefetched by `MapTab` via
 * Coil and passed in as [photoBitmap] (null = no photo / not loaded / failed → initials).
 */
internal object MapMarkerRenderer {

    private const val AVATAR_DP = 36f
    private const val AVATAR_SELECTED_DP = 44f
    private const val STEM_DP = 6f
    private const val BASE_DOT_DP = 5f
    private const val BASE_DOT_SELECTED_DP = 6f
    private const val STATUS_DOT_DP = 11f
    private const val PADDING_DP = 6f // room for shadow/border overdraw

    /**
     * Anchor fraction (of bitmap height) where the geo point sits — the base dot's center.
     * Derived from the same geometry [createUserMarkerBitmap] draws with, since the selected and
     * unselected bitmaps are different sizes.
     */
    fun anchorYFraction(isSelected: Boolean): Float {
        val avatarSize = if (isSelected) AVATAR_SELECTED_DP else AVATAR_DP
        val baseDotSize = if (isSelected) BASE_DOT_SELECTED_DP else BASE_DOT_DP
        val totalHeight = avatarSize + STEM_DP + baseDotSize + PADDING_DP * 2
        val dotCenterY = PADDING_DP + avatarSize + STEM_DP + baseDotSize / 2f
        return dotCenterY / totalHeight
    }

    fun createUserMarkerBitmap(
        context: Context,
        member: GroupMember,
        isSelected: Boolean,
        avatarFill: Int,
        palette: MapPalette,
        photoBitmap: Bitmap? = null,
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        fun dp(v: Float) = v * density

        val avatarSize = dp(if (isSelected) AVATAR_SELECTED_DP else AVATAR_DP)
        val stemHeight = dp(STEM_DP)
        val baseDotSize = dp(if (isSelected) BASE_DOT_SELECTED_DP else BASE_DOT_DP)
        val statusDotSize = dp(STATUS_DOT_DP)
        val padding = dp(PADDING_DP)

        val width = (avatarSize + padding * 2).roundToInt()
        val height = (avatarSize + stemHeight + baseDotSize + padding * 2).roundToInt()
        val bitmap = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val centerX = width / 2f
        val avatarTop = padding
        val avatarCenterY = avatarTop + avatarSize / 2f
        val ringColor = if (isSelected) palette.primary else palette.surface

        // Soft drop shadow: slightly larger, low-alpha circle offset downward.
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.shadow }
        canvas.drawCircle(centerX, avatarCenterY + dp(1f), avatarSize / 2f + dp(1.5f), shadowPaint)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = avatarFill }
        canvas.drawCircle(centerX, avatarCenterY, avatarSize / 2f, fillPaint)

        val borderWidth = if (isSelected) dp(3f) else dp(2f)
        val innerRadius = avatarSize / 2f - borderWidth / 2f

        if (photoBitmap != null) {
            val shader = BitmapShader(photoBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val matrix = Matrix().apply {
                setScale(
                    avatarSize / photoBitmap.width.toFloat(),
                    avatarSize / photoBitmap.height.toFloat(),
                )
                postTranslate(centerX - avatarSize / 2f, avatarCenterY - avatarSize / 2f)
            }
            shader.setLocalMatrix(matrix)
            val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
            canvas.drawCircle(centerX, avatarCenterY, innerRadius, photoPaint)
        } else {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.onAvatar
                textAlign = Paint.Align.CENTER
                textSize = if (isSelected) dp(15f) else dp(13f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val textY = avatarCenterY - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(member.initials, centerX, textY, textPaint)
        }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ringColor
            style = Paint.Style.STROKE
            strokeWidth = borderWidth
        }
        canvas.drawCircle(centerX, avatarCenterY, innerRadius, borderPaint)

        // Active/inactive presence dot, bottom-right of the avatar, ringed in surface.
        if (member.hasLocation) {
            val dotCx = centerX + avatarSize / 2f - statusDotSize / 2f
            val dotCy = avatarCenterY + avatarSize / 2f - statusDotSize / 2f
            val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (member.isActive) palette.online else palette.offline
            }
            canvas.drawCircle(dotCx, dotCy, statusDotSize / 2f, dotFill)
            val dotBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.surface
                style = Paint.Style.STROKE
                strokeWidth = dp(1.5f)
            }
            canvas.drawCircle(dotCx, dotCy, statusDotSize / 2f - dp(0.75f), dotBorder)
        }

        // Stem + base dot below the avatar.
        val stemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isSelected) palette.primary else palette.border
        }
        val stemTop = avatarTop + avatarSize
        canvas.drawRect(centerX - dp(1f), stemTop, centerX + dp(1f), stemTop + stemHeight, stemPaint)
        canvas.drawCircle(centerX, stemTop + stemHeight + baseDotSize / 2f, baseDotSize / 2f, stemPaint)

        return bitmap
    }
}
