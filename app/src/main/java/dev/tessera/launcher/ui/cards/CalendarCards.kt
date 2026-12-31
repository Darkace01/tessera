package dev.tessera.launcher.ui.cards

import android.Manifest
import android.content.Intent
import android.provider.CalendarContract
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.tessera.launcher.calendar.CalendarEvent
import dev.tessera.launcher.calendar.days
import dev.tessera.launcher.calendar.monthDays
import dev.tessera.launcher.data.CalendarDesign
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.EventColour
import dev.tessera.launcher.data.updateCard
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.currentLocale
import dev.tessera.launcher.ui.settings.ColourDialog
import dev.tessera.launcher.ui.theme.inkOn
import dev.tessera.launcher.ui.touch.FilterChip
import dev.tessera.launcher.ui.touch.IconButton
import dev.tessera.launcher.ui.touch.clickable
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Date

@Composable
internal fun CardTitle(title: String, onTune: (() -> Unit)?, tools: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        tools()
        if (onTune != null) SmallButton(Icons.Rounded.Tune, "Change $title design", onTune)
    }
}

@Composable
internal fun SmallButton(icon: ImageVector, label: String, onClick: () -> Unit) =
    IconButton(onClick, Modifier.size(40.dp)) { Icon(icon, label, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }

@Composable
fun CalendarCard(card: Card.Calendar, now: Long) {
    val graph = LocalContext.current.graph
    val actions = LocalActions.current
    val locale = currentLocale()
    var allowed by remember { mutableStateOf(graph.calendar.allowed()) }
    var tuning by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        allowed = graph.calendar.allowed()
        onPauseOrDispose {}
    }
    if (!allowed) {
        CardSurface(onClick = { actions.requestPermission(Manifest.permission.READ_CALENDAR) }) {
            Text("Calendar", style = MaterialTheme.typography.titleMedium)
            Quiet("Tap to show your next events here.")
        }
        return
    }
    val today = remember(now / 60_000) { LocalDate.now() }
    val first = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
    var pickedDay by rememberSaveable(today.toEpochDay()) { mutableLongStateOf(today.toEpochDay()) }
    var turned by rememberSaveable { mutableLongStateOf(0) }
    val month = YearMonth.from(today).plusMonths(turned)
    val picked = LocalDate.ofEpochDay(pickedDay)
    val range = when (card.design) {
        CalendarDesign.Month, CalendarDesign.Planner -> monthDays(month, first).let { it.first()..it.last() }
        CalendarDesign.Week -> today.with(TemporalAdjusters.previousOrSame(first)).let { it..it.plusDays(6) }
        CalendarDesign.Today -> today..today
        CalendarDesign.List -> today..today.plusDays(7)
        CalendarDesign.Agenda -> today..today.plusDays(14)
    }
    val events by produceState(emptyList<CalendarEvent>(), range, now / 60_000) { value = graph.calendar.between(range.start, range.endInclusive) }
    val primary = MaterialTheme.colorScheme.primary
    val paint: (CalendarEvent) -> Color = { event ->
        when (card.colour) {
            EventColour.Primary -> primary
            EventColour.Calendar -> Color(event.color or 0xFF000000.toInt())
            EventColour.Custom -> card.custom?.let { Color(it) } ?: primary
        }
    }
    val accent = if (card.colour == EventColour.Custom) card.custom?.let { Color(it) } ?: primary else primary
    fun on(day: LocalDate) = events.filter { day in it.days() }
    val coming = events.filter { it.allDay || it.end > now }
    val show: (CalendarEvent) -> Unit = { actions.open(Intent(Intent.ACTION_VIEW, it.uri)) }
    val add: (LocalDate) -> Unit = { day ->
        val start = if (day == today) LocalTime.now().plusHours(1).withMinute(0).withSecond(0) else LocalTime.of(9, 0)
        val time = day.atTime(start).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        actions.open(Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, time))
    }
    val openCalendar: () -> Unit = {
        actions.open(Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath("$now").build()))
    }

    CardSurface(onClick = openCalendar) {
        val monthly = card.design == CalendarDesign.Month || card.design == CalendarDesign.Planner
        val title = if (monthly) month.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "LLLLyyyy"), locale)) else "Calendar"
        CardTitle(title, { tuning = true }) {
            if (monthly) {
                SmallButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous month") { turned-- }
                SmallButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next month") { turned++ }
            }
            SmallButton(Icons.Rounded.Add, "Add event") { add(if (monthly || card.design == CalendarDesign.Week) picked else today) }
        }
        when (card.design) {
            CalendarDesign.List -> if (coming.isEmpty()) Quiet("Nothing in the next seven days.") else coming.take(5).forEach { EventLine(it, paint(it), today, true) { show(it) } }
            CalendarDesign.Agenda -> {
                val days = generateSequence(range.start) { it.plusDays(1) }.takeWhile { it <= range.endInclusive }.map { day -> day to coming.filter { day in it.days() } }.filter { it.second.isNotEmpty() }.take(5).toList()
                if (days.isEmpty()) Quiet("Nothing in the next two weeks.")
                days.forEach { (day, list) ->
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.width(44.dp).padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${day.dayOfMonth}", fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, color = if (day == today) accent else MaterialTheme.colorScheme.onSurface)
                            Quiet(day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale))
                        }
                        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                            list.take(4).forEach { event -> EventBlock(event, paint(event)) { show(event) } }
                            if (list.size > 4) Quiet("${list.size - 4} more")
                        }
                    }
                }
            }
            CalendarDesign.Today -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(today.dayOfWeek.getDisplayName(TextStyle.FULL, locale), color = accent, style = MaterialTheme.typography.titleMedium)
                    Text("${today.dayOfMonth}", fontSize = 64.sp, lineHeight = 68.sp, fontWeight = FontWeight.Light)
                    Quiet(today.month.getDisplayName(TextStyle.FULL, locale))
                }
                Column(Modifier.weight(1f)) {
                    if (coming.isEmpty()) Quiet("Nothing else today.") else coming.take(3).forEach { EventLine(it, paint(it), today, false) { show(it) } }
                }
            }
            CalendarDesign.Week -> {
                Row(Modifier.fillMaxWidth()) {
                    repeat(7) { index ->
                        val day = range.start.plusDays(index.toLong())
                        DayCell(day, today, picked, accent, on(day).map(paint), true, Modifier.weight(1f)) { pickedDay = day.toEpochDay() }
                    }
                }
                DayEvents(on(picked), picked, today, paint, show)
            }
            CalendarDesign.Month -> {
                WeekdayRow(range.start)
                monthDays(month, first).chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            DayCell(day, today, picked, accent, on(day).map(paint), YearMonth.from(day) == month, Modifier.weight(1f), named = false) { pickedDay = day.toEpochDay() }
                        }
                    }
                }
                DayEvents(on(picked), picked, today, paint, show)
            }
            CalendarDesign.Planner -> {
                WeekdayRow(range.start)
                monthDays(month, first).chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(2.dp)) {
                        week.forEach { day ->
                            PlannerCell(day, on(day), day == today, day == picked, YearMonth.from(day) == month, accent, paint, Modifier.weight(1f)) { pickedDay = day.toEpochDay() }
                        }
                    }
                }
                DayEvents(on(picked), picked, today, paint, show)
            }
        }
    }
    if (tuning) CalendarSheet(card) { tuning = false }
}

