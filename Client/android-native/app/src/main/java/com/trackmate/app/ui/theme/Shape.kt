package com.trackmate.app.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

val TrackMateShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/** App-specific shapes beyond the M3 scale. */
object TmShapes {
    val pill: Shape = CircleShape
    val card: Shape = RoundedCornerShape(16.dp)
    val avatarSquare: Shape = RoundedCornerShape(12.dp)
    val sheetTop: Shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    /** Chat bubble — the corner nearest the avatar gets a small "tail" on the last bubble of a run. */
    fun bubble(isMe: Boolean, isLastInRun: Boolean): Shape {
        val big = 18.dp
        val tail = if (isLastInRun) 6.dp else big
        return if (isMe) {
            RoundedCornerShape(topStart = big, topEnd = big, bottomStart = big, bottomEnd = tail)
        } else {
            RoundedCornerShape(topStart = big, topEnd = big, bottomStart = tail, bottomEnd = big)
        }
    }
}
