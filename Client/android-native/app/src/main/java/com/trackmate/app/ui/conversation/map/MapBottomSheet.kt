package com.trackmate.app.ui.conversation.map

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackmate.app.R
import com.trackmate.app.domain.model.GroupMember
import com.trackmate.app.ui.components.TmAvatar
import com.trackmate.app.ui.components.TmPrimaryButton
import com.trackmate.app.ui.components.TmSecondaryButton
import com.trackmate.app.ui.components.TmSheetHandle
import com.trackmate.app.ui.components.TmTag
import com.trackmate.app.ui.theme.TmShapes
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/** Fixed strip-item width so long names ellipsize instead of stretching the row. */
private val StripItemWidth = 72.dp

/** Selection ring around a strip avatar. */
private val SelectedRingWidth = 2.dp

/**
 * Fixed bottom sheet over the map: grab handle, the selected member's detail row (others with a
 * location only) with Navigate/Stop, and a horizontal strip of every member.
 */
@Composable
internal fun MapBottomSheet(
    members: List<GroupMember>,
    myUserId: String?,
    selected: GroupMember?,
    onMemberTap: (GroupMember) -> Unit,
    distanceLabelFor: (GroupMember) -> String?,
    isNavigating: Boolean,
    onNavigate: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = TrackMateTheme.colors
    val detail = selected?.takeIf { it.userId != myUserId && it.hasLocation }

    // Surface (not a plain background) so drags/taps on the sheet don't reach the map.
    Surface(
        modifier = modifier,
        shape = TmShapes.sheetTop,
        color = colors.surface,
        contentColor = colors.textPrimary,
        shadowElevation = 12.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = TmSpacing.sm),
        ) {
            TmSheetHandle(modifier = Modifier.align(Alignment.CenterHorizontally))

            if (detail != null) {
                SelectedMemberRow(
                    member = detail,
                    distanceLabel = distanceLabelFor(detail),
                    isNavigating = isNavigating,
                    onNavigate = onNavigate,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = TmSpacing.gutter),
                    thickness = TmSize.hairline,
                    color = colors.border,
                )
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = TmSpacing.md, vertical = TmSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(TmSpacing.xs),
            ) {
                items(members, key = { it.userId }) { member ->
                    val isMe = member.userId == myUserId
                    MemberStripItem(
                        member = member,
                        isMe = isMe,
                        isSelected = selected?.userId == member.userId,
                        distanceLabel = if (isMe) null else distanceLabelFor(member),
                        onTap = { onMemberTap(member) },
                    )
                }
            }
        }
    }
}

/** Selected member: avatar, name, distance tag, and Navigate (or Stop while navigating). */
@Composable
private fun SelectedMemberRow(
    member: GroupMember,
    distanceLabel: String?,
    isNavigating: Boolean,
    onNavigate: (() -> Unit)?,
) {
    val colors = TrackMateTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = TmSpacing.gutter, end = TmSpacing.gutter, top = TmSpacing.xs, bottom = TmSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TmAvatar(
            name = member.name,
            photoUrl = member.photoUrl,
            size = TmSize.avatarMd,
            colorful = true,
            colorKey = member.userId,
            online = member.isActive,
        )
        Spacer(Modifier.width(TmSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                member.name,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (distanceLabel != null) {
                Spacer(Modifier.height(TmSpacing.xs))
                TmTag(text = distanceLabel)
            }
        }
        if (onNavigate != null) {
            Spacer(Modifier.width(TmSpacing.sm))
            if (isNavigating) {
                TmSecondaryButton(
                    text = stringResource(R.string.map_action_stop),
                    onClick = onNavigate,
                    leadingIcon = Icons.Rounded.Close,
                )
            } else {
                TmPrimaryButton(
                    text = stringResource(R.string.map_action_navigate),
                    onClick = onNavigate,
                    leadingIcon = Icons.Rounded.Navigation,
                )
            }
        }
    }
}

/** One member in the strip: ringed avatar when selected, name ("You" for me), and distance. */
@Composable
private fun MemberStripItem(
    member: GroupMember,
    isMe: Boolean,
    isSelected: Boolean,
    distanceLabel: String?,
    onTap: () -> Unit,
) {
    val colors = TrackMateTheme.colors
    Column(
        modifier = Modifier
            .width(StripItemWidth)
            .clip(MaterialTheme.shapes.medium)
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.map_cd_show_on_map),
                onClick = onTap,
            )
            .semantics { selected = isSelected }
            .padding(horizontal = TmSpacing.xs, vertical = TmSpacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(TmSize.avatarMd + TmSpacing.sm)
                .then(
                    if (isSelected) Modifier.border(SelectedRingWidth, colors.primary, CircleShape) else Modifier,
                )
                .padding(TmSpacing.xs),
            contentAlignment = Alignment.Center,
        ) {
            TmAvatar(
                name = member.name,
                photoUrl = member.photoUrl,
                size = TmSize.avatarMd,
                colorful = true,
                colorKey = member.userId,
                online = if (member.hasLocation) member.isActive else null,
            )
        }
        Spacer(Modifier.height(TmSpacing.xs))
        Text(
            if (isMe) stringResource(R.string.map_you) else member.name,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (isSelected) colors.textPrimary else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (distanceLabel != null) {
            Text(
                distanceLabel,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
