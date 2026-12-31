package dev.tessera.launcher.ui.games

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.recordScore
import dev.tessera.launcher.games.DotGame
import dev.tessera.launcher.games.GameKind
import dev.tessera.launcher.games.Shade
import dev.tessera.launcher.games.Turn
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.settings.FullPane
import dev.tessera.launcher.ui.touch.Button
import dev.tessera.launcher.ui.touch.FilledTonalIconButton
import dev.tessera.launcher.ui.touch.IconButton
import dev.tessera.launcher.ui.touch.clickable
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

@Composable
fun GamesScreen(state: LauncherState, first: GameKind? = null, onBack: () -> Unit) {
    var playing by rememberSaveable { mutableStateOf(first) }
    val kind = playing
    BackHandler(kind != null) { playing = null }
    if (kind != null) {
        PlayScreen(kind, state.scores[kind.name] ?: 0) { playing = null }
        return
    }
    FullPane("Games", onBack) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp), Arrangement.spacedBy(10.dp)) {
            GameKind.entries.forEach { game ->
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer).clickable { playing = game }.padding(16.dp),
                    Arrangement.spacedBy(18.dp),
                    Alignment.CenterVertically,
                ) {
                    DotPicture(game.picture, Modifier.size(84.dp, 74.dp))
                    Column(Modifier.weight(1f)) {
                        Text(game.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text(game.help, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        state.scores[game.name]?.let { Text("Best $it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                    }
                }
            }
        }
    }
}

@Composable
fun DotPicture(picture: List<String>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier) {
        val lit = Shade.entries.associateWith { ArrayList<Offset>() }
        val cell = min(size.width / picture.maxOf { it.length }, size.height / picture.size)
        picture.forEachIndexed { y, line ->
            line.forEachIndexed { x, mark ->
                val shade = when (mark) {
                    '#' -> Shade.Ink
                    'a' -> Shade.Accent
                    else -> Shade.Soft
                }
                lit.getValue(shade) += Offset((x + 0.5f) * cell, (y + 0.5f) * cell)
            }
        }
        dots(lit.getValue(Shade.Soft), cell, colors.onSurface.copy(alpha = 0.12f))
        dots(lit.getValue(Shade.Ink), cell, colors.onSurface)
        dots(lit.getValue(Shade.Accent), cell, colors.primary)
    }
}

private fun DrawScope.dots(points: List<Offset>, cell: Float, color: androidx.compose.ui.graphics.Color) =
    drawPoints(points, PointMode.Points, color, cell * 0.78f, StrokeCap.Round)

