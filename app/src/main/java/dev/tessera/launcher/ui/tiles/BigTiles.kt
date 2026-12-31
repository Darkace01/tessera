package dev.tessera.launcher.ui.tiles

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.calendar.CalendarEvent
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.MarkStyle
import dev.tessera.launcher.data.TileSize
import dev.tessera.launcher.data.packTiles
import dev.tessera.launcher.data.weatherGlyph
import dev.tessera.launcher.graph
import dev.tessera.launcher.media.NowPlaying
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.LocalIconLook
import dev.tessera.launcher.ui.LocalWallpaperVisible
import dev.tessera.launcher.ui.cards.ClockFace
import dev.tessera.launcher.ui.cards.rememberMinute
import dev.tessera.launcher.ui.motion.GlyphIcon
import dev.tessera.launcher.ui.motion.glide
import dev.tessera.launcher.ui.motion.pressable
import dev.tessera.launcher.ui.theme.inkOn
import dev.tessera.launcher.ui.touch.IconButton
import dev.tessera.launcher.ui.touch.combinedClickable
import dev.tessera.launcher.usage.formatDuration
import dev.tessera.launcher.weather.describeWeather
import dev.tessera.launcher.weather.formatDegrees
import java.time.LocalDate
import java.util.Date

enum class TileRole { Clock, Calendar, Weather, Other }

class TileRoles(private val clocks: Set<String>, private val calendars: Set<String>) {
    fun of(app: AppEntry): TileRole = when {
        app.packageName in clocks -> TileRole.Clock
        app.packageName in calendars -> TileRole.Calendar
        app.packageName.contains("weather", true) || app.label.contains("weather", true) -> TileRole.Weather
        else -> TileRole.Other
    }
}

fun tileRoles(context: Context): TileRoles {
    fun handlers(intent: Intent) = runCatching { context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).mapTo(HashSet()) { it.activityInfo.packageName } }.getOrDefault(HashSet())
    val day = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath("0").build()
    return TileRoles(handlers(Intent(AlarmClock.ACTION_SHOW_ALARMS)), handlers(Intent(Intent.ACTION_VIEW, day)))
}

@Composable
fun PackedTiles(
    section: DrawerModel,
    state: LauncherState,
    badges: Map<String, Int>,
    usage: Map<String, Long>,
    drag: TileDragState,
    columns: Int,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val actions = LocalActions.current
    val settings = state.settings
    val roles = remember { tileRoles(context) }
    val sizes = section.apps.map { state.appPrefs[it.key]?.size ?: TileSize.Normal }
    val cells = remember(sizes, columns) { packTiles(sizes + TileSize.Normal, columns) }
    val unit = tileHeight(settings)
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            section.apps.forEachIndexed { index, app ->
                key(app.key) {
                    val ref = TileRef(section.drawer.id, app.key)
                    DisposableEffect(ref) { onDispose { drag.packed.remove(ref) } }
                    val placed = Modifier.glide().onPlaced { drag.packed[ref] = it }
                    val targeted = drag.target == ref && drag.dragging != ref
                    val opacity = if (drag.dragging == ref) 0.25f else 1f
                    val badge = badges[app.packageName] ?: 0
                    val locked = app.packageName in state.lockedPackages
                    if (sizes[index] == TileSize.Normal) {
                        Tile(app, settings, badge, locked, targeted, opacity, { actions.launch(app, it) }, { drag.hold(ref) }, placed)
                    } else {
                        BigTile(app, sizes[index], state, roles.of(app), badge, locked, usage[app.packageName] ?: 0, targeted, { actions.launch(app, it) }, { drag.hold(ref) }, placed.alpha(opacity))
                    }
                }
            }
            AddTile(section.drawer.name, settings, onAdd, Modifier.glide())
        },
    ) { items, constraints ->
        val width = constraints.maxWidth
        val high = unit.roundToPx()
        fun edge(column: Int) = width * column / columns
        val placeables = items.mapIndexed { index, item ->
            val cell = cells[index]
            item.measure(Constraints.fixed(edge(cell.column + cell.columns) - edge(cell.column), high * cell.rows))
        }
        layout(width, (cells.maxOfOrNull { it.row + it.rows } ?: 0) * high) {
            placeables.forEachIndexed { index, item -> item.placeRelative(edge(cells[index].column), cells[index].row * high) }
        }
    }
}

