// kmp-audit: AppBarWithTitle and AppBarDefaults are Android-only; the rows and the read swipe are in commonMain.
package com.flipcash.app.tipping.internal.components
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntOffset
import com.flipcash.shared.chat.ui.media.rememberReducedMotion
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.flipcash.app.tipping.internal.ChatSelectionActions
import com.flipcash.core.resources.Res
import com.flipcash.core.resources.action_archive
import com.flipcash.core.resources.action_closeChatSelection
import com.flipcash.core.resources.action_markAsRead
import com.flipcash.core.resources.action_markAsUnread
import com.flipcash.core.resources.action_mute
import com.flipcash.core.resources.action_readAll
import com.flipcash.core.resources.action_selectChats
import com.flipcash.core.resources.action_unarchive
import com.flipcash.core.resources.action_unmute
import com.flipcash.core.resources.content_description_moreChatActions
import com.flipcash.core.resources.title_chatsSelected
import com.flipcash.shared.chat.ChatMuteToggle
import com.flipcash.shared.chat.ChatReadToggle
import com.getcode.theme.CodeTheme
import com.getcode.theme.extraLarge
import com.getcode.ui.components.AppBarDefaults
import com.getcode.ui.components.AppBarWithTitle
import com.getcode.ui.components.glass.FloatingChrome
import com.getcode.ui.components.glass.floatingSurface
import com.getcode.util.resources.Res as UiRes
import com.getcode.util.resources.ic_mark_chat_read
import com.getcode.util.resources.ic_mark_chat_unread
import com.getcode.util.resources.ic_symbol_more_vert
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The archive slot of the select-mode bar: Archive on the Chats list, Unarchive on Archived. */
internal enum class SelectionArchiveAction { Archive, Unarchive }

/**
 * The list's title bar, or select mode's [ChatSelectionBar] in its place. Keyed on select mode
 * only, so the count changing inside select mode does not cross-fade the whole bar. Select mode's
 * actions are [ChatSelectionBottomBar]'s, at the foot of the screen.
 */
@Composable
internal fun ChatSelectionTopBar(
    selectionActions: ChatSelectionActions?,
    onClose: () -> Unit,
    label: String,
    titleBar: @Composable () -> Unit,
) {
    AnimatedContent(
        targetState = selectionActions,
        contentKey = { it != null },
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = label,
    ) { actions ->
        if (actions != null) {
            ChatSelectionBar(count = actions.count, onClose = onClose)
        } else {
            titleBar()
        }
    }
}

/**
 * Select mode's title bar, in place of the list's: close and the selected count. Built like the
 * in-chat message selection bar (leading control, then the title).
 */
