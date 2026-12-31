package dev.tessera.launcher.ui.tiles

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.Drawer
import dev.tessera.launcher.data.DrawerPosition
import dev.tessera.launcher.data.DrawerSide
import dev.tessera.launcher.data.DrawerStyle
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Motion
import dev.tessera.launcher.data.Settings
import dev.tessera.launcher.data.SwipeDownAction
import dev.tessera.launcher.data.SwipeUpAction
import dev.tessera.launcher.data.TileSize
import dev.tessera.launcher.data.addFavourite
import dev.tessera.launcher.data.collapseAll
import dev.tessera.launcher.data.moveApp
import dev.tessera.launcher.data.orderDrawers
import dev.tessera.launcher.data.removeFavourite
import dev.tessera.launcher.data.shiftDrawer
import dev.tessera.launcher.data.shownGlyph
import dev.tessera.launcher.data.suggestions
import dev.tessera.launcher.data.updateDrawer
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.LocalCardOpacity
import dev.tessera.launcher.ui.LocalWallpaperVisible
import dev.tessera.launcher.ui.cards.rememberMinute
import dev.tessera.launcher.ui.motion.GlyphIcon
import dev.tessera.launcher.ui.motion.LocalMotion
import dev.tessera.launcher.ui.motion.Pop
import dev.tessera.launcher.ui.motion.Swap
import dev.tessera.launcher.ui.motion.appear
import dev.tessera.launcher.ui.motion.glide
import dev.tessera.launcher.ui.motion.moving
import dev.tessera.launcher.ui.motion.pressable
import dev.tessera.launcher.ui.motion.wiggle
import dev.tessera.launcher.ui.settings.moved
import dev.tessera.launcher.ui.theme.inkOn
import dev.tessera.launcher.ui.touch.IconButton
import dev.tessera.launcher.ui.touch.TextButton
import dev.tessera.launcher.ui.touch.clickable
import dev.tessera.launcher.ui.touch.combinedClickable
import dev.tessera.launcher.usage.formatDuration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs
import kotlinx.coroutines.delay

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
        .let { apps ->
            val pairs = state.pairs.mapNotNull { it.entry(apps) }
            if (pairs.isEmpty()) apps else (apps.values + pairs).sortedBy { it.label.lowercase() }.associateBy { it.key }
        }
    return TilesModel(
        entries = entries,
        favourites = state.favourites.mapNotNull(entries::get),
        drawers = state.homeDrawers.map { drawer -> DrawerModel(drawer, drawer.apps.mapNotNull(entries::get)) },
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
    onMenuOpened: () -> Unit,
    onDrawerToggle: () -> Unit,
    onSettings: () -> Unit,
    onFocus: () -> Unit,
    onPullDown: (Boolean) -> Unit,
    onDoubleTap: () -> Unit,
    onAppMenu: (AppEntry) -> Unit,
    onSuggestedMenu: (AppEntry) -> Unit,
    onDrawerMenu: (Drawer) -> Unit,
    onGames: () -> Unit,
    onNewDrawer: () -> Unit,
    onFillDrawer: (Drawer) -> Unit,
    onAllApps: () -> Unit,
    onNews: () -> Unit,
    onSwipeUp: () -> Unit,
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
    val showAll by rememberUpdatedState(onSwipeUp)
    val doubleTap by rememberUpdatedState(onDoubleTap)
    val openSettings by rememberUpdatedState(onSettings)

    var order by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(state.homeDrawers.map { it.id }) { order = null }
    val lifted = drag.dragging?.takeIf { it.key == null }?.section
    val sections = remember(model, order) { order?.let { ids -> model.drawers.sortedBy { ids.indexOf(it.drawer.id) } } ?: model.drawers }
    drag.onPass = { from, to ->
        val ids = order ?: currentModel.drawers.map { it.drawer.id }
        order = ids.moved(ids.indexOf(from), ids.indexOf(to))
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }
    drag.onSettle = {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        order?.let { ids -> actions.edit { it.orderDrawers(ids) } }
    }
    drag.onHold = { ref ->
        when {
            ref.section == FAVOURITES -> onDockEditing(true)
            ref.key == null -> currentModel.drawers.firstOrNull { it.drawer.id == ref.section }?.let { onDrawerMenu(it.drawer) }
            else -> currentModel.entries[ref.key]?.let(onAppMenu)
        }
    }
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
    val suggested = remember(model, state.launches, settings.showSuggestions, settings.suggestDocked, hour) {
        if (settings.showSuggestions) state.suggestions(model.entries.values.toList(), hour, 12) else emptyList()
    }
    val dockBottom = contentPadding.calculateBottomPadding()
    val anyOpen = state.homeDrawers.any { !it.collapsed }
    val opened = remember { HashMap<String, Long>() }
    val collapse: (Boolean) -> Unit = { closed ->
        if (!closed) state.homeDrawers.forEach { if (it.collapsed) opened[it.id] = SystemClock.uptimeMillis() }
        actions.edit { it.collapseAll(closed) }
    }
    val pullConnection = rememberPullConnection(grid, {
        if (settings.swipeUp != SwipeUpAction.Nothing) haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
        onSwipeUp()
    }) {
        val left = drag.startedLeft
        if (anyOpen && !focused || settings.pullDown(left) != SwipeDownAction.Nothing) haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
        if (anyOpen && !focused) {
            collapse(true)
        } else {
            onPullDown(left)
        }
    }
    val pinned = if (focused) 1 else (if (onGlance != null) 1 else 0) + (if (suggested.isNotEmpty()) 1 else 0)
    val arrangement = remember(settings.drawerPosition, pinned) { DrawerArrangement(settings.drawerPosition, pinned) }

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

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { doubleTap() }, onLongPress = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                openSettings()
            }) }
            .nestedScroll(pullConnection)
            .onPlaced { drag.pane = it }
            .tileDrag(drag),
    ) {
        val columns = (maxWidth / settings.cellWidth.dp).toInt().coerceAtLeast(1)
        val cell = with(density) { maxWidth.toPx() } / columns
        val direction = LocalLayoutDirection.current
        val gridDirection = if (settings.drawerSide == DrawerSide.Right) LayoutDirection.Rtl else direction
        fun shift(index: Int, count: Int): Float {
            if (settings.drawerSide != DrawerSide.Centre || index / columns < (count - 1) / columns) return 0f
            return (columns - 1 - (count - 1) % columns) * cell / 2
        }
        drag.shift = { ref ->
            val apps = currentModel.drawers.firstOrNull { it.drawer.id == ref.section }?.apps.orEmpty()
            val index = apps.indexOfFirst { it.key == ref.key }
            if (index < 0) 0f else shift(index, apps.size + 1)
        }
        CompositionLocalProvider(LocalLayoutDirection provides gridDirection) { LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = grid,
            verticalArrangement = arrangement,
            contentPadding = PaddingValues(top = contentPadding.calculateTopPadding(), bottom = dockBottom + dockHeight(settings) + 8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (focused) {
                item(key = "top", span = { GridItemSpan(maxLineSpan) }, contentType = "top") {
                    Text(
                        focusLabel(state.focus.modeAt(now).name, state.focus.until(now)),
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
                if (onGlance != null) item(key = "glance", span = { GridItemSpan(maxLineSpan) }, contentType = "glance") { CompositionLocalProvider(LocalLayoutDirection provides direction) { Glance(settings, onSettings, onGlance) } }
                if (suggested.isNotEmpty()) item(key = "suggested", span = { GridItemSpan(maxLineSpan) }, contentType = "suggested") { SuggestedRow(suggested, state, badges, onSuggestedMenu) }
                sections.forEachIndexed { place, section ->
                    val drawer = section.drawer
                    val header = TileRef(drawer.id, null)
                    item(key = header.id, span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                        CompositionLocalProvider(LocalDrawerHue provides if (settings.rainbowDrawers) place else null) { DrawerHeader(
                            section = section,
                            settings = settings,
                            used = section.apps.distinctBy { it.packageName }.sumOf { usage[it.packageName] ?: 0 },
                            targeted = drag.target == header,
                            place = place,
                            onToggle = {
                                onDrawerToggle()
                                if (drawer.collapsed) opened[drawer.id] = SystemClock.uptimeMillis()
                                actions.edit { s -> s.updateDrawer(drawer.id) { it.copy(collapsed = !it.collapsed) } }
                            },
                            closed = drawer.collapsed || lifted != null,
                            onHold = { drag.hold(header) },
                            modifier = moving().alpha(if (lifted == drawer.id) 0.3f else 1f).semantics {
                                customActions = listOf(-1 to "Move up", 1 to "Move down").map { (by, label) ->
                                    CustomAccessibilityAction(label) {
                                        actions.edit { it.shiftDrawer(drawer.id, by) }
                                        true
                                    }
                                }
                            },
                        ) }
                    }
                    if (!drawer.collapsed && lifted == null && section.apps.any { (state.appPrefs[it.key]?.size ?: TileSize.Normal) != TileSize.Normal }) {
                        item(key = "packed|${drawer.id}", span = { GridItemSpan(maxLineSpan) }, contentType = "packed") {
                            PackedTiles(section, state, badges, usage, drag, columns, { onFillDrawer(drawer) }, moving())
                        }
                    } else if (!drawer.collapsed && lifted == null) {
                        itemsIndexed(section.apps, key = { _, app -> TileRef(drawer.id, app.key).id }, contentType = { _, _ -> "tile" }) { index, app ->
                            val ref = TileRef(drawer.id, app.key)
                            Tile(
                                app, settings, badges[app.packageName] ?: 0, app.packageName in state.lockedPackages,
                                drag.target == ref && drag.dragging != ref, if (drag.dragging == ref) 0.25f else 1f,
                                { actions.launch(app, it) },
                                { drag.hold(ref) },
                                moving().graphicsLayer { translationX = shift(index, section.apps.size + 1) }
                                    .appear(index.coerceAtMost(16) * 18, remember { SystemClock.uptimeMillis() - (opened[drawer.id] ?: 0) < 600 }),
                            )
                        }
                        item(key = "add|${drawer.id}", contentType = "add") {
                            AddTile(
                                drawer.name, settings, { onFillDrawer(drawer) },
                                moving().graphicsLayer { translationX = shift(section.apps.size, section.apps.size + 1) }
                                    .appear(section.apps.size.coerceAtMost(16) * 18, remember { SystemClock.uptimeMillis() - (opened[drawer.id] ?: 0) < 600 }),
                            )
                        }
                    }
                }
            }
        } }
        Surface(
            Modifier.align(Alignment.BottomCenter).padding(bottom = dockBottom).widthIn(max = 620.dp).fillMaxWidth().height(dockHeight(settings)).pointerInput(Unit) {
                var moved = 0f
                detectVerticalDragGestures(
                    onDragStart = { moved = 0f },
                    onDragEnd = {
                        if (moved < -40.dp.toPx()) {
                            haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                            showAll()
                        }
                    },
                ) { _, amount -> moved += amount }
            },
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 3.dp,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pop(dockEditing) {
                    IconButton(onAddToDock) { Icon(Icons.Rounded.Add, "Add apps to dock", tint = MaterialTheme.colorScheme.primary) }
                }
                Dock(model.favourites, settings, badges, state.lockedPackages, drag, dockEditing, actions::launch, onAddToDock, onAppMenu, { app -> actions.edit { it.removeFavourite(app.key) } }, Modifier.weight(1f))
                Swap(dockEditing) { editing ->
                    if (editing) {
                        IconButton({ onDockEditing(false) }) { Icon(Icons.Rounded.Check, "Finish editing dock", tint = MaterialTheme.colorScheme.primary) }
                    } else {
                        SearchButton(onSearch, onMenuOpened, focused, anyOpen, onSettings, onAllApps, { onDockEditing(true) }, onNewDrawer, onNews.takeIf { state.feeds.isNotEmpty() }, onGames, onFocus, collapse)
                    }
                }
            }
        }
        model.drawers.firstOrNull { it.drawer.id == lifted }?.drawer?.let { drawer ->
            Row(
                Modifier.offset { IntOffset(0, (drag.position.y - 40.dp.toPx()).toInt()) }.fillMaxWidth().padding(horizontal = 6.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium).height(54.dp).padding(horizontal = 12.dp),
                Arrangement.spacedBy(12.dp),
                Alignment.CenterVertically,
            ) {
                GlyphIcon(drawer.shownGlyph, 24.dp, drawer.tint(), onAppear = false)
                Text(drawer.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

private class DrawerArrangement(private val position: DrawerPosition, private val pinned: Int) : Arrangement.Vertical {
    override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        val spare = (totalSize - sizes.sum()).coerceAtLeast(0)
        val gap = when (position) {
            DrawerPosition.Top -> 0
            DrawerPosition.Centre -> spare / 2
            DrawerPosition.Bottom -> spare
        }
        var at = 0
        sizes.forEachIndexed { index, size ->
            if (index == pinned) at += gap
            outPositions[index] = at
            at += size
        }
    }
}

@Composable
fun rememberPullConnection(grid: LazyGridState, onPush: (() -> Unit)? = null, onPull: () -> Unit): NestedScrollConnection {
    val pull by rememberUpdatedState(onPull)
    val push by rememberUpdatedState(onPush)
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    return remember(threshold, grid) {
        object : NestedScrollConnection {
            var pulled = 0f
            var scrolled = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                scrolled += abs(consumed.y)
                pulled += available.y
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val blocked = scrolled > threshold
                val moved = if (blocked) 0f else pulled
                pulled = 0f
                scrolled = 0f
                val flick = if (blocked || abs(available.y) < threshold * 8 || moved * available.y < 0) 0f else available.y
                val way = if (abs(moved) > threshold) moved else flick
                if (way > 0 && !grid.canScrollBackward) pull() else if (way < 0 && !grid.canScrollForward) push?.invoke()
                return Velocity.Zero
            }
        }
    }
}

private fun focusLabel(name: String, endsAt: Long) = if (endsAt == Long.MAX_VALUE) {
    name
} else {
    "$name until " + DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(Instant.ofEpochMilli(endsAt).atZone(ZoneId.systemDefault()))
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
    val plain = remember(settings) { settings.copy(showLabels = false, iconSize = settings.dockIcon) }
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
                apps.forEachIndexed { index, app ->
                    key(app.key) {
                        val ref = TileRef(FAVOURITES, app.key)
                        Box(Modifier.glide().width(settings.dockSlot.dp).onPlaced { drag.docked[app.key] = it }.wiggle(editing && drag.dragging != ref, index)) {
                            Tile(
                                app, plain, if (editing) 0 else badges[app.packageName] ?: 0, app.packageName in lockedPackages,
                                drag.target == ref && drag.dragging != ref, if (drag.dragging == ref) 0.25f else 1f,
                                { if (editing) onAppMenu(app) else onLaunch(app, it) },
                                { drag.hold(ref) },
                            )
                            Pop(editing && drag.dragging != ref, Modifier.align(Alignment.TopEnd)) {
                                Box(
                                    Modifier.size(30.dp).clip(CircleShape).clickable(onClickLabel = "Remove") { onRemove(app) }.semantics { contentDescription = "Remove ${app.label} from dock" },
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

private fun dockHeight(settings: Settings) = (settings.dockSlot + 14).dp

private fun tilePadding(settings: Settings): Dp = (5 + settings.gap).dp

@Composable
internal fun tileHeight(settings: Settings): Dp {
    val label = if (settings.showLabels) with(LocalDensity.current) { MaterialTheme.typography.labelMedium.lineHeight.toDp() } + 6.dp else 0.dp
    return settings.iconSize.dp + tilePadding(settings) * 2 + label
}

@Composable
private fun DrawerHeader(
    section: DrawerModel,
    settings: Settings,
    used: Long,
    targeted: Boolean,
    place: Int,
    closed: Boolean,
    onToggle: () -> Unit,
    onHold: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val drawer = section.drawer
    val tint = drawer.tint()
    val centred = settings.drawerSide == DrawerSide.Centre
    val source = remember { MutableInteractionSource() }
    val surface = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (LocalWallpaperVisible.current) LocalCardOpacity.current else 1f)
    val filled = settings.drawerStyle == DrawerStyle.Filled
    val plain = settings.drawerStyle == DrawerStyle.Plain
    val rest = when (settings.drawerStyle) {
        DrawerStyle.Card -> surface
        DrawerStyle.Plain -> Color.Transparent
        DrawerStyle.Filled -> tint.copy(alpha = if (LocalWallpaperVisible.current) LocalCardOpacity.current else 1f)
    }
    val ink = if (filled) inkOn(tint) else MaterialTheme.colorScheme.onSurface
    val quiet = if (filled) ink.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
    val back by animateColorAsState(if (targeted) MaterialTheme.colorScheme.primaryContainer else rest, label = "drawer")
    val chip by animateFloatAsState(if (!settings.drawerIconBackground) 0f else if (closed) 0.13f else 0.3f, label = "chip")
    Row(
        modifier
            .fillMaxWidth()
            .padding(vertical = settings.gap.dp)
            .pressable(source, 0.97f)
            .clip(MaterialTheme.shapes.medium)
            .background(back)
            .combinedClickable(source, LocalIndication.current, onLongClick = onHold, onClick = onToggle)
            .semantics { stateDescription = if (drawer.collapsed) "Collapsed" else "Expanded" }
            .padding(start = 8.dp, end = 12.dp)
            .heightIn(min = 50.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (centred) Box(Modifier.size(28.dp))
        Row(Modifier.weight(1f), Arrangement.spacedBy(10.dp, if (centred) Alignment.CenterHorizontally else Alignment.Start), Alignment.CenterVertically) {
            if (!plain || drawer.glyph != null) Box(Modifier.size(36.dp).background((if (filled) ink else tint).copy(alpha = chip), RoundedCornerShape((settings.corners * 0.55f).dp)), Alignment.Center) {
                GlyphIcon(drawer.shownGlyph, if (settings.drawerIconBackground) 23.dp else 27.dp, if (filled) ink else tint, trigger = drawer.collapsed, wait = place * 70, repeatAfter = 7_000)
            }
            Text(
                drawer.name,
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.titleMedium,
                color = if (plain) MaterialTheme.colorScheme.onBackground else ink,
                fontSize = if (plain) 20.sp else TextUnit.Unspecified,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (drawer.locked) Icon(Icons.Rounded.Lock, "Locked", Modifier.size(14.dp), tint = if (filled) ink else MaterialTheme.colorScheme.primary)
        }
        if (settings.showUsage && used >= 60_000 && !centred) {
            Text(formatDuration(used), style = MaterialTheme.typography.bodyMedium, color = quiet)
        }
        if (!centred && !plain) Pop(closed) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                section.apps.take(4).forEach { AppIcon(it, 22.dp, settings.iconPack, settings.iconStyle, tint = if (filled) ink else null) }
            }
        }
        ToggleArrow(drawer.collapsed, if (filled) ink else tint, centred)
    }
}

@Composable
private fun ToggleArrow(collapsed: Boolean, tint: Color, keepSpace: Boolean) {
    var last by remember { mutableStateOf(collapsed) }
    var shown by remember { mutableStateOf(false) }
    val travel = remember { Animatable(0f) }
    val still = LocalMotion.current == Motion.Off
    LaunchedEffect(collapsed) {
        if (last == collapsed) return@LaunchedEffect
        last = collapsed
        shown = true
        if (still) {
            delay(700)
        } else {
            repeat(2) {
                travel.snapTo(-1f)
                travel.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            }
        }
        shown = false
    }
    Box(if (keepSpace) Modifier.size(28.dp) else Modifier, Alignment.Center) {
        AnimatedVisibility(
            shown,
            enter = if (still) EnterTransition.None else fadeIn() + expandHorizontally(),
            exit = if (still) ExitTransition.None else fadeOut() + shrinkHorizontally(),
            label = "arrow",
        ) {
            Icon(
                if (last) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                null,
                Modifier.size(28.dp).graphicsLayer {
                    translationY = travel.value * 7.dp.toPx() * if (last) -1 else 1
                    alpha = if (still) 1f else 1 - abs(travel.value) * 0.75f
                },
                tint = tint,
            )
        }
    }
}

@Composable
internal fun AddTile(drawer: String, settings: Settings, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.fillMaxWidth().pressable(source, 0.88f).clip(MaterialTheme.shapes.medium)
            .clickable(source, LocalIndication.current, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "Add apps to $drawer" }
            .padding(horizontal = 4.dp, vertical = tilePadding(settings)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(settings.iconSize.dp), Alignment.Center) {
            Icon(Icons.Rounded.Add, null, Modifier.size((settings.iconSize * 0.78f).dp).border(1.5.dp, quiet.copy(alpha = 0.5f), CircleShape).padding((settings.iconSize * 0.14f).dp), tint = quiet)
        }
        if (settings.showLabels) TileLabel("Add")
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
    val source = remember { MutableInteractionSource() }
    var lastBadge by remember { mutableIntStateOf(badge) }
    if (badge > 0) lastBadge = badge
    val description = buildString {
        append(app.label)
        if (app.isWork) append(", work")
        if (locked) append(", locked")
        if (badge > 0 && settings.showBadges) append(if (badge == 1) ", 1 notification" else ", $badge notifications")
    }
    Column(
        modifier
            .fillMaxWidth()
            .pressable(source, 0.88f)
            .alpha(opacity)
            .clip(MaterialTheme.shapes.medium)
            .then(if (targeted) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium) else Modifier)
            .combinedClickable(
                source,
                LocalIndication.current,
                onLongClick = onHold,
                onClick = { onClick(holder.value?.takeIf { it.isAttached }?.boundsInWindow()) },
            )
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = 4.dp, vertical = tilePadding(settings)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val aside = ((40 - settings.iconSize) * 0.6f).coerceAtLeast(0f).dp
        Box(Modifier.onPlaced { holder.value = it }) {
            AppIcon(app, settings.iconSize.dp, settings.iconPack, settings.iconStyle)
            Pop(badge > 0 && settings.showBadges, Modifier.align(Alignment.TopEnd).offset(aside, -aside / 2)) { Badge(lastBadge) }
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
internal fun Badge(count: Int, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Box(modifier.size(size).background(MaterialTheme.colorScheme.primary, CircleShape), Alignment.Center) {
        Text(if (count > 9) "9+" else "$count", color = MaterialTheme.colorScheme.onPrimary, fontSize = 10.sp, lineHeight = 10.sp)
    }
}
