package dev.tessera.launcher.ui.tiles

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.search.byLetter
import dev.tessera.launcher.search.letterAt
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.SearchGlyph
import dev.tessera.launcher.ui.motion.Pop
import dev.tessera.launcher.ui.motion.Swap
import dev.tessera.launcher.ui.motion.moving
import dev.tessera.launcher.ui.motion.pressable
import dev.tessera.launcher.ui.settings.FullPane
import dev.tessera.launcher.ui.touch.IconButton
import dev.tessera.launcher.ui.touch.LocalTouch
import dev.tessera.launcher.ui.touch.Touch
import dev.tessera.launcher.ui.touch.combinedClickable

@Composable
fun AllApps(state: LauncherState, model: TilesModel, badges: Map<String, Int>, onAppMenu: (AppEntry) -> Unit, onSearch: () -> Unit, onBack: () -> Unit) {
    val tiled = state.settings.appGrid
    val actions = LocalActions.current
    val haptics = LocalHapticFeedback.current
    val groups = remember(model) { byLetter(model.entries.values) }
    val letters = remember(groups) { groups.keys.toList() }
    val starts = remember(groups) { groups.values.runningFold(0) { at, apps -> at + apps.size + 1 } }
    val grid = rememberLazyGridState()
    var chosen by remember { mutableStateOf<Int?>(null) }
    val current by remember(starts, letters) {
        derivedStateOf { letterAt(starts, letters.size, grid.layoutInfo.visibleItemsInfo.firstOrNull { it.offset.y + it.size.height / 2 >= 0 }?.index ?: grid.firstVisibleItemIndex) }
    }
    LaunchedEffect(chosen) {
        chosen?.let {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            grid.scrollToItem(starts[it])
        }
    }
    FullPane("All apps", onBack, {
        IconButton({ actions.edit { it.copy(settings = it.settings.copy(appGrid = !tiled)) } }) {
            Swap(tiled) { Icon(if (it) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView, if (it) "Show as a list" else "Show as a grid", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }) {
        Box(Modifier.fillMaxSize().nestedScroll(rememberPullConnection(grid, onPull = {
            haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
            onBack()
        }))) {
            Row(Modifier.fillMaxSize()) {
                LazyVerticalGrid(
                    GridCells.Adaptive(if (tiled) state.settings.cellWidth.dp else 280.dp),
                    Modifier.weight(1f).fillMaxHeight(),
                    grid,
                    PaddingValues(start = 8.dp, bottom = 92.dp),
                ) {
                    groups.forEach { (letter, apps) ->
                        item(key = "letter:$letter", span = { GridItemSpan(maxLineSpan) }, contentType = "letter") {
                            Text(letter, Modifier.padding(start = 12.dp, top = 10.dp, bottom = 2.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        items(apps, key = { it.key }, contentType = { if (tiled) "tile" else "row" }) { app ->
                            if (tiled) {
                                Tile(
                                    app, state.settings, badges[app.packageName] ?: 0, app.packageName in state.lockedPackages, false, 1f,
                                    { actions.launch(app, it) }, { onAppMenu(app) }, moving(),
                                )
                            } else {
                                ListedApp(app, state, badges[app.packageName] ?: 0, { actions.launch(app, it) }, { onAppMenu(app) }, moving())
                            }
                        }
                    }
                }
                LetterStrip(letters, chosen ?: current) { chosen = it }
            }
            FloatingSearch(onSearch, Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 44.dp, bottom = 12.dp))
            var last by remember { mutableStateOf("") }
            chosen?.let(letters::getOrNull)?.let { last = it }
            Pop(chosen != null, Modifier.align(Alignment.Center)) {
                val letter = last
                Box(Modifier.size(96.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), Alignment.Center) {
                    Text(letter, fontSize = 44.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

@Composable
private fun FloatingSearch(onSearch: () -> Unit, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    val touch = LocalTouch.current
    Surface(
        {
            touch?.play(Touch.Tap)
            onSearch()
        },
        modifier.widthIn(max = 420.dp).fillMaxWidth().height(56.dp).pressable(source, 0.97f),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shadowElevation = 6.dp,
        interactionSource = source,
    ) {
        Row(Modifier.padding(horizontal = 18.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            SearchGlyph(24.dp)
            Text("Search apps", style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ListedApp(app: AppEntry, state: LauncherState, badge: Int, onOpen: (Rect?) -> Unit, onHold: () -> Unit, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    val locked = app.packageName in state.lockedPackages
    val holder = remember { arrayOfNulls<LayoutCoordinates>(1) }
    Row(
        modifier.fillMaxWidth().pressable(source, 0.97f).clip(MaterialTheme.shapes.medium)
            .combinedClickable(source, LocalIndication.current, onLongClick = onHold, onClick = { onOpen(holder[0]?.takeIf { it.isAttached }?.boundsInWindow()) })
            .semantics(mergeDescendants = true) { contentDescription = app.label + if (locked) ", locked" else "" }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        AppIcon(app, 42.dp, state.settings.iconPack, state.settings.iconStyle, Modifier.onPlaced { holder[0] = it })
        Text(app.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (locked) Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        if (badge > 0 && state.settings.showBadges) Text(if (badge > 9) "9+" else "$badge", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun LetterStrip(letters: List<String>, current: Int?, onChoose: (Int?) -> Unit) {
    val choose by rememberUpdatedState(onChoose)
    val count by rememberUpdatedState(letters.size)
    Column(
        Modifier.width(36.dp).fillMaxHeight().padding(vertical = 12.dp).pointerInput(Unit) {
            awaitEachGesture {
                fun pick(y: Float) {
                    if (count > 0) choose((y / size.height * count).toInt().coerceIn(0, count - 1))
                }
                try {
                    val down = awaitFirstDown()
                    down.consume()
                    pick(down.position.y)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        pick(change.position.y)
                    }
                } finally {
                    choose(null)
                }
            }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        letters.forEachIndexed { index, letter ->
            Box(
                Modifier.weight(1f).semantics {
                    selected = index == current
                    onClick("Jump to $letter") {
                        choose(index)
                        true
                    }
                },
                Alignment.Center,
            ) {
                val marked = index == current
                val fill by animateColorAsState(if (marked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0f), label = "letter")
                Box(Modifier.requiredSize(22.dp).background(fill, CircleShape), Alignment.Center) {
                    Text(
                        letter,
                        fontSize = 12.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (marked) FontWeight.Bold else null,
                        color = if (marked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
