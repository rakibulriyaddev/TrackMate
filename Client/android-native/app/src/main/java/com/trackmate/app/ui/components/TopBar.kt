package com.trackmate.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.trackmate.app.R
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/**
 * App-wide top bar: status-bar inset, optional back/navigation slot, title (+ subtitle) or a
 * custom [titleContent], trailing [actions], and a hairline divider. Use as a `Scaffold.topBar`.
 */
@Composable
fun TmTopBar(
    title: String? = null,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    titleContent: (@Composable RowScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    containerColor: Color = TrackMateTheme.colors.bg,
    showDivider: Boolean = true,
) {
    val colors = TrackMateTheme.colors
    Column(modifier = modifier.fillMaxWidth().background(containerColor).statusBarsPadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(TmSize.topBar)
                .padding(horizontal = TmSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                navigationIcon != null -> navigationIcon()
                onBack != null -> TmBackButton(onClick = onBack)
                else -> Spacer(Modifier.width(TmSpacing.md))
            }
            if (titleContent != null) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    content = titleContent,
                )
            } else {
                Column(modifier = Modifier.weight(1f).padding(start = TmSpacing.xs)) {
                    if (title != null) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        }
        if (showDivider) HorizontalDivider(color = colors.border, thickness = TmSize.hairline)
    }
}

/** The single back affordance — mirrored arrow, 48dp target, labelled for TalkBack. */
@Composable
fun TmBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onClick,
        modifier = modifier,
        colors = IconButtonDefaults.iconButtonColors(contentColor = TrackMateTheme.colors.textPrimary),
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
    }
}
