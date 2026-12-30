package dev.tessera.launcher.ui.tiles

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.Drawer
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Settings
import dev.tessera.launcher.data.addFavourite
import dev.tessera.launcher.data.collapseAll
import dev.tessera.launcher.data.moveApp
import dev.tessera.launcher.data.removeFavourite
import dev.tessera.launcher.data.suggestions
import dev.tessera.launcher.data.updateDrawer
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.LocalWallpaperVisible
import dev.tessera.launcher.ui.cards.rememberMinute
import dev.tessera.launcher.usage.formatDuration
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Stable
class DrawerModel(val drawer: Drawer, val apps: List<AppEntry>)

@Stable
class TilesModel(val entries: Map<String, AppEntry>, val favourites: List<AppEntry>, val drawers: List<DrawerModel>)

fun tilesModel(state: LauncherState, installed: List<AppEntry>, focused: Boolean): TilesModel {
    val entries = installed.asSequence()
        .filter { it.key !in state.hiddenKeys }
        .filter { !focused || it.packageName in state.focus.allowed }
        .map { app -> state.appPrefs[app.key]?.label?.let { app.copy(label = it) } ?: app }
        .associateBy { it.key }
    return TilesModel(
        entries = entries,
        favourites = state.favourites.mapNotNull(entries::get),
        drawers = state.drawers.map { drawer -> DrawerModel(drawer, drawer.apps.mapNotNull(entries::get)) },
    )
}

