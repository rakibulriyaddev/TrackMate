package com.trackmate.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.trackmate.app.ui.theme.ManropeFamily
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TrackMateTheme

/** First letter of the first word, uppercased — "?" for blank names. */
fun initialOf(name: String?): String =
    name?.trim()?.firstOrNull()?.uppercaseChar()?.toString() ?: "?"

/**
 * The one avatar used app-wide: remote photo when [photoUrl] loads, otherwise the [name]'s
 * initial. [colorful] picks a stable per-person fill from the avatar palette (keyed on
 * [colorKey], default the name) — use it in member lists/chat where telling people apart
 * matters; otherwise the fill is the brand's soft primary.
 */
@Composable
fun TmAvatar(
    name: String?,
    photoUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = TmSize.avatarMd,
    shape: Shape = CircleShape,
    colorful: Boolean = false,
    colorKey: String? = null,
    online: Boolean? = null,
    initial: String = initialOf(name),
) {
    val colors = TrackMateTheme.colors
    val fill: Color
    val ink: Color
    if (colorful) {
        fill = colors.avatarColorFor(colorKey ?: name.orEmpty())
        ink = colors.onAvatar
    } else {
        fill = colors.primarySoft
        ink = colors.onPrimarySoft
    }
    Box(modifier = modifier.size(size)) {
        val base = Modifier.matchParentSize().clip(shape).background(fill)
        val fallback: @Composable BoxScope.() -> Unit = {
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = initial,
                    color = ink,
                    style = TextStyle(
                        fontFamily = ManropeFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (size.value * 0.4f).sp,
                    ),
                )
            }
        }
        if (!photoUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = photoUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = base,
                loading = { Box(Modifier.matchParentSize()) { fallback() } },
                error = { Box(Modifier.matchParentSize()) { fallback() } },
            )
        } else {
            Box(base) { fallback() }
        }
        if (online != null) {
            TmOnlineDot(
                online = online,
                size = (size.value * 0.28f).coerceIn(8f, 16f).dp,
                modifier = Modifier.align(Alignment.BottomEnd).offset(x = 1.dp, y = 1.dp),
            )
        }
    }
}

/** Presence dot with a surface-colored ring so it reads on any avatar in both themes. */
@Composable
fun TmOnlineDot(online: Boolean, modifier: Modifier = Modifier, size: Dp = TmSize.onlineDot) {
    val colors = TrackMateTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .background(colors.surface, CircleShape)
            .padding(2.dp)
            .background(if (online) colors.online else colors.offline, CircleShape),
    )
}