@Composable
private fun BigTile(
    app: AppEntry,
    size: TileSize,
    state: LauncherState,
    role: TileRole,
    badge: Int,
    locked: Boolean,
    used: Long,
    targeted: Boolean,
    onClick: (Rect?) -> Unit,
    onHold: () -> Unit,
    modifier: Modifier,
) {
    val graph = LocalContext.current.graph
    val settings = state.settings
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val holder = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val mark = LocalIconLook.current.marks[app.key]
    val fill = if (mark?.style == MarkStyle.Filled) accentColour(mark.colour) ?: colors.primary else colors.surfaceContainer.copy(alpha = if (LocalWallpaperVisible.current) settings.cardOpacity else 1f)
    val ink = if (mark?.style == MarkStyle.Filled) inkOn(fill) else colors.onSurface
    val shape = MaterialTheme.shapes.large
    val live = settings.liveTiles && !locked
    val media by graph.media.nowPlaying.collectAsStateWithLifecycle(null)
    val playing = media?.takeIf { live && it.packageName == app.packageName }
    val spoken = buildString {
        append(app.label)
        if (app.isWork) append(", work")
        if (locked) append(", locked")
        if (badge > 0 && settings.showBadges) append(", $badge ${if (badge == 1) "notification" else "notifications"}")
    }
    Box(
        modifier.padding(4.dp).pressable(source, 0.96f).clip(shape).background(fill)
            .then(if (targeted || mark?.style == MarkStyle.Border) Modifier.border(2.dp, if (targeted) colors.primary else accentColour(mark?.colour) ?: colors.primary, shape) else Modifier)
            .onPlaced { holder[0] = it }
            .combinedClickable(source, LocalIndication.current, onLongClick = onHold, onClick = { onClick(holder[0]?.takeIf { it.isAttached }?.boundsInWindow()) })
            .semantics { contentDescription = spoken },
    ) {
        if (playing != null) {
            MusicTile(playing, size)
        } else {
            val words = if (live) liveWords(app, role, state, used) else null
            when {
                live && role == TileRole.Clock && size != TileSize.Tall -> TileBody(app, size, state, ink) { ClockFace(settings, small = true) }
                live && role == TileRole.Weather -> WeatherTile(app, size, state, ink)
                words != null -> TileBody(app, size, state, ink) {
                    Text(words, color = ink.copy(alpha = 0.85f), fontSize = 13.sp, lineHeight = 17.sp, maxLines = if (size.rows > 1) 4 else 2, overflow = TextOverflow.Ellipsis)
                }
                else -> PlainTile(app, size, state, ink)
            }
        }
        if (badge > 0 && settings.showBadges) Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) { Badge(badge) }
        if (locked) Icon(Icons.Rounded.Lock, null, Modifier.align(Alignment.BottomEnd).padding(10.dp).size(16.dp), tint = ink)
    }
}

@Composable
private fun BoxScope.PlainTile(app: AppEntry, size: TileSize, state: LauncherState, ink: Color) {
    val settings = state.settings
    if (size == TileSize.Wide) {
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            AppIcon(app, (settings.iconSize * 1.1f).dp, settings.iconPack, settings.iconStyle, tint = ink)
            if (settings.showLabels) Text(app.label, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp)
        }
        return
    }
    Column(Modifier.fillMaxSize().padding(8.dp), Arrangement.spacedBy(8.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        AppIcon(app, (settings.iconSize * if (size == TileSize.Tall) 1.2f else 1.9f).dp, settings.iconPack, settings.iconStyle, tint = ink)
        if (settings.showLabels) Text(app.label, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, fontSize = 14.sp)
    }
}

