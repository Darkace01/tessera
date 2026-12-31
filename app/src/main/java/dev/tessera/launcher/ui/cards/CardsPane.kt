package dev.tessera.launcher.ui.cards

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.provider.AlarmClock
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.draw.rotate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.data.CARD_COLUMNS
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.Glyph
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Motion
import dev.tessera.launcher.data.Settings
import dev.tessera.launcher.data.TaskItem
import dev.tessera.launcher.data.WeatherDesign
import dev.tessera.launcher.data.orderShownCards
import dev.tessera.launcher.data.updateCard
import dev.tessera.launcher.data.weatherGlyph
import dev.tessera.launcher.graph
import dev.tessera.launcher.media.MediaButton
import dev.tessera.launcher.media.NowPlaying
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.LocalCardOpacity
import dev.tessera.launcher.ui.LocalWallpaperVisible
import dev.tessera.launcher.ui.Overlay
import dev.tessera.launcher.ui.currentLocale
import dev.tessera.launcher.ui.feeds.FeedCard
import dev.tessera.launcher.ui.motion.GlyphIcon
import dev.tessera.launcher.ui.motion.LocalMotion
import dev.tessera.launcher.ui.motion.LocalPaneActive
import dev.tessera.launcher.ui.motion.Swap
import dev.tessera.launcher.ui.motion.Unfold
import dev.tessera.launcher.ui.motion.appear
import dev.tessera.launcher.ui.motion.glide
import dev.tessera.launcher.ui.motion.lively
import dev.tessera.launcher.ui.motion.pressable
import dev.tessera.launcher.ui.motion.rise
import dev.tessera.launcher.ui.motion.smoothSize
import dev.tessera.launcher.ui.settings.moved
import dev.tessera.launcher.ui.tiles.WeekChart
import dev.tessera.launcher.ui.touch.FilledIconButton
import dev.tessera.launcher.ui.touch.IconButton
import dev.tessera.launcher.ui.touch.LocalTouch
import dev.tessera.launcher.ui.touch.TextButton
import dev.tessera.launcher.ui.touch.Touch
import dev.tessera.launcher.ui.touch.clickable
import dev.tessera.launcher.ui.touch.combinedClickable
import dev.tessera.launcher.usage.DayUsage
import dev.tessera.launcher.usage.formatDuration
import dev.tessera.launcher.weather.HourForecast
import dev.tessera.launcher.weather.describeWeather
import dev.tessera.launcher.weather.formatDegrees
import dev.tessera.launcher.weather.nextHours
import dev.tessera.launcher.widgets.WidgetController
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DateTextStyle
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun rememberMinute(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LifecycleResumeEffect(Unit) {
        now = System.currentTimeMillis()
        onPauseOrDispose {}
    }
    LaunchedEffect(now) {
        delay(60_000 - System.currentTimeMillis() % 60_000)
        now = System.currentTimeMillis()
    }
    return now
}