@Composable
private fun WeekdayRow(start: LocalDate) {
    val locale = currentLocale()
    Row(Modifier.fillMaxWidth()) {
        repeat(7) { index ->
            Text(
                start.plusDays(index.toLong()).dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

private fun describe(day: LocalDate, count: Int, locale: java.util.Locale): String {
    val date = "${day.dayOfWeek.getDisplayName(TextStyle.FULL, locale)} ${day.dayOfMonth} ${day.month.getDisplayName(TextStyle.FULL, locale)}"
    return if (count == 0) date else "$date, $count ${if (count == 1) "event" else "events"}"
}

@Composable
private fun DayCell(day: LocalDate, today: LocalDate, picked: LocalDate, accent: Color, dots: List<Color>, inside: Boolean, modifier: Modifier, named: Boolean = true, onPick: () -> Unit) {
    val locale = currentLocale()
    val chosen = day == picked
    val ink = when {
        chosen -> inkOn(accent)
        day == today -> accent
        inside -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }
    Column(
        modifier.clip(MaterialTheme.shapes.small).clickable(onClick = onPick).semantics(mergeDescendants = true) { contentDescription = describe(day, dots.size, locale) }.padding(vertical = 3.dp),
        Arrangement.spacedBy(3.dp),
        Alignment.CenterHorizontally,
    ) {
        if (named) Quiet(day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale))
        Box(Modifier.size(32.dp).background(if (chosen) accent else Color.Transparent, CircleShape), Alignment.Center) {
            Text("${day.dayOfMonth}", color = ink, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = if (day == today || chosen) FontWeight.Bold else FontWeight.Normal)
        }
        Row(Modifier.height(5.dp), Arrangement.spacedBy(2.dp)) {
            dots.take(3).forEach { Box(Modifier.size(5.dp).background(if (inside) it else it.copy(alpha = 0.4f), CircleShape)) }
        }
    }
}

@Composable
private fun PlannerCell(day: LocalDate, events: List<CalendarEvent>, isToday: Boolean, chosen: Boolean, inside: Boolean, accent: Color, paint: (CalendarEvent) -> Color, modifier: Modifier, onPick: () -> Unit) {
    val locale = currentLocale()
    val shape = MaterialTheme.shapes.small
    Column(
        modifier.fillMaxHeight().heightIn(min = 52.dp).clip(shape)
            .then(if (isToday || chosen) Modifier.border(if (isToday) 1.5.dp else 1.dp, if (isToday) accent else MaterialTheme.colorScheme.outline, shape) else Modifier)
            .clickable(onClick = onPick).semantics(mergeDescendants = true) { contentDescription = describe(day, events.size, locale) }.padding(2.dp),
        Arrangement.spacedBy(2.dp),
        Alignment.CenterHorizontally,
    ) {
        Text("${day.dayOfMonth}", fontSize = 13.sp, lineHeight = 17.sp, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal, color = if (inside) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
        events.take(2).forEach { event ->
            val fill = paint(event).copy(alpha = if (inside) 1f else 0.4f)
            Text(
                event.title, Modifier.fillMaxWidth().background(fill, RoundedCornerShape(3.dp)).padding(horizontal = 2.dp),
                fontSize = 9.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, color = inkOn(paint(event)),
            )
        }
        if (events.size > 2) Text("+${events.size - 2}", fontSize = 9.sp, lineHeight = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DayEvents(events: List<CalendarEvent>, day: LocalDate, today: LocalDate, paint: (CalendarEvent) -> Color, onOpen: (CalendarEvent) -> Unit) {
    if (events.isEmpty()) {
        val name = day.dayOfWeek.getDisplayName(TextStyle.FULL, currentLocale())
        Quiet(if (day == today) "Nothing today." else "Nothing on $name ${day.dayOfMonth}.")
    }
    events.take(5).forEach { EventLine(it, paint(it), today, false) { onOpen(it) } }
    if (events.size > 5) Quiet("${events.size - 5} more")
}

@Composable
private fun EventLine(event: CalendarEvent, colour: Color, today: LocalDate, dated: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val locale = currentLocale()
    val day = when {
        !dated -> null
        event.date.isBefore(today) -> "Now"
        event.date == today -> "Today"
        event.date == today.plusDays(1) -> "Tomorrow"
        else -> event.date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
    }
    val time = if (event.allDay) "all day" else DateFormat.getTimeFormat(context).format(Date(event.begin))
    val whole = if (day != null) "$day, $time" else time.replaceFirstChar { it.uppercase(locale) }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick).height(IntrinsicSize.Min).padding(vertical = 4.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(colour, CircleShape))
        Column {
            Text(event.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Quiet(listOf(whole, event.location).filter { it.isNotBlank() }.joinToString(" at "))
        }
    }
}

@Composable
private fun EventBlock(event: CalendarEvent, colour: Color, onClick: () -> Unit) {
    val context = LocalContext.current
    val ink = inkOn(colour)
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(colour).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp)) {
        Text(event.title, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
        val clock = DateFormat.getTimeFormat(context)
        Text(if (event.allDay) "All day" else "${clock.format(Date(event.begin))} to ${clock.format(Date(event.end))}", color = ink, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun CalendarSheet(card: Card.Calendar, onDismiss: () -> Unit) {
    val actions = LocalActions.current
    val primary = MaterialTheme.colorScheme.primary.toArgb()
    var picking by remember { mutableStateOf(false) }
    fun set(change: (Card.Calendar) -> Card.Calendar) = actions.edit { s -> s.updateCard(card.id) { if (it is Card.Calendar) change(it) else it } }
    ModalBottomSheet(onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, scrimColor = Color.Black.copy(alpha = 0.2f)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 32.dp), Arrangement.spacedBy(8.dp)) {
            Text("Calendar design", style = MaterialTheme.typography.titleLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalendarDesign.entries.forEach { design -> FilterChip(card.design == design, { set { it.copy(design = design) } }, { Text(design.title) }) }
            }
            Text("Event colour", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EventColour.entries.forEach { colour ->
                    FilterChip(card.colour == colour, { if (colour == EventColour.Custom) picking = true else set { it.copy(colour = colour) } }, { Text(colour.title) })
                }
            }
        }
    }
    if (picking) ColourDialog("Event colour", card.custom ?: primary, { picking = false }) { chosen -> set { it.copy(colour = EventColour.Custom, custom = chosen) } }
}