@Composable
fun TilesPane(
    state: LauncherState,
    model: TilesModel,
    badges: Map<String, Int>,
    usage: Map<String, Long>,
    focused: Boolean,
    contentPadding: PaddingValues,
    grid: LazyGridState,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onFocus: () -> Unit,
    onPullDown: () -> Unit,
    onDoubleTap: () -> Unit,
    onAppMenu: (AppEntry) -> Unit,
    onDrawerMenu: (Drawer) -> Unit,
    onNewDrawer: () -> Unit,
    onAllApps: () -> Unit,
    onAddToDock: () -> Unit,
    dockEditing: Boolean,
    onDockEditing: (Boolean) -> Unit,
    onGlance: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val actions = LocalActions.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val settings = state.settings
    val drag = remember(grid) { TileDragState(grid) }
    val currentModel by rememberUpdatedState(model)
    val showAll by rememberUpdatedState(onAllApps)
    val doubleTap by rememberUpdatedState(onDoubleTap)
    val openSettings by rememberUpdatedState(onSettings)

    drag.onHold = { ref -> if (ref.section == FAVOURITES) onDockEditing(true) else currentModel.entries[ref.key]?.let(onAppMenu) }
    drag.onArm = { ref -> if (ref.section == FAVOURITES) onDockEditing(true) }
    drag.onDrop = { from, to ->
        val key = from.key
        if (key != null) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            actions.edit { current ->
                when {
                    to.section == FAVOURITES -> current.addFavourite(key, to.key)
                    from.section == FAVOURITES -> current.removeFavourite(key).moveApp(key, to.section, to.key)
                    else -> current.moveApp(key, to.section, to.key)
                }
            }
        }
    }

    val now = rememberMinute()
    val hour = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).hour
    val suggested = remember(model, state.launches, settings.showSuggestions, hour) {
        if (settings.showSuggestions) state.suggestions(model.entries.values.filter { it.key !in state.favourites }, hour, 12) else emptyList()
    }
    val dockBottom = contentPadding.calculateBottomPadding()
    val pullConnection = rememberPullConnection(onPullDown)

    LaunchedEffect(drag.dragging != null) {
        val edge = with(density) { 88.dp.toPx() }
        val covered = with(density) { (dockBottom + dockHeight(settings)).toPx() }
        val step = with(density) { 9.dp.toPx() }
        while (drag.dragging != null) {
            val height = grid.layoutInfo.viewportSize.height - covered
            val y = drag.position.y
            val amount = when {
                drag.target?.section == FAVOURITES -> 0f
                y < edge -> -step * (1 - y / edge).coerceIn(0f, 1f)
                y > height - edge -> step * (1 - (height - y) / edge).coerceIn(0f, 1f)
                else -> 0f
            }
            if (amount != 0f) {
                grid.scrollBy(amount)
                drag.retarget()
            }
            delay(16)
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { doubleTap() }, onLongPress = { openSettings() }) }
            .nestedScroll(pullConnection)
            .onPlaced { drag.pane = it }
            .tileDrag(drag),
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive((settings.iconSize + 28).dp),
            state = grid,
            contentPadding = PaddingValues(top = contentPadding.calculateTopPadding(), bottom = dockBottom + dockHeight(settings) + 8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (focused) {
                item(key = "top", span = { GridItemSpan(maxLineSpan) }, contentType = "top") {
                    Text(
                        focusLabel(state.focus.until(now)),
                        Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                val apps = model.entries.values.toList()
                if (apps.isEmpty()) {
                    item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 24.dp)) {
                            Text("Everything is paused. Calls still come through.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onFocus) { Text("Choose apps to allow") }
                        }
                    }
                }
                items(apps, key = { TileRef("focus", it.key).id }, contentType = { "tile" }) { app ->
                    Tile(app, settings, badges[app.packageName] ?: 0, app.packageName in state.lockedPackages, false, 1f, { actions.launch(app, it) }, { onAppMenu(app) })
                }
            } else {
                if (onGlance != null) item(key = "glance", span = { GridItemSpan(maxLineSpan) }, contentType = "glance") { Glance(settings, onSettings, onGlance) }
                if (suggested.isNotEmpty()) item(key = "suggested", span = { GridItemSpan(maxLineSpan) }, contentType = "suggested") { SuggestedRow(suggested, state, badges, onAppMenu) }
                model.drawers.forEach { section ->
                    val drawer = section.drawer
                    val header = TileRef(drawer.id, null)
                    item(key = header.id, span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                        DrawerHeader(
                            section = section,
                            settings = settings,
                            used = section.apps.distinctBy { it.packageName }.sumOf { usage[it.packageName] ?: 0 },
                            targeted = drag.target == header,
                            onToggle = { actions.edit { s -> s.updateDrawer(drawer.id) { it.copy(collapsed = !it.collapsed) } } },
                            onMenu = { onDrawerMenu(drawer) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    if (!drawer.collapsed) {
                        items(section.apps, key = { TileRef(drawer.id, it.key).id }, contentType = { "tile" }) { app ->
                            val ref = TileRef(drawer.id, app.key)
                            Tile(
                                app, settings, badges[app.packageName] ?: 0, app.packageName in state.lockedPackages,
                                drag.target == ref && drag.dragging != ref, if (drag.dragging == ref) 0.25f else 1f,
                                { actions.launch(app, it) },
                                { drag.hold(ref) },
                                Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
        Surface(
            Modifier.align(Alignment.BottomCenter).padding(bottom = dockBottom).widthIn(max = 620.dp).fillMaxWidth().height(dockHeight(settings)).pointerInput(Unit) {
                var moved = 0f
                detectVerticalDragGestures(
                    onDragStart = { moved = 0f },
                    onDragEnd = { if (moved < -40.dp.toPx()) showAll() },
                ) { _, amount -> moved += amount }
            },
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 3.dp,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (dockEditing) {
                    IconButton(onAddToDock) { Icon(Icons.Rounded.Add, "Add apps to dock", tint = MaterialTheme.colorScheme.primary) }
                } else {
                    IconButton(onSearch) { Icon(Icons.Rounded.Search, "Search", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                Dock(model.favourites, settings, badges, state.lockedPackages, drag, dockEditing, actions::launch, onAddToDock, onAppMenu, { app -> actions.edit { it.removeFavourite(app.key) } }, Modifier.weight(1f))
                if (dockEditing) {
                    IconButton({ onDockEditing(false) }) { Icon(Icons.Rounded.Check, "Finish editing dock", tint = MaterialTheme.colorScheme.primary) }
                } else {
                    HomeMenu(focused, state.drawers.any { !it.collapsed }, onSettings, onAllApps, { onDockEditing(true) }, onNewDrawer, onFocus) { collapse -> actions.edit { it.collapseAll(collapse) } }
                }
            }
        }
        drag.dragging?.key?.let(model.entries::get)?.let { app ->
            val size = (settings.iconSize * 1.15f).dp
            val half = with(density) { size.toPx() / 2 }
            AppIcon(
                app, size, settings.iconPack, settings.iconStyle,
                Modifier.offset { IntOffset((drag.position.x - half).toInt(), (drag.position.y - half * 1.4f).toInt()) },
            )
        }
    }
}

@Composable
fun rememberPullConnection(onPull: () -> Unit): NestedScrollConnection {
    val pull by rememberUpdatedState(onPull)
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    return remember(threshold) {
        object : NestedScrollConnection {
            var pulled = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                pulled = if (consumed.y != 0f || available.y <= 0f) 0f else pulled + available.y
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val fire = pulled > threshold
                pulled = 0f
                if (fire) pull()
                return Velocity.Zero
            }
        }
    }
}

private fun focusLabel(endsAt: Long) = if (endsAt == Long.MAX_VALUE) {
    "Focus"
} else {
    "Focus until " + DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(Instant.ofEpochMilli(endsAt).atZone(ZoneId.systemDefault()))
}

@Composable
private fun Dock(
    apps: List<AppEntry>,
    settings: Settings,
    badges: Map<String, Int>,
    lockedPackages: Set<String>,
    drag: TileDragState,
    editing: Boolean,
    onLaunch: (AppEntry, Rect?) -> Unit,
    onAdd: () -> Unit,
    onAppMenu: (AppEntry) -> Unit,
    onRemove: (AppEntry) -> Unit,
    modifier: Modifier,
) {
    val plain = remember(settings) { settings.copy(showLabels = false) }
    val targeted = drag.target?.section == FAVOURITES
    Box(
        modifier
            .fillMaxHeight()
            .background(if (targeted) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .onPlaced { drag.dock = it },
        Alignment.Center,
    ) {
        if (apps.isEmpty()) {
            TextButton(onAdd) { Text("Add apps to your dock") }
            return@Box
        }
        BoxWithConstraints(contentAlignment = Alignment.Center) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).widthIn(min = maxWidth),
                Arrangement.SpaceEvenly,
                Alignment.CenterVertically,
            ) {
                apps.forEach { app ->
                    key(app.key) {
                        val ref = TileRef(FAVOURITES, app.key)
                        Box(Modifier.width((settings.iconSize + 8).dp).onPlaced { drag.docked[app.key] = it }) {
                            Tile(
                                app, plain, if (editing) 0 else badges[app.packageName] ?: 0, app.packageName in lockedPackages,
                                drag.target == ref && drag.dragging != ref, if (drag.dragging == ref) 0.25f else 1f,
                                { if (editing) onAppMenu(app) else onLaunch(app, it) },
                                { drag.hold(ref) },
                            )
                            if (editing && drag.dragging != ref) {
                                Box(
                                    Modifier.align(Alignment.TopEnd).size(30.dp).clip(CircleShape).clickable(onClickLabel = "Remove") { onRemove(app) }.semantics { contentDescription = "Remove ${app.label} from dock" },
                                    Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Close, null, Modifier.size(20.dp).background(MaterialTheme.colorScheme.error, CircleShape).padding(3.dp), tint = MaterialTheme.colorScheme.onError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeMenu(
    focused: Boolean,
    anyOpen: Boolean,
    onSettings: () -> Unit,
    onAllApps: () -> Unit,
    onEditDock: () -> Unit,
    onNewDrawer: () -> Unit,
    onFocus: () -> Unit,
    onCollapse: (Boolean) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    @Composable
    fun Entry(label: String, icon: ImageVector, action: () -> Unit) = DropdownMenuItem(
        { Text(label, style = MaterialTheme.typography.bodyLarge) },
        {
            open = false
            action()
        },
        leadingIcon = { Icon(icon, null) },
    )
    Box {
        IconButton({ open = true }) {
            Icon(Icons.Rounded.MoreVert, "Menu", tint = if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(open, { open = false }, offset = DpOffset(0.dp, (-20).dp), shape = MaterialTheme.shapes.large, containerColor = MaterialTheme.colorScheme.surfaceContainerHighest) {
            Entry("Settings", Icons.Rounded.Settings, onSettings)
            Entry("All apps", Icons.Rounded.Apps, onAllApps)
            if (!focused) {
                Entry("Edit dock", Icons.Rounded.Edit, onEditDock)
                Entry("New drawer", Icons.Rounded.CreateNewFolder, onNewDrawer)
                Entry(if (anyOpen) "Close all drawers" else "Open all drawers", if (anyOpen) Icons.Rounded.UnfoldLess else Icons.Rounded.UnfoldMore) { onCollapse(anyOpen) }
            }
            Entry("Focus", Icons.Rounded.Timer, onFocus)
        }
    }
}

private fun dockHeight(settings: Settings) = (settings.iconSize + 22).dp

@Composable
private fun DrawerHeader(
    section: DrawerModel,
    settings: Settings,
    used: Long,
    targeted: Boolean,
    onToggle: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val drawer = section.drawer
    val turn by animateFloatAsState(if (drawer.collapsed) -90f else 0f, label = "chevron")
    Row(
        modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(if (targeted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (LocalWallpaperVisible.current) 0.92f else 1f))
            .combinedClickable(onLongClick = onMenu, onClick = onToggle)
            .semantics { stateDescription = if (drawer.collapsed) "Collapsed" else "Expanded" }
            .padding(start = 12.dp)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(20.dp).rotate(turn), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Text(
                drawer.name,
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (drawer.locked) Icon(Icons.Rounded.Lock, "Locked", Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
        }
        if (settings.showUsage && used >= 60_000) {
            Text(formatDuration(used), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (drawer.collapsed) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                section.apps.take(4).forEach { AppIcon(it, 22.dp, settings.iconPack, settings.iconStyle) }
            }
        }
        IconButton(onMenu) { Icon(Icons.Rounded.MoreHoriz, "${drawer.name} options", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

private class CoordinatesHolder(var value: LayoutCoordinates? = null)

@Composable
fun Tile(
    app: AppEntry,
    settings: Settings,
    badge: Int,
    locked: Boolean,
    targeted: Boolean,
    opacity: Float,
    onClick: (Rect?) -> Unit,
    onHold: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val holder = remember { CoordinatesHolder() }
    val description = buildString {
        append(app.label)
        if (app.isWork) append(", work")
        if (locked) append(", locked")
        if (badge > 0 && settings.showBadges) append(if (badge == 1) ", 1 notification" else ", $badge notifications")
    }
    Column(
        modifier
            .fillMaxWidth()
            .alpha(opacity)
            .clip(MaterialTheme.shapes.medium)
            .then(if (targeted) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium) else Modifier)
            .combinedClickable(
                onLongClick = onHold,
                onClick = { onClick(holder.value?.takeIf { it.isAttached }?.boundsInWindow()) },
            )
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.onPlaced { holder.value = it }) {
            AppIcon(app, settings.iconSize.dp, settings.iconPack, settings.iconStyle)
            if (badge > 0 && settings.showBadges) Badge(badge, Modifier.align(Alignment.TopEnd))
            if (locked) {
                Icon(
                    Icons.Rounded.Lock,
                    null,
                    Modifier.align(Alignment.BottomEnd).size(18.dp).background(MaterialTheme.colorScheme.background, CircleShape).padding(3.dp),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
        if (settings.showLabels) TileLabel(app.label)
    }
}

@Composable
private fun TileLabel(label: String) = Text(
    label,
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onBackground,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    textAlign = TextAlign.Center,
)

@Composable
private fun Badge(count: Int, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Box(modifier.size(size).background(MaterialTheme.colorScheme.primary, CircleShape), Alignment.Center) {
        Text(if (count > 9) "9+" else "$count", color = MaterialTheme.colorScheme.onPrimary, fontSize = 10.sp, lineHeight = 10.sp)
    }
}
