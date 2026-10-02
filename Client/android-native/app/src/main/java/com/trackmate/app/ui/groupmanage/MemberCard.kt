package com.trackmate.app.ui.groupmanage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.trackmate.app.R
import com.trackmate.app.domain.model.GroupMember
import com.trackmate.app.domain.model.GroupRole
import com.trackmate.app.ui.components.TmAvatar
import com.trackmate.app.ui.components.TmListRow
import com.trackmate.app.ui.components.TmTag
import com.trackmate.app.ui.theme.TmShapes
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/**
 * One member card: per-person colored avatar, name ("You" for self), role tag, and — for admins
 * looking at someone else — an actions menu. Shows a spinner while a change for this member is
 * in flight.
 */
@Composable
internal fun MemberCard(
    member: GroupMember,
    isSelf: Boolean,
    canManage: Boolean,
    isPending: Boolean,
    onChangeRole: (GroupRole) -> Unit,
    onRemoveRequested: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrackMateTheme.colors
    TmListRow(
        modifier = modifier
            .padding(bottom = TmSpacing.sm)
            .clip(TmShapes.card)
            .background(colors.surface)
            .border(TmSize.hairline, colors.border, TmShapes.card),
        title = member.name,
        subtitle = if (isSelf) stringResource(R.string.group_member_you) else null,
        leading = {
            TmAvatar(
                name = member.name,
                photoUrl = member.photoUrl,
                shape = TmShapes.avatarSquare,
                colorful = true,
                colorKey = member.userId,
            )
        },
        trailing = {
            RoleTag(member.role)
            when {
                isPending -> Box(Modifier.size(TmSize.minTouch), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = colors.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(TmSize.iconSm),
                    )
                }
                canManage && !isSelf -> MemberActionsMenu(
                    member = member,
                    onChangeRole = onChangeRole,
                    onRemoveRequested = onRemoveRequested,
                )
                // Keeps the role tag aligned with the rows that do have a menu.
                canManage -> Spacer(Modifier.width(TmSize.minTouch))
            }
        },
    )
}

/** Admin = brand soft fill; Member = neutral. */
@Composable
private fun RoleTag(role: GroupRole) {
    val colors = TrackMateTheme.colors
    if (role == GroupRole.ADMIN) {
        TmTag(
            text = stringResource(R.string.group_role_admin),
            container = colors.primarySoft,
            content = colors.onPrimarySoft,
            icon = Icons.Rounded.Shield,
        )
    } else {
        TmTag(
            text = stringResource(R.string.group_role_member),
            container = colors.surface2,
            content = colors.textSecondary,
            icon = Icons.Rounded.Person,
        )
    }
}

/** "More" button + dropdown: toggle admin/member, then Remove (confirmed by the caller). */
@Composable
private fun MemberActionsMenu(
    member: GroupMember,
    onChangeRole: (GroupRole) -> Unit,
    onRemoveRequested: () -> Unit,
) {
    val colors = TrackMateTheme.colors
    var showMenu by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { showMenu = true }) {
            Icon(
                Icons.Rounded.MoreHoriz,
                contentDescription = stringResource(R.string.group_cd_member_actions, member.name),
                tint = colors.textSecondary,
            )
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            shape = MaterialTheme.shapes.medium,
            containerColor = colors.surface,
            border = BorderStroke(TmSize.hairline, colors.border),
        ) {
            if (member.role == GroupRole.MEMBER) {
                MemberMenuItem(Icons.Rounded.Shield, stringResource(R.string.group_make_admin), colors.primary) {
                    showMenu = false
                    onChangeRole(GroupRole.ADMIN)
                }
            } else {
                MemberMenuItem(Icons.Rounded.Person, stringResource(R.string.group_make_member), colors.textPrimary) {
                    showMenu = false
                    onChangeRole(GroupRole.MEMBER)
                }
            }
            HorizontalDivider(color = colors.border, thickness = TmSize.hairline)
            MemberMenuItem(Icons.Rounded.PersonRemove, stringResource(R.string.group_remove), colors.danger) {
                showMenu = false
                onRemoveRequested()
            }
        }
    }
}

@Composable
private fun MemberMenuItem(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    DropdownMenuItem(
        onClick = onClick,
        text = { Text(label, style = MaterialTheme.typography.labelLarge, color = color) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(TmSize.iconSm)) },
    )
}
