package dev.tessera.launcher.ui.cards

import android.Manifest
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Place
import dev.tessera.launcher.data.Settings
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.touch.TextButton
import dev.tessera.launcher.widgets.widgetName
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.RssFeed

private class ProviderRow(val info: AppWidgetProviderInfo, val app: String, val label: String?)

@Composable
fun AddCardSheet(state: LauncherState, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val actions = LocalActions.current
    val graph = context.graph
    var countdown by remember { mutableStateOf(false) }
    val providers by produceState(emptyList<ProviderRow>()) {
        value = withContext(Dispatchers.IO) {
            graph.widgets.providers().map { info ->
                val app = graph.widgets.appLabel(info)
                ProviderRow(info, app, widgetName(app, info.loadLabel(context.packageManager).orEmpty()))
            }
        }
    }
    fun add(make: (String) -> Card) {
        val card = make(UUID.randomUUID().toString())
        actions.edit { it.copy(cards = it.cards + card) }
        onDismiss()
    }

    ModalBottomSheet(onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        LazyColumn(Modifier.padding(horizontal = 12.dp)) {
            item { Text("Add card", Modifier.padding(horizontal = 14.dp, vertical = 4.dp), style = MaterialTheme.typography.titleLarge) }
            item { ActionRow("Note", Icons.AutoMirrored.Rounded.StickyNote2, "Text and to-dos", onClick = { add { Card.Note(it) } }) }
            item { ActionRow("Tasks", Icons.Rounded.CheckBox, "With reminders and repeats", onClick = { add { Card.Tasks(it) } }) }
            item { ActionRow("Habits", Icons.Rounded.EventRepeat, "Tick off days and keep a streak", onClick = { add { Card.Habits(it) } }) }
            if (state.cards.none { it is Card.Breathe }) item { ActionRow("Breathe", Icons.Rounded.SelfImprovement, "A short breathing exercise", onClick = { add { Card.Breathe(it) } }) }
            if (state.cards.none { it is Card.Battery }) item { ActionRow("Battery", Icons.Rounded.BatteryChargingFull, onClick = { add { Card.Battery(it) } }) }
            if (state.cards.none { it is Card.Arcade }) item { ActionRow("Arcade", Icons.Rounded.SportsEsports, "Ping pong and retro games in dots", onClick = { add { Card.Arcade(it) } }) }
            if (state.cards.none { it is Card.Year }) item { ActionRow("Year in dots", Icons.Rounded.Grain, "One dot for every day", onClick = { add { Card.Year(it) } }) }
            if (state.cards.none { it is Card.Dice }) item { ActionRow("Dice and coin", Icons.Rounded.Casino, onClick = { add { Card.Dice(it) } }) }
            if (state.cards.none { it is Card.Review }) item { ActionRow("Weekly review", Icons.Rounded.Insights, "Screen time, focus and habits over 7 days", onClick = { add { Card.Review(it) } }) }
            item { ActionRow("Countdown", Icons.Rounded.Event, onClick = { countdown = true }) }
            if (state.cards.none { it is Card.Clock }) item { ActionRow("Clock", Icons.Rounded.Schedule, onClick = { add { Card.Clock(it) } }) }
            if (state.cards.none { it is Card.News }) item { ActionRow("News", Icons.Rounded.RssFeed, "Follow websites with RSS", onClick = { add { Card.News(it) } }) }
            if (state.cards.none { it is Card.Weather }) item { ActionRow("Weather", Icons.Rounded.Cloud, onClick = { add { Card.Weather(it) } }) }
            item { ActionRow("Calendar", Icons.Rounded.CalendarMonth, onClick = { add { Card.Calendar(it) } }) }
            if (state.cards.none { it is Card.Media }) item { ActionRow("Media", Icons.Rounded.MusicNote, onClick = { add { Card.Media(it) } }) }
            if (state.cards.none { it is Card.ScreenTime }) item { ActionRow("Screen time", Icons.Rounded.HourglassBottom, onClick = { add { Card.ScreenTime(it) } }) }
            if (state.cards.none { it is Card.Timer }) item { ActionRow("Work timer", Icons.Rounded.Timer, "25 minutes of work, 5 minutes of rest", onClick = { add { Card.Timer(it) } }) }
            if (state.cards.none { it is Card.Toggles }) item { ActionRow("Quick controls", Icons.Rounded.ToggleOn, "Torch, Wi-Fi, Bluetooth, Do not disturb", onClick = { add { Card.Toggles(it) } }) }
            if (state.cards.none { it is Card.Shortcuts }) item { ActionRow("Shortcuts", Icons.Rounded.PushPin, "Actions pinned from your apps", onClick = { add { Card.Shortcuts(it) } }) }
            providers.groupBy { it.info.provider.packageName to it.info.profile }.forEach { (source, rows) ->
                item {
                    Row(Modifier.padding(start = 14.dp, top = 22.dp, bottom = 6.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                        graph.apps.findByPackage(source.first)?.let { AppIcon(it, 28.dp, state.settings.iconPack, state.settings.iconStyle) }
                        Text(rows.first().app, style = MaterialTheme.typography.titleMedium)
                    }
                }
                items(rows) { row ->
                    WidgetPreview(row.info, row.label, row.app) {
                        actions.addWidget(row.info)
                        onDismiss()
                    }
                }
            }
        }
    }
    if (countdown) CountdownDialog(onDismiss = { countdown = false }) { title, day -> add { Card.Countdown(it, title, day) } }
}

@Composable
private fun CountdownDialog(onDismiss: () -> Unit, onAdd: (String, Long) -> Unit) {
    val picker = rememberDatePickerState()
    val title = rememberTextFieldState()
    DatePickerDialog(
        onDismiss,
        confirmButton = {
            TextButton(
                { picker.selectedDateMillis?.let { onAdd(title.text.toString().trim(), Math.floorDiv(it, 86_400_000L)) } },
                enabled = title.text.isNotBlank() && picker.selectedDateMillis != null,
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(
            picker,
            showModeToggle = false,
            title = {
                OutlinedTextField(
                    title,
                    Modifier.fillMaxWidth().padding(16.dp),
                    label = { Text("What are you counting down to?") },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    inputTransformation = InputTransformation.maxLength(60),
                )
            },
        )
    }
}

@Composable
fun PlaceDialog(settings: Settings, onDismiss: () -> Unit) {
    val graph = LocalContext.current.graph
    val actions = LocalActions.current
    val field = rememberTextFieldState()
    val query = field.text.toString()
    val results by produceState<List<Place>?>(emptyList(), query) {
        if (query.trim().length < 2) {
            value = emptyList()
        } else {
            delay(350)
            value = graph.weather.search(query)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Weather location") },
        text = {
            Column {
                ActionRow("Use my current location", Icons.Rounded.MyLocation, detail = if (settings.place == null) "In use" else null, onClick = {
                    actions.edit { it.copy(settings = it.settings.copy(place = null)) }
                    if (!graph.location.allowed()) actions.requestPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                    onDismiss()
                })
                OutlinedTextField(field, Modifier.fillMaxWidth(), label = { Text("Town or city") }, lineLimits = TextFieldLineLimits.SingleLine)
                val places = results
                if (places == null) Text("Couldn't search. Check your connection.", Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.error)
                LazyColumn(Modifier.heightIn(max = 260.dp).padding(top = 8.dp)) {
                    items(places.orEmpty()) { place ->
                        ActionRow(place.name, Icons.Rounded.Place, onClick = {
                            actions.edit { it.copy(settings = it.settings.copy(place = place)) }
                            onDismiss()
                        })
                    }
                }
            }
        },
        confirmButton = {
            TextButton({ actions.edit { it.copy(settings = it.settings.copy(fahrenheit = !settings.fahrenheit)) } }) {
                Text(if (settings.fahrenheit) "Use °C" else "Use °F")
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Close") } },
    )
}
