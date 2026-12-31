package dev.tessera.launcher.ui.tiles

import android.content.pm.ShortcutInfo
import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.apps.render
import dev.tessera.launcher.data.APP_BOX_ID
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.AppPair
import dev.tessera.launcher.data.DrawerStyle
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Mark
import dev.tessera.launcher.data.MarkStyle
import dev.tessera.launcher.data.PinnedShortcut
import dev.tessera.launcher.data.TileSize
import dev.tessera.launcher.data.addFavourite
import dev.tessera.launcher.data.addPair
import dev.tessera.launcher.data.deleteDrawer
import dev.tessera.launcher.data.moveApp
import dev.tessera.launcher.data.pairOf
import dev.tessera.launcher.data.removeFavourite
import dev.tessera.launcher.data.shownGlyph
import dev.tessera.launcher.data.sortDrawerByName
import dev.tessera.launcher.data.sortDrawerByUse
import dev.tessera.launcher.data.updateApp
import dev.tessera.launcher.data.updateDrawer
import dev.tessera.launcher.graph
import dev.tessera.launcher.guard.Verdict
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.TextPrompt
import dev.tessera.launcher.ui.currentLocale
import dev.tessera.launcher.ui.motion.GlyphIcon
import dev.tessera.launcher.ui.motion.Unfold
import dev.tessera.launcher.ui.motion.rise
import dev.tessera.launcher.ui.touch.FilterChip
import dev.tessera.launcher.ui.touch.IconButton
import dev.tessera.launcher.ui.touch.Switch
import dev.tessera.launcher.usage.AppStats
import dev.tessera.launcher.usage.DayUsage
import dev.tessera.launcher.usage.formatDuration
import java.time.format.TextStyle
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class ShortcutRow(val info: ShortcutInfo, val icon: ImageBitmap?)

