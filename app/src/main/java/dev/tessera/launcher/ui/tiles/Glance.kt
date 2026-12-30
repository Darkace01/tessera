package dev.tessera.launcher.ui.tiles

import android.text.format.DateFormat
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.calendar.CalendarEvent
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Settings
import dev.tessera.launcher.data.weatherGlyph
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.cards.ClockFace
import dev.tessera.launcher.ui.cards.rememberMinute
import dev.tessera.launcher.ui.currentLocale
import dev.tessera.launcher.ui.motion.GlyphIcon
import dev.tessera.launcher.weather.describeWeather
import dev.tessera.launcher.weather.formatDegrees
import java.time.LocalDate
import java.time.LocalTime
import java.util.Date

fun glanceEvent(event: CalendarEvent, now: Long, today: LocalDate, time: String): String {
    val tomorrow = event.date.isAfter(today)
    return when {
        event.allDay -> if (tomorrow) "Tomorrow: ${event.title}" else event.title
        event.begin <= now -> "Now: ${event.title}"
        else -> if (tomorrow) "Tomorrow $time ${event.title}" else "$time ${event.title}"
    }
}

@Composable
fun Glance(settings: Settings, onSettings: () -> Unit, onClick: () -> Unit) {
    val context = LocalContext.current
    val graph = context.graph
    val locale = currentLocale()
    val now = rememberMinute()
    val clock = DateFormat.getTimeFormat(context)
    val forecast by graph.weather.forecast.collectAsStateWithLifecycle()
    val next by produceState<CalendarEvent?>(null, now / 60_000) { value = graph.calendar.upcoming(days = 1, limit = 1).firstOrNull() }
    val date = remember(now / 60_000, locale) { DateFormat.format(DateFormat.getBestDateTimePattern(locale, "EEEdMMM"), now).toString() }
    val weather = forecast?.let { "${formatDegrees(it.temperature, settings.fahrenheit)} ${describeWeather(it.code).lowercase(locale)}" }
    val event = next?.let { glanceEvent(it, now, LocalDate.now(), clock.format(Date(it.begin))) }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).combinedClickable(onClickLabel = "Open cards", onLongClickLabel = "Clock settings", onLongClick = onSettings, onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        ClockFace(settings, small = true)
        forecast?.let { GlyphIcon(weatherGlyph(it.code, LocalTime.now().hour.let { hour -> hour < 6 || hour >= 20 }), 28.dp, MaterialTheme.colorScheme.primary, repeatAfter = 5_000) }
        Column(Modifier.weight(1f)) {
            Text(listOfNotNull(date, weather).joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
            event?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@Composable
fun SuggestedRow(apps: List<AppEntry>, state: LauncherState, badges: Map<String, Int>, onAppMenu: (AppEntry) -> Unit) {
    val actions = LocalActions.current
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        val columns = (maxWidth / (state.settings.iconSize + 28).dp).toInt().coerceAtLeast(1)
        Row(Modifier.fillMaxWidth()) {
            repeat(columns) { index ->
                val app = apps.getOrNull(index)
                Column(Modifier.weight(1f)) {
                    if (app != null) {
                        Tile(
                            app, state.settings, badges[app.packageName] ?: 0, app.packageName in state.lockedPackages, false, 1f,
                            { actions.launch(app, it) }, { onAppMenu(app) },
                        )
                    }
                }
            }
        }
    }
}
