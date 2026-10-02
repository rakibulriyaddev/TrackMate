package com.trackmate.app.ui.addconversation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import com.trackmate.app.R
import com.trackmate.app.domain.model.NearbyUser
import com.trackmate.app.ui.components.TmModalSheet
import com.trackmate.app.ui.components.TmTag
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/** Sheet listing nearby users (closest first), each tagged with its distance; tap starts a DM. */
@Composable
internal fun NearbySheet(
    nearby: List<NearbyUser>,
    startingDmForUserId: String?,
    onSelect: (NearbyUser) -> Unit,
    onDismiss: () -> Unit,
) {
    TmModalSheet(onDismiss = onDismiss, skipPartiallyExpanded = false) {
        Text(
            text = pluralStringResource(R.plurals.addconv_nearby_count, nearby.size, nearby.size),
            style = MaterialTheme.typography.titleMedium,
            color = TrackMateTheme.colors.textPrimary,
            modifier = Modifier.padding(start = TmSpacing.gutter, end = TmSpacing.gutter, bottom = TmSpacing.sm),
        )
        LazyColumn(
            modifier = Modifier.navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = TmSpacing.lg),
        ) {
            items(nearby, key = { it.id }) { user ->
                PersonRow(
                    photoUrl = user.photoUrl,
                    initial = user.avatarInitial,
                    title = user.displayName,
                    subtitle = null,
                    isBusy = startingDmForUserId == user.id,
                    onClick = { onSelect(user) },
                    modifier = Modifier.animateItem(),
                    trailing = { TmTag(text = user.distanceLabel, icon = Icons.Outlined.NearMe) },
                )
            }
        }
    }
}
