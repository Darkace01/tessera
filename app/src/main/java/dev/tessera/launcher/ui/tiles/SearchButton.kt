package dev.tessera.launcher.ui.tiles

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import dev.tessera.launcher.ui.SearchGlyph
import dev.tessera.launcher.ui.motion.appear
import dev.tessera.launcher.ui.motion.pressable
import dev.tessera.launcher.ui.touch.clickable
import dev.tessera.launcher.ui.touch.combinedClickable

private class MenuEntry(val label: String, val icon: ImageVector, val run: () -> Unit)

@Composable
internal fun SearchButton(
    onSearch: () -> Unit,
    onOpened: () -> Unit,
    focused: Boolean,
    anyOpen: Boolean,
    onSettings: () -> Unit,
    onAllApps: () -> Unit,
    onEditDock: () -> Unit,
    onNewDrawer: () -> Unit,
    onNews: (() -> Unit)?,
    onGames: () -> Unit,
    onFocus: () -> Unit,
    onCollapse: (Boolean) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val entries = buildList {
        add(MenuEntry("All apps", Icons.Rounded.Apps, onAllApps))
        if (focused) return@buildList
        add(MenuEntry(if (anyOpen) "Close drawers" else "Open drawers", if (anyOpen) Icons.Rounded.UnfoldLess else Icons.Rounded.UnfoldMore) { onCollapse(anyOpen) })
        add(MenuEntry("New drawer", Icons.Rounded.CreateNewFolder, onNewDrawer))
        add(MenuEntry("Edit dock", Icons.Rounded.Edit, onEditDock))
        add(MenuEntry("Games", Icons.Rounded.SportsEsports, onGames))
        onNews?.let { add(MenuEntry("News", Icons.Rounded.RssFeed, it)) }
    }
    fun pick(entry: MenuEntry) {
        open = false
        entry.run()
    }
    Box {
        Box(
            Modifier.padding(end = 4.dp).size(48.dp).pressable(source, 0.86f).clip(CircleShape)
                .combinedClickable(source, ripple(), role = Role.Button, onLongClickLabel = "Open the menu", onLongClick = {
                    open = true
                    onOpened()
                }, onClick = onSearch)
                .semantics { contentDescription = "Search" },
            Alignment.Center,
        ) {
            SearchGlyph(28.dp, ink = if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, active = open)
        }
        DropdownMenu(
            open, { open = false },
            offset = DpOffset(0.dp, (-20).dp),
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 8.dp,
        ) {
            Column(Modifier.width(300.dp).padding(horizontal = 12.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp)) {
                entries.chunked(3).forEachIndexed { row, line ->
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                        line.forEachIndexed { index, entry -> MenuTile(entry, (row * 3 + index) * 25) { pick(entry) } }
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    listOf(MenuEntry(if (focused) "Focus is on" else "Focus", Icons.Rounded.Timer, onFocus), MenuEntry("Settings", Icons.Rounded.Settings, onSettings))
                        .forEachIndexed { index, entry -> MenuPill(entry, index == 0 && focused, (entries.size + index) * 25) { pick(entry) } }
                }
            }
        }
    }
}

@Composable
private fun RowScope.MenuTile(entry: MenuEntry, wait: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.weight(1f).appear(wait).clip(RoundedCornerShape(18.dp)).background(colors.surfaceContainerHighest)
            .clickable(role = Role.Button, onClick = onClick).heightIn(min = 84.dp).padding(horizontal = 4.dp, vertical = 12.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Icon(entry.icon, null, Modifier.size(26.dp), tint = colors.primary)
        Text(entry.label, style = MaterialTheme.typography.labelMedium, color = colors.onSurface, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
private fun RowScope.MenuPill(entry: MenuEntry, on: Boolean, wait: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ink = if (on) colors.onPrimary else colors.onPrimaryContainer
    Row(
        Modifier.weight(1f).appear(wait).clip(CircleShape).background(if (on) colors.primary else colors.primaryContainer)
            .clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 12.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        Icon(entry.icon, null, Modifier.size(22.dp), tint = ink)
        Text(entry.label, style = MaterialTheme.typography.titleSmall, color = ink, maxLines = 1)
    }
}