@Composable
fun AppSheet(app: AppEntry, state: LauncherState, suggested: Boolean, onEditDock: () -> Unit, onDismiss: () -> Unit) {
    val pair = state.pairOf(app.key)
    if (pair != null) return PairSheet(app, pair, state, onEditDock, onDismiss)
    val context = LocalContext.current
    val actions = LocalActions.current
    val graph = context.graph
    val prefs = state.appPrefs[app.key]
    val drawer = state.drawers.firstOrNull { app.key in it.apps }
    val shownDrawer = drawer?.takeIf { it in state.homeDrawers }
    val favourite = app.key in state.favourites
    var moving by remember { mutableStateOf(false) }
    var limiting by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var drawing by remember { mutableStateOf(false) }
    var marking by remember { mutableStateOf(false) }
    var sizing by remember { mutableStateOf(false) }
    var pausing by remember { mutableStateOf(false) }
    var pairing by remember { mutableStateOf(false) }
    val stats by produceState<AppStats?>(null, app.packageName) { value = graph.usage.stats(app.packageName) }

    val shortcuts by produceState(emptyList<ShortcutRow>(), app.key) {
        value = withContext(Dispatchers.IO) { graph.apps.shortcuts(app).map { ShortcutRow(it, graph.apps.shortcutIcon(it)?.render(72)) } }
    }
    val week by produceState(emptyList<DayUsage>(), app.packageName) { value = graph.usage.week(app.packageName) }

    fun closing(action: () -> Unit) = {
        action()
        onDismiss()
    }

    ModalBottomSheet(onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(bottom = 24.dp)) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                AppIcon(app, 48.dp, state.settings.iconPack, state.settings.iconStyle)
                Column {
                    Text(app.label, style = MaterialTheme.typography.titleLarge)
                    Text(
                        listOfNotNull(if (app.isWork) "Work" else null, shownDrawer?.name).joinToString(", "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (week.any { it.millis > 0 }) WeekChart(week, Modifier.padding(horizontal = 12.dp, vertical = 12.dp))
            stats?.let { found ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 8.dp), Arrangement.spacedBy(24.dp)) {
                    listOfNotNull(
                        formatDuration(week.sumOf { it.millis }) to "this week",
                        "${found.opens}" to "opened in 7 days",
                        found.bytes?.let { Formatter.formatShortFileSize(context, it) to "storage" },
                    ).forEach { (value, name) ->
                        Column {
                            Text(value, style = MaterialTheme.typography.titleMedium)
                            Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            shortcuts.forEach { row ->
                ActionRow(
                    (row.info.shortLabel ?: row.info.longLabel ?: "").toString(),
                    onClick = closing {
                        graph.scope.launch(Dispatchers.Main) {
                            if (graph.guard.check(app.packageName) == Verdict.Allow) graph.apps.launchShortcut(row.info) else actions.launch(app)
                        }
                    },
                    trailing = {
                        row.icon?.let { Image(it, null, Modifier.size(26.dp)) }
                        val pinned = state.shortcuts.any { it.packageName == app.packageName && it.id == row.info.id && it.userSerial == app.userSerial }
                        val label = (row.info.shortLabel ?: row.info.longLabel ?: "").toString()
                        IconButton({
                            graph.togglePin(PinnedShortcut(app.packageName, row.info.id, app.userSerial, label))
                            if (!pinned) actions.message("Pinned to your cards")
                        }) {
                            Icon(if (pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin, if (pinned) "Unpin $label" else "Pin $label", Modifier.size(20.dp), tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                )
            }
            if (suggested) ActionRow("Hide suggested apps", Icons.Rounded.VisibilityOff, "Turn this row back on in Settings, under Apps", onClick = closing { actions.edit { it.copy(settings = it.settings.copy(showSuggestions = false)) } })
            ActionRow(
                if (favourite) "Remove from dock" else "Add to dock",
                if (favourite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                onClick = closing { actions.edit { if (favourite) it.removeFavourite(app.key) else it.addFavourite(app.key) } },
            )
            if (favourite) ActionRow("Edit dock", Icons.Rounded.Edit, onClick = closing(onEditDock))
            val size = prefs?.size ?: TileSize.Normal
            ActionRow("Tile size", Icons.Rounded.AspectRatio, size.title, onClick = { sizing = !sizing })
            Unfold(sizing) {
                Column {
                    Text("Bigger tiles show a larger icon and what's new, such as messages, music or your next event.", Modifier.padding(horizontal = 14.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                        TileSize.entries.forEach { choice ->
                            FilterChip(size == choice, { actions.edit { s -> s.updateApp(app.key) { it.copy(size = choice) } } }, { Text(choice.title) }, leadingIcon = {
                                val ink = LocalContentColor.current
                                Box(Modifier.size((choice.columns * 7).dp, (choice.rows * 7).dp).background(ink, RoundedCornerShape(2.dp)))
                            })
                        }
                    }
                }
            }
            val mark = prefs?.mark
            ActionRow("Important app", Icons.Rounded.PriorityHigh, mark?.style?.title ?: "Off", onClick = { marking = !marking })
            Unfold(marking) {
                Column {
                    fun set(next: Mark?) = actions.edit { s -> s.updateApp(app.key) { it.copy(mark = next) } }
                    Text("Make this app stand out.", Modifier.padding(horizontal = 14.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                        FilterChip(mark == null, { set(null) }, { Text("Off") })
                        MarkStyle.entries.forEach { style -> FilterChip(mark?.style == style, { set(Mark(style, mark?.colour)) }, { Text(style.title) }) }
                    }
                    if (mark != null) ColourPicker(mark.colour) { set(mark.copy(colour = it)) }
                }
            }
            ActionRow("Move to drawer", Icons.Rounded.Folder, onClick = { moving = !moving })
            Unfold(moving) {
                FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                    state.drawers.forEach { target ->
                        FilterChip(
                            target.id == drawer?.id,
                            closing { if (target.id != drawer?.id) actions.edit { it.moveApp(app.key, target.id) } },
                            { Text(if (target in state.homeDrawers) target.name else "No drawer") },
                        )
                    }
                }
            }
            val limit = prefs?.limitMinutes ?: 0
            ActionRow("Daily limit", Icons.Rounded.HourglassBottom, if (limit > 0) formatDuration(limit * 60_000L) else "Off", onClick = { limiting = !limiting })
            Unfold(limiting) { Column {
                val allowed = remember { graph.usage.allowed() }
                if (!allowed) {
                    Text(
                        "Allow usage access in Settings, Permissions to use limits.",
                        Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                    listOf(0, 10, 15, 30, 45, 60, 90, 120).forEach { minutes ->
                        FilterChip(
                            limit == minutes,
                            { actions.edit { s -> s.updateApp(app.key) { it.copy(limitMinutes = minutes) } } },
                            { Text(if (minutes == 0) "Off" else formatDuration(minutes * 60_000L)) },
                            enabled = allowed || minutes == 0,
                        )
                    }
                }
            } }
            val pause = prefs?.pauseSeconds ?: 0
            ActionRow("Pause before opening", Icons.Rounded.SelfImprovement, if (pause > 0) "$pause seconds" else "Off", onClick = { pausing = !pausing })
            Unfold(pausing) {
                Column {
                    Text(
                        "Wait a moment and decide if you still want to open it." + if (graph.guard.serviceEnabled()) "" else " Turn on the guard service in Settings to pause it outside Tessera too.",
                        Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                        listOf(0, 3, 5, 10, 20, 30).forEach { seconds ->
                            FilterChip(pause == seconds, { actions.edit { s -> s.updateApp(app.key) { it.copy(pauseSeconds = seconds) } } }, { Text(if (seconds == 0) "Off" else "$seconds s") })
                        }
                    }
                }
            }
            if (!app.isWork) ActionRow("Pair with another app", Icons.Rounded.Splitscreen, "One tile that opens both side by side", onClick = { pairing = true })
            val viaDrawer = drawer?.locked == true
            LockRow("Lock app", prefs?.locked == true || viaDrawer, if (viaDrawer) "Locked with ${drawer.name}" else null, !viaDrawer) { locked ->
                actions.edit { s -> s.updateApp(app.key) { it.copy(locked = locked) } }
            }
            ActionRow("Change icon", Icons.Rounded.Palette, onClick = { drawing = !drawing })
            Unfold(drawing) {
                GlyphPicker(prefs?.glyph, "Use the app's own icon", MaterialTheme.colorScheme.primary, { glyph -> actions.edit { s -> s.updateApp(app.key) { it.copy(glyph = glyph) } } })
            }
            ActionRow("Rename", Icons.Rounded.Edit, onClick = { renaming = true })
            ActionRow(
                "Hide app",
                Icons.Rounded.VisibilityOff,
                onClick = closing {
                    actions.edit { s -> s.updateApp(app.key) { it.copy(hidden = true) } }
                    actions.message("Hidden. Find it in Settings, Hidden apps.")
                },
            )
            ActionRow("App info", Icons.Rounded.Info, onClick = closing { graph.apps.showInfo(app) })
            ActionRow(
                "Uninstall",
                Icons.Rounded.Delete,
                tint = MaterialTheme.colorScheme.error,
                onClick = closing { actions.open(graph.apps.uninstallIntent(app)) },
            )
        }
    }
    if (pairing) {
        PairPicker(app, state, { pairing = false }) { other ->
            actions.edit { it.addPair(AppPair(UUID.randomUUID().toString(), app.key, other.key)) }
            actions.message("Pair added next to ${app.label}")
            onDismiss()
        }
    }
    if (renaming) {
        TextPrompt("Rename app", app.label, "Save", allowEmpty = true, onDismiss = { renaming = false }) { name ->
            actions.edit { s -> s.updateApp(app.key) { it.copy(label = name.ifBlank { null }) } }
        }
    }
}

@Composable
private fun LockRow(title: String, locked: Boolean, detail: String?, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val actions = LocalActions.current
    val guard = LocalContext.current.graph.guard
    val change: (Boolean) -> Unit = { next ->
        when {
            !guard.canAuthenticate() && next -> actions.message("Set a screen lock on this device first.")
            next -> onChange(true)
            else -> actions.authenticate("Remove lock") { onChange(false) }
        }
    }
    ActionRow(title, Icons.Rounded.Lock, detail, onClick = if (enabled) ({ change(!locked) }) else null) {
        Switch(locked, change, enabled = enabled)
    }
}

@Composable
fun WeekChart(week: List<DayUsage>, modifier: Modifier = Modifier) {
    val peak = week.maxOf { it.millis }.coerceAtLeast(1)
    val today = week.last()
    val locale = currentLocale()
    Column(modifier.semantics(mergeDescendants = true) { contentDescription = "Used ${formatDuration(today.millis)} today" }) {
        Text(
            "${formatDuration(today.millis)} today, ${formatDuration(week.sumOf { it.millis } / week.size)} daily average",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.fillMaxWidth().padding(top = 10.dp).height(72.dp), Arrangement.spacedBy(6.dp), Alignment.Bottom) {
            week.forEach { day ->
                val height by rise(day.millis.toFloat() / peak)
                Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.Bottom, Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f).fillMaxWidth(), Alignment.BottomCenter) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(height.coerceAtLeast(0.03f))
                                .background(
                                    if (day === today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    RoundedCornerShape(4.dp),
                                ),
                        )
                    }
                    Text(
                        day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun DrawerSheet(id: String, state: LauncherState, onDismiss: () -> Unit) {
    val actions = LocalActions.current
    val drawer = state.drawers.firstOrNull { it.id == id } ?: return onDismiss()
    val installed by LocalContext.current.graph.apps.installed.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf(false) }
    var drawing by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(bottom = 24.dp)) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 4.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).background(drawer.tint().copy(alpha = 0.2f), RoundedCornerShape(16.dp)), Alignment.Center) {
                    GlyphIcon(drawer.shownGlyph, 34.dp, drawer.tint(), repeatAfter = 2_000)
                }
                Text(drawer.name, style = MaterialTheme.typography.titleLarge)
            }
            ActionRow("Icon and colour", Icons.Rounded.Palette, onClick = { drawing = !drawing })
            Unfold(drawing) {
                Column {
                    ColourPicker(drawer.accent) { accent -> actions.edit { s -> s.updateDrawer(id) { it.copy(accent = accent) } } }
                    GlyphPicker(drawer.glyph, if (state.settings.drawerStyle == DrawerStyle.Plain) "No icon" else "Choose from the name", drawer.tint(), { glyph -> actions.edit { s -> s.updateDrawer(id) { it.copy(glyph = glyph) } } })
                }
            }
            ActionRow("Rename", Icons.Rounded.Edit, onClick = { renaming = true })
            if (drawer.apps.size > 1) {
                ActionRow("Sort by name", Icons.Rounded.SortByAlpha, onClick = {
                    actions.edit { it.sortDrawerByName(id, installed) }
                    onDismiss()
                })
                ActionRow("Sort by most used", Icons.AutoMirrored.Rounded.TrendingUp, onClick = {
                    actions.edit { it.sortDrawerByUse(id) }
                    onDismiss()
                })
            }
            LockRow("Lock drawer", drawer.locked, "Every app in it needs your fingerprint, face or PIN", true) { locked ->
                actions.edit { s -> s.updateDrawer(id) { it.copy(locked = locked) } }
            }
            if (id != APP_BOX_ID || drawer.apps.isEmpty()) {
                ActionRow(
                    "Delete drawer",
                    Icons.Rounded.Delete,
                    if (drawer.apps.isEmpty()) null else "Its apps stay in All apps",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = {
                        actions.edit { it.deleteDrawer(id) }
                        onDismiss()
                    },
                )
            }
        }
    }
    if (renaming) {
        TextPrompt("Rename drawer", drawer.name, "Save", onDismiss = { renaming = false }) { name ->
            actions.edit { s -> s.updateDrawer(id) { it.copy(name = name) } }
        }
    }
}