@Composable
private fun TileBody(app: AppEntry, size: TileSize, state: LauncherState, ink: Color, content: @Composable () -> Unit) {
    val icon: Dp = if (size == TileSize.Wide) 28.dp else 34.dp
    if (size == TileSize.Wide) {
        Row(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            AppIcon(app, icon, state.settings.iconPack, state.settings.iconStyle, tint = ink)
            Box(Modifier.weight(1f)) { content() }
        }
        return
    }
    Column(Modifier.fillMaxSize().padding(12.dp), Arrangement.SpaceBetween) {
        if (size == TileSize.Tall) {
            AppIcon(app, icon, state.settings.iconPack, state.settings.iconStyle, tint = ink)
        } else {
            Row(Modifier.padding(end = 20.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                AppIcon(app, icon, state.settings.iconPack, state.settings.iconStyle, tint = ink)
                Text(app.label, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            }
        }
        content()
    }
}

@Composable
private fun liveWords(app: AppEntry, role: TileRole, state: LauncherState, used: Long): String? {
    val context = LocalContext.current
    val graph = context.graph
    val now = rememberMinute()
    if (role == TileRole.Calendar) {
        val next by produceState<CalendarEvent?>(null, now / 60_000) { value = graph.calendar.upcoming(days = 1, limit = 1).firstOrNull() }
        val clock = DateFormat.getTimeFormat(context)
        if (graph.calendar.allowed()) return next?.let { glanceEvent(it, now, LocalDate.now(), clock.format(Date(it.begin))) } ?: "Nothing coming up"
    }
    val chats by graph.hub.conversations.collectAsStateWithLifecycle()
    val notices by graph.hub.notices.collectAsStateWithLifecycle()
    if (app.isWork) return null
    chats.values.filter { it.packageName == app.packageName && it.unread }.maxByOrNull { it.updatedAt }?.let { chat -> return "${chat.title}: ${chat.messages.lastOrNull()?.text.orEmpty()}" }
    notices.filter { it.packageName == app.packageName }.maxByOrNull { it.time }?.let { notice -> return listOf(notice.title, notice.text).filter { it.isNotBlank() }.joinToString(": ") }
    return if (state.settings.showUsage && used >= 60_000) "${formatDuration(used)} today" else null
}

@Composable
private fun BoxScope.WeatherTile(app: AppEntry, size: TileSize, state: LauncherState, ink: Color) {
    val graph = LocalContext.current.graph
    val forecast by graph.weather.forecast.collectAsStateWithLifecycle()
    val current = forecast
    if (current == null) {
        PlainTile(app, size, state, ink)
        return
    }
    TileBody(app, size, state, ink) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Text(formatDegrees(current.temperature, state.settings.fahrenheit), color = ink, fontSize = if (size == TileSize.Wide) 24.sp else 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.Light, maxLines = 1)
            if (size != TileSize.Tall && size != TileSize.Wide) {
                GlyphIcon(weatherGlyph(current.code), 28.dp, ink, onAppear = false)
                if (size == TileSize.Banner) Text(describeWeather(current.code), color = ink)
            }
        }
    }
}

@Composable
private fun BoxScope.MusicTile(playing: NowPlaying, size: TileSize) {
    val art = playing.art
    if (art != null) Image(remember(art) { art.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    else Box(Modifier.fillMaxSize().background(Color(0xFF26282C)))
    Column(
        Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)))).padding(start = 10.dp, end = 10.dp, top = 24.dp, bottom = 6.dp),
    ) {
        Text(playing.title, color = Color.White, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (size == TileSize.Large || size == TileSize.Banner) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                @Composable
                fun Key(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) = IconButton(onClick, Modifier.size(40.dp)) { Icon(icon, label, tint = Color.White) }
                Key(Icons.Rounded.SkipPrevious, "Previous") { playing.controls.skipToPrevious() }
                Key(if (playing.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing.playing) "Pause" else "Play") { if (playing.playing) playing.controls.pause() else playing.controls.play() }
                Key(Icons.Rounded.SkipNext, "Next") { playing.controls.skipToNext() }
            }
        }
    }
}