@Composable
private fun PlayScreen(kind: GameKind, best: Int, onBack: () -> Unit) {
    val actions = LocalActions.current
    val haptics = LocalHapticFeedback.current
    var round by remember { mutableIntStateOf(0) }
    val game = remember(round) { kind.create(Random.Default) }
    var frame by remember { mutableLongStateOf(0L) }
    var running by remember { mutableStateOf(false) }
    var score by remember(round) { mutableIntStateOf(0) }
    var lives by remember(round) { mutableIntStateOf(game.lives) }
    var over by remember(round) { mutableStateOf(false) }
    val record = remember(round) { best }

    LifecycleResumeEffect(Unit) { onPauseOrDispose { running = false } }
    DisposableEffect(game) { onDispose { actions.edit { it.recordScore(kind.name, game.score) } } }
    LaunchedEffect(game, running) {
        if (!running) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (!game.over) {
            val now = withFrameNanos { it }
            game.step((now - last) / 1e9f)
            last = now
            if (game.lives < lives) haptics.performHapticFeedback(HapticFeedbackType.Reject)
            else if (game.score > score) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            score = game.score
            lives = game.lives
            frame = now
        }
        over = true
        running = false
    }

    FullPane(kind.title, onBack, buttons = {
        if (running) IconButton({ running = false }) { Icon(Icons.Rounded.Pause, "Pause", tint = MaterialTheme.colorScheme.onBackground) }
    }) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), Arrangement.SpaceBetween) {
            Text("Score $score", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            if (kind.lives > 1) Text("Lives $lives", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            Text("Best ${maxOf(best, score)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), Alignment.Center) {
            Board(game, { frame }, Modifier.fillMaxSize().controls(game, running) { frame++ }.semantics { contentDescription = "${kind.title} board" })
            if (!running) {
                Column(
                    Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.large).padding(24.dp),
                    Arrangement.spacedBy(10.dp),
                    Alignment.CenterHorizontally,
                ) {
                    val started = frame != 0L && !over
                    Text(
                        when {
                            over && score > record -> "New best: $score"
                            over -> "Game over"
                            started -> "Paused"
                            else -> kind.title
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(if (over) "You scored $score" else kind.help, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button({
                        if (over) {
                            round++
                            frame = 0
                        }
                        running = true
                    }) { Text(if (over) "Play again" else if (started) "Carry on" else "Start") }
                }
            }
        }
        if (game.buttons.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)) {
                game.buttons.forEach { turn ->
                    val blocks = kind == GameKind.Blocks
                    val (icon, label) = when (turn) {
                        Turn.Left -> Icons.AutoMirrored.Rounded.KeyboardArrowLeft to "Left"
                        Turn.Right -> Icons.AutoMirrored.Rounded.KeyboardArrowRight to "Right"
                        Turn.Up -> if (blocks) Icons.AutoMirrored.Rounded.RotateRight to "Turn" else Icons.Rounded.KeyboardArrowUp to "Up"
                        Turn.Down -> if (blocks) Icons.Rounded.VerticalAlignBottom to "Drop" else Icons.Rounded.KeyboardArrowDown to "Down"
                    }
                    FilledTonalIconButton({
                        game.turn(turn)
                        frame++
                    }, Modifier.size(60.dp), enabled = running) { Icon(icon, label, Modifier.size(30.dp)) }
                }
            }
        }
    }
}

private val GameKind.lives: Int get() = if (this == GameKind.Snake || this == GameKind.Blocks) 1 else 3

private fun Modifier.controls(game: DotGame, running: Boolean, onChange: () -> Unit): Modifier {
    if (!running) return this
    if (game.buttons.isEmpty()) {
        return pointerInput(game) {
            awaitEachGesture {
                val board = boardOf(size.width.toFloat(), size.height.toFloat(), game)
                fun aim(x: Float) = game.steer(((x - board.left) / (board.cell * game.columns)).coerceIn(0f, 1f))
                val down = awaitFirstDown()
                aim(down.position.x)
                down.consume()
                do {
                    val event = awaitPointerEvent()
                    event.changes.forEach { change ->
                        if (change.pressed) aim(change.position.x)
                        change.consume()
                    }
                } while (event.changes.any { it.pressed })
            }
        }
    }
    return pointerInput(game) {
        var gone = Offset.Zero
        var last: Turn? = null
        val reach = 26.dp.toPx()
        detectDragGestures(onDragStart = {
            gone = Offset.Zero
            last = null
        }) { change, amount ->
            change.consume()
            gone += amount
            if (maxOf(abs(gone.x), abs(gone.y)) < reach) return@detectDragGestures
            val turn = if (abs(gone.x) > abs(gone.y)) (if (gone.x > 0) Turn.Right else Turn.Left) else if (gone.y > 0) Turn.Down else Turn.Up
            gone = Offset.Zero
            if ((turn == Turn.Up || turn == Turn.Down) && turn == last) return@detectDragGestures
            last = turn
            game.turn(turn)
            onChange()
        }
    }
}

private class Board(val cell: Float, val left: Float, val top: Float)

private fun boardOf(width: Float, height: Float, game: DotGame): Board {
    val cell = min(width / game.columns, height / game.rows)
    return Board(cell, (width - cell * game.columns) / 2, (height - cell * game.rows) / 2)
}

@Composable
private fun Board(game: DotGame, frame: () -> Long, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val soft = remember(game) { ArrayList<Offset>() }
    val ink = remember(game) { ArrayList<Offset>() }
    val accent = remember(game) { ArrayList<Offset>() }
    Canvas(modifier) {
        frame()
        val board = boardOf(size.width, size.height, game)
        fun at(x: Int, y: Int) = Offset(board.left + (x + 0.5f) * board.cell, board.top + (y + 0.5f) * board.cell)
        soft.clear()
        ink.clear()
        accent.clear()
        for (y in 0 until game.rows) for (x in 0 until game.columns) soft += at(x, y)
        dots(soft, board.cell, colors.onBackground.copy(alpha = 0.09f))
        soft.clear()
        game.draw { x, y, shade ->
            if (x in 0 until game.columns && y in 0 until game.rows) when (shade) {
                Shade.Soft -> soft
                Shade.Ink -> ink
                Shade.Accent -> accent
            }.add(at(x, y))
        }
        dots(soft, board.cell, colors.onBackground.copy(alpha = 0.25f))
        dots(ink, board.cell, colors.onBackground)
        dots(accent, board.cell, colors.primary)
    }
}
