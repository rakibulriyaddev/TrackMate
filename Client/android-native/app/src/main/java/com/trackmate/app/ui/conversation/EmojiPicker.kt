package com.trackmate.app.ui.conversation

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trackmate.app.R
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/** Fixed panel height — roughly a keyboard's, so swapping keyboard <-> emoji barely shifts the list. */
private val EmojiPanelHeight = 280.dp

/** A picker tab: its accessible [labelRes] and emojis; the first emoji doubles as the tab glyph. */
private data class EmojiCategory(@StringRes val labelRes: Int, val emojis: List<String>) {
    val glyph: String get() = emojis.first()
}

/** Curated common-emoji set (not a full Unicode database) — browse by category, tap to insert. */
private val emojiCategories = listOf(
    EmojiCategory(
        R.string.chat_emoji_smileys,
        listOf(
            "😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣", "😊", "😇", "🙂", "🙃", "😉", "😌", "😍",
            "🥰", "😘", "😗", "😙", "😚", "😋", "😛", "😝", "😜", "🤪", "🤨", "🧐", "🤓", "😎", "🥳", "😏",
            "😒",
        ),
    ),
    EmojiCategory(
        R.string.chat_emoji_people,
        listOf(
            "👋", "🤚", "🖐️", "✋", "🖖", "👌", "🤌", "🤏", "✌️", "🤞", "🤟", "🤘", "🤙", "👈", "👉",
            "👆", "👇", "☝️", "👍", "👎", "✊", "👊", "🤛", "🤜", "👏", "🙌", "👐", "🤲", "🙏", "✍️", "💪",
            "🦵",
        ),
    ),
    EmojiCategory(
        R.string.chat_emoji_animals,
        listOf(
            "🐶", "🐱", "🐭", "🐹", "🐰", "🦊", "🐻", "🐼", "🐨", "🐯", "🦁", "🐮", "🐷", "🐸", "🐵",
            "🙈", "🙉", "🙊", "🐔", "🐧", "🐦", "🐤", "🦆", "🦅", "🦉", "🦇", "🐺", "🐗", "🐴", "🦄", "🐝",
            "🐛",
        ),
    ),
    EmojiCategory(
        R.string.chat_emoji_food,
        listOf(
            "🍏", "🍎", "🍐", "🍊", "🍋", "🍌", "🍉", "🍇", "🍓", "🍈", "🍒", "🍑", "🥭", "🍍", "🥥",
            "🍅", "🍆", "🥑", "🥦", "🥬", "🥒", "🌽", "🥕", "🧄", "🧅", "🥔", "🍠", "🥐", "🍞", "🥖", "🥨",
        ),
    ),
    EmojiCategory(
        R.string.chat_emoji_activities,
        listOf(
            "⚽", "🏀", "🏈", "⚾", "🎾", "🏐", "🏉", "🎱", "🏓", "🏸", "🥊", "🥋", "⛳", "🏹", "🎣",
            "🤿", "🎽", "🎿", "⛷️", "🏂", "🏋️", "🤼", "🤸", "⛹️", "🤺", "🤾", "🏇", "🏊", "🚴", "🚵", "🎯",
        ),
    ),
    EmojiCategory(
        R.string.chat_emoji_travel,
        listOf(
            "🚗", "🚕", "🚙", "🚌", "🚎", "🏎️", "🚓", "🚑", "🚒", "🚐", "🚚", "🚛", "🚜", "🛵", "🏍️",
            "🚲", "🛴", "🚨", "🚔", "🚍", "🚘", "🚖", "✈️", "🛩️", "🛫", "🛬", "💺", "🚀", "🛸", "🚁", "⛵",
        ),
    ),
    EmojiCategory(
        R.string.chat_emoji_objects,
        listOf(
            "⌚", "📱", "💻", "⌨️", "🖥️", "🖨️", "🖱️", "🕹️", "💽", "💾", "💿", "📀", "📷", "📸", "📹",
            "🎥", "📞", "☎️", "📟", "📠", "📺", "📻", "🎙️", "🎚️", "🎛️", "⏱️", "⏲️", "⏰", "🕰️", "⌛", "⏳",
            "📡",
        ),
    ),
    EmojiCategory(
        R.string.chat_emoji_symbols,
        listOf(
            "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "🤎", "💔", "❣️", "💕", "💞", "💓", "💗",
            "💖", "💘", "💝", "💟", "☮️", "✝️", "☪️", "🕉️", "☸️", "✡️", "🔯", "🕎", "☯️", "☦️", "🛐", "♈",
        ),
    ),
)

/**
 * Emoji panel shown below the input bar in place of the keyboard: category tabs over a scrollable
 * grid; tapping an emoji calls [onEmojiSelected] (the caller inserts it at the cursor).
 */
@Composable
internal fun EmojiPickerPanel(onEmojiSelected: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = TrackMateTheme.colors
    var selectedCategory by remember { mutableIntStateOf(0) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(EmojiPanelHeight)
            .background(colors.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = TmSpacing.xs)
                .selectableGroup(),
        ) {
            emojiCategories.forEachIndexed { index, category ->
                val selected = index == selectedCategory
                val label = stringResource(category.labelRes)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(TmSize.minTouch)
                        .selectable(selected = selected, role = Role.Tab, onClick = { selectedCategory = index })
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(TmSize.avatarSm)
                            .clip(CircleShape)
                            .background(if (selected) colors.chatAccentSoft else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(category.glyph, style = MaterialTheme.typography.titleLarge, modifier = Modifier.clearAndSetSemantics {})
                    }
                }
            }
        }
        HorizontalDivider(color = colors.border, thickness = TmSize.hairline)
        LazyVerticalGrid(
            columns = GridCells.Fixed(8),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = TmSpacing.sm, vertical = TmSpacing.xs),
        ) {
            items(emojiCategories[selectedCategory].emojis) { emoji ->
                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = { onEmojiSelected(emoji) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(emoji, style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
    }
}
