package com.trackmate.app.ui.conversation.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackmate.app.R
import com.trackmate.app.ui.components.TmTextButton
import com.trackmate.app.ui.components.TmTonalIconButton
import com.trackmate.app.ui.theme.TmShapes
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme
import kotlin.math.ceil
import kotlin.math.roundToLong

/** Elevation shared by the floating cards drawn over the map. */
private val FloatingElevation = 6.dp

/**
 * Surface-colored floating card with a hairline border. A [Surface] (not a plain background) so
 * touches on it don't fall through to the map underneath.
 */
@Composable
private fun MapFloatingCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    content: @Composable () -> Unit,
) {
    val colors = TrackMateTheme.colors
    Surface(
        modifier = modifier,
        shape = shape,
        color = colors.surface,
        contentColor = colors.textPrimary,
        border = BorderStroke(TmSize.hairline, colors.border),
        shadowElevation = FloatingElevation,
        content = content,
    )
}

/** "3 / 5 on map" pill — how many members are sharing a location. */
@Composable
internal fun MapCountChip(total: Int, withLocation: Int, modifier: Modifier = Modifier) {
    val colors = TrackMateTheme.colors
    MapFloatingCard(modifier = modifier, shape = TmShapes.pill) {
        Row(
            modifier = Modifier.padding(horizontal = TmSpacing.md, vertical = TmSpacing.xs + TmSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.People, contentDescription = null, tint = colors.primary, modifier = Modifier.size(TmSize.iconSm))
            Spacer(Modifier.width(TmSpacing.xs + TmSpacing.xxs))
            Text(
                stringResource(R.string.map_count_on_map, withLocation, total),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textPrimary,
            )
        }
    }
}

@Composable
private fun formatRouteDistance(meters: Double): String =
    if (meters < 1000) {
        stringResource(R.string.map_distance_m, meters.roundToLong())
    } else {
        stringResource(R.string.map_distance_km, meters / 1000)
    }

@Composable
private fun formatRouteDuration(seconds: Double): String {
    val minutes = ceil(seconds / 60).toLong()
    return if (minutes < 60) {
        stringResource(R.string.map_duration_min, minutes)
    } else {
        stringResource(R.string.map_duration_hr_min, minutes / 60, minutes % 60)
    }
}

/** In-app navigation banner: target, route distance · duration (or progress), and Stop. */
@Composable
internal fun MapNavBanner(
    targetName: String,
    loading: Boolean,
    distanceM: Double?,
    durationS: Double?,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrackMateTheme.colors
    val subtitle = when {
        loading -> stringResource(R.string.map_nav_finding_route)
        distanceM == null || durationS == null -> stringResource(R.string.map_nav_route_unavailable)
        else -> stringResource(R.string.map_route_summary, formatRouteDistance(distanceM), formatRouteDuration(durationS))
    }
    MapFloatingCard(modifier = modifier) {
        Row(
            modifier = Modifier.padding(start = TmSpacing.md, top = TmSpacing.sm, end = TmSpacing.xs, bottom = TmSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(TmSize.avatarSm).background(colors.primaryGradient, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Navigation, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(TmSize.iconSm))
            }
            Spacer(Modifier.width(TmSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.map_nav_to, targetName),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (loading) {
                        CircularProgressIndicator(
                            color = colors.primary,
                            strokeWidth = 1.5.dp,
                            modifier = Modifier.size(TmSpacing.md),
                        )
                        Spacer(Modifier.width(TmSpacing.xs + TmSpacing.xxs))
                    }
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
            }
            IconButton(onClick = onStop) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.map_cd_stop_navigation),
                    tint = colors.textSecondary,
                    modifier = Modifier.size(TmSize.iconMd),
                )
            }
        }
    }
}

/** Inline failure banner with Retry; the last good map data stays visible behind it. */
@Composable
internal fun MapErrorBanner(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val colors = TrackMateTheme.colors
    MapFloatingCard(modifier = modifier) {
        Row(
            modifier = Modifier.padding(start = TmSpacing.md, end = TmSpacing.xs, top = TmSpacing.xxs, bottom = TmSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = colors.danger, modifier = Modifier.size(TmSize.iconSm))
            Spacer(Modifier.width(TmSpacing.sm))
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            TmTextButton(text = stringResource(R.string.action_retry), onClick = onRetry)
        }
    }
}

/** Centered "No locations shared yet" card, shown once loading finished with nobody on the map. */
@Composable
internal fun MapNoLocationsCard(modifier: Modifier = Modifier) {
    val colors = TrackMateTheme.colors
    MapFloatingCard(modifier = modifier) {
        Row(
            modifier = Modifier.padding(horizontal = TmSpacing.lg + TmSpacing.xs, vertical = TmSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.LocationOff, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(TmSize.iconSm))
            Spacer(Modifier.width(TmSpacing.sm))
            Text(
                stringResource(R.string.map_empty_no_locations),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
    }
}

/** Right-edge camera controls: re-center on me, fit everyone. */
@Composable
internal fun MapCameraButtons(
    onRecenter: () -> Unit,
    onFitEveryone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(TmSpacing.sm)) {
        TmTonalIconButton(
            icon = Icons.Filled.MyLocation,
            contentDescription = stringResource(R.string.map_cd_recenter),
            onClick = onRecenter,
        )
        TmTonalIconButton(
            icon = Icons.Filled.ZoomOutMap,
            contentDescription = stringResource(R.string.map_cd_fit_everyone),
            onClick = onFitEveryone,
        )
    }
}
