package dev.tessera.launcher.ui.tiles

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.search.byLetter
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.settings.FullPane

@Composable
fun AllApps(state: LauncherState, model: TilesModel, badges: Map<String, Int>, onAppMenu: (AppEntry) -> Unit, onBack: () -> Unit) {
    val actions = LocalActions.current
    val haptics = LocalHapticFeedback.current
    val groups = remember(model) { byLetter(model.entries.values) }
    val letters = remember(groups) { groups.keys.toList() }
    val starts = remember(groups) { groups.values.runningFold(0) { at, apps -> at + apps.size + 1 } }
    val grid = rememberLazyGridState()
    var chosen by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(chosen) {
        chosen?.let {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            grid.scrollToItem(starts[it])
        }
    }
    FullPane("All apps", onBack) {
        Box(Modifier.fillMaxSize().nestedScroll(rememberPullConnection(onBack))) {
            Row(Modifier.fillMaxSize()) {
                LazyVerticalGrid(
                    GridCells.Adaptive((state.settings.iconSize + 28).dp),
                    Modifier.weight(1f).fillMaxHeight(),
                    grid,
                    PaddingValues(start = 8.dp, bottom = 24.dp),
                ) {
                    groups.forEach { (letter, apps) ->
                        item(key = "letter:$letter", span = { GridItemSpan(maxLineSpan) }, contentType = "letter") {
                            Text(letter, Modifier.padding(start = 12.dp, top = 10.dp, bottom = 2.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        items(apps, key = { it.key }, contentType = { "tile" }) { app ->
                            Tile(
                                app, state.settings, badges[app.packageName] ?: 0, app.packageName in state.lockedPackages, false, 1f,
                                { actions.launch(app, it) }, { onAppMenu(app) },
                            )
                        }
                    }
                }
                LetterStrip(letters, chosen) { chosen = it }
            }
            chosen?.let(letters::getOrNull)?.let { letter ->
                Box(Modifier.align(Alignment.Center).size(96.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), Alignment.Center) {
                    Text(letter, fontSize = 44.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

@Composable
private fun LetterStrip(letters: List<String>, chosen: Int?, onChoose: (Int?) -> Unit) {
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
                    onClick("Jump to $letter") {
                        choose(index)
                        true
                    }
                },
                Alignment.Center,
            ) {
                Text(letter, fontSize = 12.sp, lineHeight = 12.sp, color = if (index == chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