@Composable
fun CardsPane(state: LauncherState, saved: LauncherState, contentPadding: PaddingValues, openNote: String?, onOpen: (Overlay, String?) -> Unit, modifier: Modifier = Modifier) {
    val actions = LocalActions.current
    val graph = LocalContext.current.graph
    var editing by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val now = rememberMinute()

    var resizing by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(editing) { editing = false }
    BackHandler(resizing != null) { resizing = null }
    val inFront = LocalPaneActive.current
    LaunchedEffect(inFront) { if (!inFront) resizing = null }
    val initial = remember { state.cards.mapTo(HashSet()) { it.id } }

    var order by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(state.cards.map { it.id }) { order = null }
    val shown = remember(state.cards, order) { order?.let { ids -> state.cards.sortedBy { card -> ids.indexOf(card.id).let { if (it < 0) Int.MAX_VALUE else it } } } ?: state.cards }
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val drag = remember(scroll) { CardDragState(scroll, scope) }
    drag.still = LocalMotion.current == Motion.Off
    drag.ids = shown.map { it.id }
    drag.onLift = { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
    drag.onMove = { from, to ->
        order = drag.ids.moved(from, to).also { drag.ids = it }
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }
    drag.onSettle = {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        order?.let { ids -> actions.edit { it.orderShownCards(ids) } }
    }
    LaunchedEffect(drag.dragging) {
        val top = with(density) { contentPadding.calculateTopPadding().toPx() }
        val bottom = with(density) { contentPadding.calculateBottomPadding().toPx() }
        val step = with(density) { 10.dp.toPx() }
        while (drag.dragging) {
            drag.scrollNearEdge(top, bottom, step)
            delay(16)
        }
    }

    Column(
        modifier.fillMaxSize().cardDrag(drag).verticalScroll(scroll).padding(contentPadding),
        Arrangement.spacedBy(10.dp),
    ) {
        Unfold(editing) { Quiet("Hold a card, then drag it to where you want it.", Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) }
        BoxWithConstraints {
            val total = maxWidth
            FlowRow(Modifier.fillMaxWidth().cardBoard(drag), Arrangement.spacedBy(GAP), Arrangement.spacedBy(10.dp)) {
                shown.forEachIndexed { index, card ->
                    key(card.id) {
                        val active = resizing == card.id
                        val held = drag.held == card.id
                        var columns by remember(card) { mutableIntStateOf((card as? Card.Widget)?.columns ?: CARD_COLUMNS) }
                        val fresh = remember { card.id !in initial }
                        val lift by animateFloatAsState(if (held && drag.dragging) 1.03f else if (editing) 0.97f else 1f, lively(), label = "lift")
                        DisposableEffect(card.id) { onDispose { drag.forget(card.id) } }
                        CompositionLocalProvider(LocalCardHold provides {
                            editing = true
                            drag.arm(card.id)
                        }) {
                            Box(
                                Modifier.zIndex(if (held || active) 1f else 0f).cardSlot(drag, card.id).glide(!active && !held).appear(if (fresh) 0 else index.coerceAtMost(6) * 45)
                                    .graphicsLayer {
                                        scaleX = lift
                                        scaleY = lift
                                    }.width(cardWidth(total, columns)),
                            ) {
                                if (card is Card.Widget) {
                                    WidgetCard(card, active, cardWidth(total, 1) + GAP, columns, { columns = it }, { resizing = null }) { resizing = card.id }
                                } else {
                                    CardContent(card, state, now, openNote, onOpen)
                                }
                                if (editing) CardCover(
                                    card, held,
                                    onHold = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        drag.arm(card.id)
                                    },
                                    onResize = {
                                        editing = false
                                        resizing = card.id
                                    },
                                    onRemove = {
                                        if (card is Card.Widget) graph.widgets.delete(card.appWidgetId)
                                        actions.edit { s -> s.copy(cards = s.cards.filterNot { it.id == card.id }) }
                                    },
                                    onShift = { by ->
                                        val ids = shown.map { it.id }
                                        actions.edit { it.orderShownCards(ids.moved(index, index + by)) }
                                    },
                                    modifier = Modifier.matchParentSize(),
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.Center) {
            TextButton({ adding = true }) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                Text("Add card", Modifier.padding(start = 6.dp))
            }
            TextButton({ editing = !editing }) {
                Icon(if (editing) Icons.Rounded.Check else Icons.Rounded.Edit, null, Modifier.size(18.dp))
                Text(if (editing) "Finish" else "Edit", Modifier.padding(start = 6.dp))
            }
        }
    }
    if (adding) AddCardSheet(saved, onDismiss = { adding = false })
}

@Composable
private fun CardCover(card: Card, held: Boolean, onHold: () -> Unit, onResize: () -> Unit, onRemove: () -> Unit, onShift: (Int) -> Unit, modifier: Modifier) {
    val hold by rememberUpdatedState(onHold)
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .background(colors.background.copy(alpha = if (held) 0f else 0.45f), MaterialTheme.shapes.large)
            .border(if (held) 2.dp else 1.dp, if (held) colors.primary else colors.outlineVariant, MaterialTheme.shapes.large)
            .pointerInput(Unit) { detectTapGestures(onLongPress = { hold() }) }
            .semantics {
                contentDescription = "Move ${card.title}"
                customActions = listOf(-1 to "Move up", 1 to "Move down").map { (by, label) ->
                    CustomAccessibilityAction(label) {
                        onShift(by)
                        true
                    }
                }
            },
    ) {
        CoverButton(Icons.Rounded.Close, "Remove ${card.title}", colors.error, colors.onError, onRemove, Modifier.align(Alignment.TopEnd))
        if (card is Card.Widget) CoverButton(Icons.Rounded.OpenInFull, "Resize ${card.title}", colors.primary, colors.onPrimary, onResize, Modifier.align(Alignment.BottomEnd).rotate(90f))
    }
}

@Composable
private fun CoverButton(icon: ImageVector, label: String, back: Color, ink: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick, modifier.size(40.dp)) { Icon(icon, label, Modifier.size(26.dp).background(back, CircleShape).padding(5.dp), tint = ink) }
}

val Card.title: String
    get() = when (this) {
        is Card.Clock -> "Clock"
        is Card.Weather -> "Weather"
        is Card.Calendar -> "Calendar"
        is Card.Media -> "Media"
        is Card.ScreenTime -> "Screen time"
        is Card.Timer -> "Work timer"
        is Card.Toggles -> "Quick controls"
        is Card.Shortcuts -> "Shortcuts"
        is Card.Habits -> "Habits"
        is Card.Breathe -> "Breathe"
        is Card.Battery -> "Battery"
        is Card.Note -> (text.lineSequence().firstOrNull { it.isNotBlank() } ?: items.firstOrNull()?.text)?.let { "Note: ${it.trim()}" } ?: "Note"
        is Card.Tasks -> "Tasks"
        is Card.Countdown -> title
        is Card.Arcade -> "Arcade"
        is Card.News -> "News"
        is Card.Year -> "Year in dots"
        is Card.Review -> "Weekly review"
        is Card.Dice -> "Dice and coin"
        is Card.Widget -> "Widget"
    }

private val GAP = 10.dp
private val OVERHANG = 20.dp

private fun cardWidth(total: Dp, columns: Int): Dp = if (columns >= CARD_COLUMNS) total else (total - GAP * (CARD_COLUMNS - 1)) / CARD_COLUMNS * columns + GAP * (columns - 1) - 0.5.dp

@Composable
private fun CardContent(card: Card, state: LauncherState, now: Long, openNote: String?, onOpen: (Overlay, String?) -> Unit) {
    when (card) {
        is Card.Clock -> ClockCard(state.settings, now) { onOpen(Overlay.Settings, null) }
        is Card.Weather -> WeatherCard(card, state, now)
        is Card.Calendar -> CalendarCard(card, now)
        is Card.Media -> MediaCard()
        is Card.ScreenTime -> ScreenTimeCard(state) { onOpen(Overlay.Usage, null) }
        is Card.Note -> NoteCard(card, openNote == card.id) { onOpen(Overlay.Note, card.id) }
        is Card.Tasks -> TasksCard(card, state.settings)
        is Card.Countdown -> CountdownCard(card)
        is Card.Timer -> TimerCard(state.timer)
        is Card.Toggles -> TogglesCard()
        is Card.Shortcuts -> ShortcutsCard(state)
        is Card.Habits -> HabitsCard(card, now)
        is Card.Breathe -> BreatheCard()
        is Card.Battery -> BatteryCard(state.settings.fahrenheit)
        is Card.News -> FeedCard(state) { onOpen(Overlay.News, null) }
        is Card.Arcade -> ArcadeCard { onOpen(Overlay.Games, it.name) }
        is Card.Year -> YearCard(now)
        is Card.Review -> ReviewCard(state, now) { onOpen(Overlay.Usage, null) }
        is Card.Dice -> DiceCard()
        is Card.Widget -> Unit
    }
}

private val LocalCardHold = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
internal fun CardSurface(onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hold by rememberUpdatedState(LocalCardHold.current)
    val touch by rememberUpdatedState(LocalTouch.current)
    Surface(
        Modifier.fillMaxWidth().pressable(source, 0.98f).clip(MaterialTheme.shapes.large).then(
            if (onClick != null) Modifier.combinedClickable(source, LocalIndication.current, onLongClickLabel = "Rearrange cards", onLongClick = { hold() }, onClick = onClick)
            else Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = {
                touch?.play(Touch.Hold)
                hold()
            }) },
        ),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (LocalWallpaperVisible.current) LocalCardOpacity.current else 1f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.smoothSize().padding(16.dp), Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
internal fun Quiet(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun ClockCard(settings: Settings, now: Long, onSettings: () -> Unit) {
    val actions = LocalActions.current
    val locale = currentLocale()
    val date = remember(now / 60_000, locale) { DateFormat.format(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), now).toString() }
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .combinedClickable(onLongClickLabel = "Clock settings", onLongClick = onSettings) { actions.open(Intent(AlarmClock.ACTION_SHOW_ALARMS)) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        Arrangement.spacedBy(6.dp),
    ) {
        ClockFace(settings, small = false)
        Text(date, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private const val NEARBY = 0.05

@Composable
private fun WeatherCard(card: Card.Weather, state: LauncherState, now: Long) {
    val graph = LocalContext.current.graph
    val place = state.settings.place
    val locale = currentLocale()
    var choosing by rememberSaveable { mutableStateOf(false) }
    var tuning by rememberSaveable { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var allowed by remember { mutableStateOf(graph.location.allowed()) }
    val actions = LocalActions.current
    val forecast by graph.weather.forecast.collectAsStateWithLifecycle()
    LifecycleResumeEffect(place) {
        allowed = graph.location.allowed()
        val job = graph.scope.launch {
            if (place == null && !allowed) return@launch
            problem = null
            val target = place ?: graph.location.current()
            problem = when {
                target == null -> "Couldn't find where you are. Turn on location, or tap to choose a town."
                !graph.weather.refresh(target, if (place == null) NEARBY else 0.0) -> "Couldn't load the forecast. It will retry when you come back."
                else -> null
            }
        }
        onPauseOrDispose { job.cancel() }
    }
    fun degrees(celsius: Double) = formatDegrees(celsius, state.settings.fahrenheit)

    val asking = place == null && !allowed
    CardSurface(onClick = { if (asking) actions.requestPermission(Manifest.permission.ACCESS_COARSE_LOCATION) else choosing = true }) {
        val current = forecast
        when {
            asking -> {
                Text("Weather", style = MaterialTheme.typography.titleMedium)
                Quiet("Tap to see the weather where you are. Only your approximate location is used.")
                TextButton({ choosing = true }) { Text("Choose a town instead") }
            }
            current == null -> {
                Text(place?.name ?: "Weather", style = MaterialTheme.typography.titleMedium)
                Quiet(problem ?: "Loading forecast")
            }
            else -> {
                val town = (place ?: current.place).name.substringBefore(',')
                val full = uses24Hours(state.settings)
                CardTitle("Weather", { tuning = true })
                if (card.design != WeatherDesign.Detailed) {
                    MinimalWeather(current, town, isNight(LocalTime.now().hour), ::degrees)
                    if (card.design == WeatherDesign.Graph) WeatherGraph(remember(current, now / 60_000) { current.nextHours(now, 25) }, full, ::degrees)
                    problem?.let { Quiet(it) }
                    Text("Weather data by Open-Meteo.com", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    return@CardSurface
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    GlyphIcon(weatherGlyph(current.code, isNight(LocalTime.now().hour)), 52.dp, MaterialTheme.colorScheme.primary, repeatAfter = 1_200)
                    Text(degrees(current.temperature), fontSize = 40.sp, fontWeight = FontWeight.Light)
                    Column {
                        Text(describeWeather(current.code), style = MaterialTheme.typography.titleMedium)
                        Quiet((place ?: current.place).name.substringBefore(','))
                    }
                }
                val details = listOfNotNull(
                    current.feelsLike?.let { "Feels like ${degrees(it)}" },
                    current.humidity?.let { "humidity $it%" },
                    current.wind?.let { if (state.settings.fahrenheit) "wind ${(it * 0.6214).roundToInt()} mph" else "wind ${it.roundToInt()} km/h" },
                    current.days.firstOrNull()?.rain?.let { "rain $it%" },
                )
                if (details.isNotEmpty()) Quiet(details.joinToString(", "))
                val hours = remember(current, now / 60_000) { current.nextHours(now, 12) }
                if (hours.isNotEmpty()) HourRow(hours, state.settings, ::degrees)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    current.days.forEach { day ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Quiet(LocalDate.parse(day.date).dayOfWeek.getDisplayName(DateTextStyle.SHORT, locale))
                            GlyphIcon(weatherGlyph(day.code), 22.dp, MaterialTheme.colorScheme.onSurface, onAppear = false)
                            Text(degrees(day.high), style = MaterialTheme.typography.bodyMedium)
                            Quiet(degrees(day.low))
                            day.rain?.let { Text("$it%", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary) }
                        }
                    }
                }
                problem?.let { Quiet(it) }
                Text("Weather data by Open-Meteo.com", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (tuning) WeatherSheet(card, { choosing = true }) { tuning = false }
    if (choosing) PlaceDialog(state.settings, onDismiss = { choosing = false })
}

private fun isNight(hour: Int) = hour < 6 || hour >= 20

@Composable
private fun HourRow(hours: List<HourForecast>, settings: Settings, degrees: (Double) -> String) {
    val full = uses24Hours(settings)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(18.dp)) {
        hours.forEachIndexed { index, hour ->
            val clock = Instant.ofEpochMilli(hour.time).atZone(ZoneId.systemDefault()).hour
            Column(Modifier.appear(index * 40), Arrangement.spacedBy(3.dp), Alignment.CenterHorizontally) {
                Quiet(if (full) "%02d".format(clock) else "${(clock + 11) % 12 + 1} ${if (clock < 12) "am" else "pm"}")
                GlyphIcon(weatherGlyph(hour.code, isNight(clock)), 24.dp, MaterialTheme.colorScheme.primary, wait = index * 90)
                Text(degrees(hour.temperature), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun MediaCard() {
    val graph = LocalContext.current.graph
    val actions = LocalActions.current
    val media by graph.media.nowPlaying.collectAsStateWithLifecycle(null)
    val connected by graph.hub.connected.collectAsStateWithLifecycle()
    val playing = media
    if (playing == null) {
        CardSurface(onClick = if (connected) null else ({ actions.open(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) })) {
            Text("Media", style = MaterialTheme.typography.titleMedium)
            Quiet(if (connected) "Nothing is playing." else "Tap to allow notification access and control playback here.")
        }
        return
    }
    CardSurface(onClick = { graph.apps.findByPackage(playing.packageName)?.let(actions::launch) }) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val side = (maxWidth * 0.42f).coerceIn(104.dp, 184.dp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Swap(playing.art) { AlbumArt(it, side) }
                Column(Modifier.weight(1f)) {
                    Text(playing.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (playing.artist.isNotBlank()) Text(playing.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TrackProgress(playing)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        IconButton({ playing.controls.skipToPrevious() }, Modifier.weight(1f, fill = false)) { Icon(Icons.Rounded.SkipPrevious, "Previous") }
                        FilledIconButton({ if (playing.playing) playing.controls.pause() else playing.controls.play() }) {
                            Swap(playing.playing) { Icon(if (it) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (it) "Pause" else "Play") }
                        }
                        IconButton({ playing.controls.skipToNext() }, Modifier.weight(1f, fill = false)) { Icon(Icons.Rounded.SkipNext, "Next") }
                    }
                    if (playing.buttons.size in 1..3) Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) { playing.buttons.forEach { ExtraButton(it) } }
                }
            }
        }
        if (playing.buttons.size > 3) Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) { playing.buttons.take(5).forEach { ExtraButton(it) } }
    }
}

@Composable
private fun AlbumArt(art: Bitmap?, side: Dp) {
    val shape = MaterialTheme.shapes.medium
    if (art != null) {
        Image(remember(art) { art.asImageBitmap() }, null, Modifier.size(side).clip(shape), contentScale = ContentScale.Crop)
    } else {
        Box(Modifier.size(side).background(MaterialTheme.colorScheme.primaryContainer, shape), Alignment.Center) {
            GlyphIcon(Glyph.Music, side * 0.42f, MaterialTheme.colorScheme.primary, onAppear = false)
        }
    }
}

@Composable
private fun TrackProgress(playing: NowPlaying) {
    val length = playing.length
    if (length <= 0) return
    val active = LocalPaneActive.current
    var spot by remember { mutableLongStateOf(playing.position()) }
    LaunchedEffect(playing, active) {
        spot = playing.position()
        while (active && playing.playing) {
            delay((length / 200).coerceIn(1_000, 5_000))
            spot = playing.position()
        }
    }
    LinearProgressIndicator({ (spot.toFloat() / length).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(vertical = 8.dp), drawStopIndicator = {})
}

@Composable
private fun ExtraButton(button: MediaButton) {
    IconButton(button.onClick) { Icon(button.icon, button.label, Modifier.size(24.dp)) }
}

@Composable
private fun ScreenTimeCard(state: LauncherState, onUsage: () -> Unit) {
    val graph = LocalContext.current.graph
    val actions = LocalActions.current
    val usage by graph.usage.today.collectAsStateWithLifecycle()
    var allowed by remember { mutableStateOf(graph.usage.allowed()) }
    LifecycleResumeEffect(Unit) {
        allowed = graph.usage.allowed()
        onPauseOrDispose {}
    }
    val week by produceState(emptyList<DayUsage>(), allowed, usage) { value = graph.usage.week(null) }
    val allowUsage: () -> Unit = { actions.open(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
    CardSurface(onClick = if (allowed) onUsage else allowUsage) {
        Text("Screen time", style = MaterialTheme.typography.titleMedium)
        if (!allowed) {
            Quiet("Tap to allow usage access and see where your time goes.")
            return@CardSurface
        }
        if (week.isNotEmpty()) WeekChart(week)
        val goal = state.settings.goalMinutes * 60_000L
        if (goal > 0) {
            val used = usage.values.sum()
            val share by rise((used.toFloat() / goal).coerceAtMost(1f))
            LinearProgressIndicator({ share }, Modifier.fillMaxWidth(), color = if (used >= goal) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, drawStopIndicator = {})
            Quiet(if (used >= goal) "Over your ${formatDuration(goal)} goal" else "${formatDuration(goal - used)} left of your ${formatDuration(goal)} goal")
        }
        usage.entries.filter { it.key !in state.hiddenPackages }.sortedByDescending { it.value }
            .mapNotNull { (name, time) -> graph.apps.findByPackage(name)?.let { it to time } }
            .take(3)
            .forEach { (app, time) ->
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    AppIcon(app, 24.dp, state.settings.iconPack, state.settings.iconStyle)
                    Text(app.label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Quiet(formatDuration(time))
                }
            }
    }
}

@Composable
internal fun PlainField(
    state: TextFieldState,
    placeholder: String,
    limit: Int,
    onDone: (() -> Unit)? = null,
) {
    val style = MaterialTheme.typography.bodyLarge
    BasicTextField(
        state,
        Modifier.fillMaxWidth().semantics { contentDescription = placeholder },
        inputTransformation = InputTransformation.maxLength(limit),
        textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        lineLimits = if (onDone != null) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = if (onDone != null) ImeAction.Done else ImeAction.Default),
        onKeyboardAction = onDone?.let { done -> KeyboardActionHandler { done() } },
        decorator = { field ->
            Box {
                if (state.text.isEmpty()) Text(placeholder, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
                field()
            }
        },
    )
}

@Composable
private fun NoteCard(card: Card.Note, expanded: Boolean, onExpand: () -> Unit) {
    val actions = LocalActions.current
    val field = rememberNote(card)
    var listing by rememberSaveable(card.id) { mutableStateOf(false) }
    CardSurface {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Note", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (card.items.any { it.done }) TextButton({ actions.editNote(card.id) { items -> items.filterNot { it.done } } }) { Text("Clear done") }
            if (card.items.isEmpty()) IconButton({ listing = !listing }) {
                Icon(Icons.Rounded.Checklist, "Add to-dos", Modifier.size(20.dp), tint = if (listing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onExpand) { Icon(Icons.Rounded.OpenInFull, "Open note full screen", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (expanded) Text(field.text.toString()) else PlainField(field, "Write something down", NOTE_LIMIT)
        if (listing || card.items.isNotEmpty()) Checklist(card.id, card.items, "Add a to-do") { change -> actions.editNote(card.id, change) }
    }
}

@Composable
private fun TasksCard(card: Card.Tasks, settings: Settings) {
    val actions = LocalActions.current
    var timing by remember { mutableStateOf<TaskItem?>(null) }
    fun edit(change: (List<TaskItem>) -> List<TaskItem>) =
        actions.edit { s -> s.updateCard(card.id) { if (it is Card.Tasks) it.copy(items = change(it.items)) else it } }
    CardSurface {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tasks", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (card.items.any { it.done }) TextButton({ edit { items -> items.filterNot { it.done } } }) { Text("Clear done") }
        }
        Checklist(card.id, card.items, "Add a task", { timing = it }, ::edit)
    }
    val inFront = LocalPaneActive.current
    LaunchedEffect(inFront) { if (!inFront) timing = null }
    timing?.let { task ->
        TaskDialog(task, uses24Hours(settings), { timing = null }) { next -> edit { items -> items.mapNotNull { if (it.id == task.id) next else it } } }
    }
}

@Composable
private fun CountdownCard(card: Card.Countdown) {
    val date = LocalDate.ofEpochDay(card.epochDay)
    val locale = currentLocale()
    val days = ChronoUnit.DAYS.between(LocalDate.now(), date)
    CardSurface {
        Text(card.title, style = MaterialTheme.typography.titleMedium)
        Text(
            when {
                days == 0L -> "Today"
                days == 1L -> "Tomorrow"
                days > 0 -> "$days days"
                days == -1L -> "1 day ago"
                else -> "${-days} days ago"
            },
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Light,
            color = MaterialTheme.colorScheme.primary,
        )
        Quiet(date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMMMyyyy"))))
    }
}

private fun Modifier.onHold(action: () -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
            }
            true
        }
        if (ended == null) {
            action()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }
}

@Composable
private fun WidgetCard(card: Card.Widget, resizing: Boolean, columnWidth: Dp, columns: Int, onColumns: (Int) -> Unit, onDone: () -> Unit, onHold: () -> Unit) {
    val graph = LocalContext.current.graph
    val actions = LocalActions.current
    val haptics = LocalHapticFeedback.current
    var height by remember(card) { mutableFloatStateOf(card.heightDp.toFloat()) }
    val hold by rememberUpdatedState(onHold)
    val currentColumns by rememberUpdatedState(columns)
    val info = remember(card.appWidgetId) { graph.widgets.info(card.appWidgetId) }
    if (info == null) {
        CardSurface {
            Text("Widget unavailable", style = MaterialTheme.typography.titleMedium)
            Quiet("Its app was removed or this device doesn't have it. Use Edit below to remove it.")
        }
        return
    }
    fun resize(across: Float, down: Float, startColumns: Int) {
        height = (height + down).coerceIn(WidgetController.MIN_HEIGHT.toFloat(), WidgetController.MAX_HEIGHT.toFloat())
        val next = (startColumns + (across / columnWidth.value).roundToInt()).coerceIn(1, CARD_COLUMNS)
        if (next != currentColumns) {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onColumns(next)
        }
    }
    fun save() = actions.edit { s ->
        s.updateCard(card.id) { if (it is Card.Widget) it.copy(heightDp = height.roundToInt(), columns = currentColumns) else it }
    }
    val keep by rememberUpdatedState(::save)
    DisposableEffect(resizing) { onDispose { if (resizing) keep() } }
    BoxWithConstraints(Modifier.fillMaxWidth().height(height.dp)) {
        val width = maxWidth.value.toInt()
        AndroidView(
            factory = { graph.widgets.createView(card.appWidgetId) ?: android.view.View(it) },
            modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.large).onHold {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                hold()
            },
        ) { view ->
            val size = width to card.heightDp
            if (view is android.appwidget.AppWidgetHostView && view.tag != size) {
                view.tag = size
                graph.widgets.resize(view, width, card.heightDp)
            }
        }
        if (resizing) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.35f), MaterialTheme.shapes.large)
                .border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large).pointerInput(Unit) { detectTapGestures {} }) {
                FilledIconButton(onDone, Modifier.align(Alignment.Center)) { Icon(Icons.Rounded.Check, "Finish resizing") }
                ResizeHandle("Drag to change width", Icons.Rounded.Height, 90f, DpSize(24.dp, 34.dp), Modifier.align(Alignment.CenterEnd).offset(x = OVERHANG), currentColumns, { x, _, start -> resize(x, 0f, start) }, ::save)
                ResizeHandle("Drag to change height", Icons.Rounded.Height, 0f, DpSize(34.dp, 24.dp), Modifier.align(Alignment.BottomCenter).offset(y = OVERHANG), currentColumns, { _, y, start -> resize(0f, y, start) }, ::save)
                ResizeHandle("Drag to change width and height", Icons.Rounded.OpenInFull, 90f, DpSize(26.dp, 26.dp), Modifier.align(Alignment.BottomEnd).offset(OVERHANG, OVERHANG), currentColumns, { x, y, start -> resize(x, y, start) }, ::save)
            }
        }
    }
}

@Composable
private fun ResizeHandle(label: String, icon: ImageVector, turn: Float, shape: DpSize, modifier: Modifier, columns: Int, onDrag: (Float, Float, Int) -> Unit, onEnd: () -> Unit) {
    val drag by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onEnd)
    val current by rememberUpdatedState(columns)
    Box(
        modifier.size(48.dp).systemGestureExclusion().semantics { contentDescription = label }.pointerInput(Unit) {
            var across = 0f
            var start = 0
            detectDragGestures(
                onDragStart = {
                    across = 0f
                    start = current
                },
                onDragEnd = { end() },
                onDragCancel = { end() },
            ) { change, amount ->
                change.consume()
                across += amount.x / density
                drag(across, amount.y / density, start)
            }
        },
        Alignment.Center,
    ) {
        Box(Modifier.size(shape).background(MaterialTheme.colorScheme.primary, CircleShape), Alignment.Center) {
            Icon(icon, null, Modifier.size(18.dp).rotate(turn), tint = MaterialTheme.colorScheme.onPrimary)
        }
    }
}
