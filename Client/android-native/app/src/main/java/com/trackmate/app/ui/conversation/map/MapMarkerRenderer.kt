package com.trackmate.app.ui.conversation.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import com.trackmate.app.domain.model.GroupMember
import kotlin.math.roundToInt

/**
 * Draws the "other member" pin bitmap used for the OSMdroid [org.osmdroid.views.overlay.Marker]
 * icon — avatar circle + stem + base dot, mirroring `map_tab.dart`'s `_UserMarker` column.
 *
 * Matches the Dart source's photo-on-marker behavior: `_UserMarker` renders the member's real
 * photo (`Image.network`) inside the circle when `photoUrl` is set, falling back to initials on
 * load failure. Since osmdroid markers need a synchronously-available `Drawable`, the actual
 * network fetch happens in `MapTab.kt` (Coil `ImageLoader.execute`, cached by `photoUrl` in
 * Compose state) — this function just takes the already-decoded [photoBitmap] (or null, meaning
 * "not loaded yet / no photoUrl / failed") and draws it clipped to the avatar circle in place of
 * the initials text.
 */
internal object MapMarkerRenderer {

    /**
     * Anchor fraction (of bitmap height) where the geo point sits — the base dot's center.
     * Computed from the same geometry [createUserMarkerBitmap] draws with, rather than one
     * shared constant, since the selected/unselected bitmaps are different absolute sizes and a
     * single fixed fraction can't land exactly on the base dot's center for both at once.
     */
    fun anchorYFraction(isSelected: Boolean): Float {
        val avatarSize = if (isSelected) 44f else 36f
        val stemHeight = 6f
        val baseDotSize = if (isSelected) 6f else 5f
        val padding = 6f
        val totalHeight = avatarSize + stemHeight + baseDotSize + padding * 2
        val dotCenterY = padding + avatarSize + stemHeight + baseDotSize / 2f
        return dotCenterY / totalHeight
    }

    fun createUserMarkerBitmap(
        context: Context,
        member: GroupMember,
        isSelected: Boolean,
        photoBitmap: Bitmap? = null,
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        fun dp(v: Float) = v * density

        val avatarSize = if (isSelected) dp(44f) else dp(36f)
        val stemHeight = dp(6f)
        val baseDotSize = if (isSelected) dp(6f) else dp(5f)
        val statusDotSize = dp(11f)
        val padding = dp(6f) // room for shadow/border overdraw

        val width = (avatarSize + padding * 2).roundToInt()
        val height = (avatarSize + stemHeight + baseDotSize + padding * 2).roundToInt()
        val bitmap = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val centerX = width / 2f
        val avatarTop = padding
        val avatarCenterY = avatarTop + avatarSize / 2f

        // Shadow-ish soft border handled via a slightly larger, low-alpha circle behind the ring.
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isSelected) Color.argb(0x33, 0, 0, 0) else Color.argb(0x1A, 0, 0, 0)
        }
        canvas.drawCircle(centerX, avatarCenterY + dp(1f), avatarSize / 2f + dp(1.5f), shadowPaint)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawCircle(centerX, avatarCenterY, avatarSize / 2f, fillPaint)

        val borderColor = if (isSelected) Color.parseColor("#111111") else Color.parseColor("#DDDDDD")
        val borderWidth = if (isSelected) dp(2.5f) else dp(1.5f)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = borderWidth
        }
        canvas.drawCircle(centerX, avatarCenterY, avatarSize / 2f - borderWidth / 2f, borderPaint)

        if (photoBitmap != null) {
            val radius = avatarSize / 2f - borderWidth / 2f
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
            canvas.drawCircle(centerX, avatarCenterY, radius, photoPaint)
        } else {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111111")
                textAlign = Paint.Align.CENTER
                textSize = if (isSelected) dp(15f) else dp(13f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val textY = avatarCenterY - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(member.initials, centerX, textY, textPaint)
        }

        // Active/inactive status dot, bottom-right of the avatar.
        if (member.hasLocation) {
            val dotCx = centerX + avatarSize / 2f - statusDotSize / 2f
            val dotCy = avatarCenterY + avatarSize / 2f - statusDotSize / 2f
            val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (member.isActive) Color.parseColor("#4CAF50") else Color.parseColor("#BDBDBD")
            }
            canvas.drawCircle(dotCx, dotCy, statusDotSize / 2f, dotFill)
            val dotBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = dp(1.5f)
            }
            canvas.drawCircle(dotCx, dotCy, statusDotSize / 2f - dp(0.75f), dotBorder)
        }

        // Stem + base dot below the avatar.
        val stemColor = if (isSelected) Color.parseColor("#111111") else Color.parseColor("#DDDDDD")
        val stemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = stemColor }
        val stemTop = avatarTop + avatarSize
        canvas.drawRect(centerX - dp(1f), stemTop, centerX + dp(1f), stemTop + stemHeight, stemPaint)
        canvas.drawCircle(centerX, stemTop + stemHeight + baseDotSize / 2f, baseDotSize / 2f, stemPaint)

        return bitmap
    }
}