@Composable
internal fun ChatSelectionBar(
    count: Int,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppBarWithTitle(
        modifier = modifier,
        leftIcon = {
            SelectionBarButton(
                icon = Icons.Outlined.Close,
                label = stringResource(Res.string.action_closeChatSelection),
                testTag = "action_close_chat_selection",
                onClick = onClose,
            )
        },
        title = {
            Text(
                modifier = Modifier.testTag("chat_selection_count"),
                text = stringResource(Res.string.title_chatsSelected, count),
                style = CodeTheme.typography.textMedium,
                color = CodeTheme.colors.textMain,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

/**
 * Select mode's actions in the tab bar's place (select mode hides it), as iOS's edit mode puts its
 * actions there: the read toggle, mute and archive on a capsule with the tab bar's inset, height and
 * tonal surface. They sit disabled with nothing selected, which is how Select Chats opens.
 *
 * Shown while [selectionActions] is non-null. It rises from the screen's foot as the tab bar sinks,
 * on the spring the list's inset follows; with system animations off it fades in place.
 */
@Composable
internal fun ChatSelectionBottomBar(
    selectionActions: ChatSelectionActions?,
    archiveAction: SelectionArchiveAction,
    onRead: () -> Unit,
    onMute: () -> Unit,
    onUnmute: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The last selection's actions, so the bar still has them while it leaves.
    var shown by remember { mutableStateOf(selectionActions) }
    if (selectionActions != null) shown = selectionActions
    val reducedMotion = rememberReducedMotion()
    val slide = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold)
    AnimatedVisibility(
        modifier = modifier,
        visible = selectionActions != null,
        enter = if (reducedMotion) fadeIn() else slideInVertically(slide) { it },
        exit = if (reducedMotion) fadeOut() else slideOutVertically(slide) { it },
        label = "chat selection actions",
    ) {
        val actions = shown ?: return@AnimatedVisibility
        val enabled = actions.count > 0
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = FloatingChrome.horizontalInset)
                .padding(bottom = CodeTheme.dimens.grid.x3),
        ) {
            Row(
                modifier = Modifier
                    .testTag("chat_selection_actions")
                    .fillMaxWidth()
                    .floatingSurface()
                    // 48dp controls and the tab bar's 5dp above and below: its 58dp.
                    .padding(vertical = CodeTheme.dimens.grid.x1),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (actions.read) {
                    ChatReadToggle.MarkRead -> SelectionBarButton(
                        painter = UiRes.drawable.ic_mark_chat_read,
                        label = stringResource(Res.string.action_markAsRead),
                        testTag = "action_mark_selection_read",
                        enabled = enabled,
                        onClick = onRead,
                    )
                    ChatReadToggle.MarkUnread -> SelectionBarButton(
                        painter = UiRes.drawable.ic_mark_chat_unread,
                        label = stringResource(Res.string.action_markAsUnread),
                        testTag = "action_mark_selection_unread",
                        enabled = enabled,
                        onClick = onRead,
                    )
                }
                when (actions.mute) {
                    ChatMuteToggle.Mute -> SelectionBarButton(
                        icon = Icons.Outlined.NotificationsOff,
                        label = stringResource(Res.string.action_mute),
                        testTag = "action_mute_selection",
                        enabled = enabled,
                        onClick = onMute,
                    )
                    ChatMuteToggle.Unmute -> SelectionBarButton(
                        icon = Icons.Outlined.Notifications,
                        label = stringResource(Res.string.action_unmute),
                        testTag = "action_unmute_selection",
                        enabled = enabled,
                        onClick = onUnmute,
                    )
                }
                when (archiveAction) {
                    SelectionArchiveAction.Archive -> SelectionBarButton(
                        icon = Icons.Outlined.Archive,
                        label = stringResource(Res.string.action_archive),
                        testTag = "action_archive_selection",
                        enabled = enabled,
                        onClick = onArchive,
                    )
                    SelectionArchiveAction.Unarchive -> SelectionBarButton(
                        icon = Icons.Outlined.Unarchive,
                        label = stringResource(Res.string.action_unarchive),
                        testTag = "action_unarchive_selection",
                        enabled = enabled,
                        onClick = onArchive,
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionBarButton(
    label: String,
    testTag: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    painter: DrawableResource? = null,
    enabled: Boolean = true,
) {
    AppBarDefaults.IconAction(onClick = onClick, enabled = enabled, testTag = testTag) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = label)
        } else if (painter != null) {
            Icon(painter = painterResource(painter), contentDescription = label)
        }
    }
}

/**
 * The overflow at the end of the Chats title bar (Material Symbols `more_vert`, after `+`), with
 * its menu: Select Chats, and Read All (disabled when nothing in the main list is unread). The menu
 * surface is the in-chat overflow's.
 */
@Composable
internal fun ChatListMoreButton(
    canReadAll: Boolean,
    onSelectChats: () -> Unit,
    onReadAll: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        AppBarDefaults.IconAction(onClick = { expanded = true }, testTag = "action_chat_list_more") {
            Icon(
                painter = painterResource(UiRes.drawable.ic_symbol_more_vert),
                contentDescription = stringResource(Res.string.content_description_moreChatActions),
            )
        }
        DropdownMenu(
            expanded = expanded,
            containerColor = CodeTheme.colors.brandLight,
            shape = CodeTheme.shapes.extraLarge,
            offset = DpOffset(x = 0.dp, y = CodeTheme.dimens.grid.x2),
            onDismissRequest = { expanded = false },
        ) {
            // The app's colors, as ChatTopBar's menu sets them; M3's defaults are dark on this surface.
            val itemColors = MenuDefaults.itemColors(
                textColor = CodeTheme.colors.textMain,
                disabledTextColor = CodeTheme.colors.textSecondary,
            )
            DropdownMenuItem(
                modifier = Modifier.testTag("action_select_chats"),
                colors = itemColors,
                text = { Text(stringResource(Res.string.action_selectChats), style = CodeTheme.typography.textMedium) },
                onClick = {
                    expanded = false
                    onSelectChats()
                },
            )
            DropdownMenuItem(
                modifier = Modifier.testTag("action_read_all"),
                colors = itemColors,
                text = { Text(stringResource(Res.string.action_readAll), style = CodeTheme.typography.textMedium) },
                enabled = canReadAll,
                onClick = {
                    expanded = false
                    onReadAll()
                },
            )
        }
    }
}
