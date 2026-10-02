package com.trackmate.app.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import com.trackmate.app.R
import com.trackmate.app.domain.model.AuthUser
import com.trackmate.app.ui.components.TmAvatar
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/**
 * Home's end-side drawer — user header, new conversation, Profile, and Logout (confirmed by caller).
 * The sheet itself runs in the caller's flipped direction (so its rounded edge faces the content);
 * [contentLayoutDirection] restores the real direction for the body.
 */
@Composable
internal fun HomeDrawerContent(
    user: AuthUser?,
    contentLayoutDirection: LayoutDirection,
    onNewConversation: () -> Unit,
    onOpenProfile: () -> Unit,
    onLogout: () -> Unit,
) {
    val colors = TrackMateTheme.colors
    val itemColors = NavigationDrawerItemDefaults.colors(
        unselectedContainerColor = colors.surface,
        unselectedTextColor = colors.textPrimary,
        unselectedIconColor = colors.textSecondary,
    )
    ModalDrawerSheet(drawerContainerColor = colors.surface, drawerContentColor = colors.textPrimary) {
        CompositionLocalProvider(LocalLayoutDirection provides contentLayoutDirection) {
            Column(modifier = Modifier.fillMaxSize().padding(vertical = TmSpacing.md)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = TmSpacing.xl, vertical = TmSpacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TmAvatar(name = user?.displayName, photoUrl = null, size = TmSize.avatarLg)
                    Spacer(Modifier.width(TmSpacing.md))
                    Text(
                        text = user?.displayName.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                HorizontalDivider(color = colors.border, thickness = TmSize.hairline)
                Spacer(Modifier.height(TmSpacing.sm))
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.home_drawer_new_conversation), style = MaterialTheme.typography.labelLarge) },
                    icon = { Icon(Icons.Outlined.PersonAddAlt1, contentDescription = null) },
                    selected = false,
                    onClick = onNewConversation,
                    colors = itemColors,
                    modifier = Modifier.padding(horizontal = TmSpacing.md),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.home_drawer_profile), style = MaterialTheme.typography.labelLarge) },
                    icon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                    selected = false,
                    onClick = onOpenProfile,
                    colors = itemColors,
                    modifier = Modifier.padding(horizontal = TmSpacing.md),
                )
                Spacer(Modifier.weight(1f))
                HorizontalDivider(color = colors.border, thickness = TmSize.hairline)
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.action_logout), style = MaterialTheme.typography.labelLarge) },
                    icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
                    selected = false,
                    onClick = onLogout,
                    colors = NavigationDrawerItemDefaults.colors(
                        unselectedContainerColor = colors.surface,
                        unselectedTextColor = colors.danger,
                        unselectedIconColor = colors.danger,
                    ),
                    modifier = Modifier.padding(horizontal = TmSpacing.md, vertical = TmSpacing.xs),
                )
            }
        }
    }
}
