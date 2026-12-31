package dev.tessera.launcher.ui.search

import android.Manifest
import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.tessera.launcher.assist.preferred
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.TaskItem
import dev.tessera.launcher.data.addTask
import dev.tessera.launcher.data.launchScore
import dev.tessera.launcher.data.parseNote
import dev.tessera.launcher.data.parseTask
import dev.tessera.launcher.data.suggestions
import dev.tessera.launcher.games.GameKind
import dev.tessera.launcher.graph
import dev.tessera.launcher.search.AppMatcher
import dev.tessera.launcher.search.Calculator
import dev.tessera.launcher.search.ContactHit
import dev.tessera.launcher.search.UnitConverter
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.SearchGlyph
import dev.tessera.launcher.ui.cards.allowReminders
import dev.tessera.launcher.ui.cards.dueLabel
import dev.tessera.launcher.ui.currentLocale
import dev.tessera.launcher.ui.motion.appear
import dev.tessera.launcher.ui.motion.moving
import dev.tessera.launcher.ui.tiles.Tile
import dev.tessera.launcher.ui.touch.IconButton
import java.time.LocalTime
import java.util.UUID

private class SettingLink(val title: String, val action: String, val terms: String)

private val settingLinks = listOf(
    SettingLink("Wi-Fi", Settings.ACTION_WIFI_SETTINGS, "wifi wireless internet network"),
    SettingLink("Bluetooth", Settings.ACTION_BLUETOOTH_SETTINGS, "bluetooth headphones"),
    SettingLink("Display", Settings.ACTION_DISPLAY_SETTINGS, "display brightness screen dark"),
    SettingLink("Sound", Settings.ACTION_SOUND_SETTINGS, "sound volume ringtone vibrate"),
    SettingLink("Battery saver", Settings.ACTION_BATTERY_SAVER_SETTINGS, "battery saver power"),
    SettingLink("Location", Settings.ACTION_LOCATION_SOURCE_SETTINGS, "location gps"),
    SettingLink("Aeroplane mode", Settings.ACTION_AIRPLANE_MODE_SETTINGS, "aeroplane airplane flight mode"),
    SettingLink("Date and time", Settings.ACTION_DATE_SETTINGS, "date time clock timezone"),
    SettingLink("Language", Settings.ACTION_LOCALE_SETTINGS, "language locale region"),
    SettingLink("Storage", Settings.ACTION_INTERNAL_STORAGE_SETTINGS, "storage space memory"),
    SettingLink("Accessibility", Settings.ACTION_ACCESSIBILITY_SETTINGS, "accessibility talkback font"),
    SettingLink("Security", Settings.ACTION_SECURITY_SETTINGS, "security fingerprint pin lock"),
    SettingLink("All settings", Settings.ACTION_SETTINGS, "settings"),
)

private class Hit(val id: String, val title: String, val detail: String?, val icon: ImageVector?, val app: AppEntry? = null, val number: String? = null, val run: () -> Unit)

fun rankApps(query: String, apps: Collection<AppEntry>, state: LauncherState, hour: Int, limit: Int): List<AppEntry> =
    apps.asSequence()
        .map { it to AppMatcher.score(query, it.label) }
        .filter { it.second > 0 }
        .sortedByDescending { (app, score) -> score + state.launchScore(app.key, hour).coerceAtMost(60) }
        .take(limit)
        .map { it.first }
        .toList()

@Composable
fun SearchOverlay(state: LauncherState, entries: Map<String, AppEntry>, focused: Boolean, badges: Map<String, Int>, onAppMenu: (AppEntry) -> Unit, onGames: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val actions = LocalActions.current
    val graph = context.graph
    val query = rememberTextFieldState()
    val trimmed = query.text.toString().trim()
    val focus = remember { FocusRequester() }
    val hour = remember { LocalTime.now().hour }
    val locale = currentLocale()
    LaunchedEffect(Unit) { focus.requestFocus() }

    val contacts by produceState(emptyList<ContactHit>(), trimmed) { value = graph.contacts.search(trimmed) }
    val apps = remember(trimmed, entries, state.launches) { rankApps(trimmed, entries.values, state, hour, 6) }
    val suggested = remember(entries, state.launches, state.favourites, state.settings.suggestDocked) {
        val ranked = state.suggestions(entries.values.toList(), hour, 8)
        ranked.ifEmpty { entries.values.filter { state.settings.suggestDocked || it.key !in state.favourites }.sortedBy { it.label.lowercase() }.take(8) }
    }

    fun copy(value: String) {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Result", value))
        actions.message("Copied $value")
    }

    val helper = remember { graph.assistants.installed().preferred() }

    val spots = remember { HashMap<String, LayoutCoordinates>() }
    val hits = buildList {
        if (trimmed.isEmpty()) return@buildList
        Calculator.evaluate(trimmed)?.let { result ->
            val text = Calculator.format(result)
            add(Hit("calc", text, "$trimmed, tap to copy", Icons.Rounded.Calculate) { copy(text) })
        }
        UnitConverter.convert(trimmed)?.let { result ->
            add(Hit("unit", result.to, "${result.from}, tap to copy", Icons.Rounded.SwapHoriz) { copy(result.to) })
        }
        parseTimer(trimmed)?.let { seconds ->
            add(Hit("timer", "Start a timer", spellTimer(seconds), Icons.Rounded.Timer) {
                if (actions.open(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, seconds).putExtra(AlarmClock.EXTRA_SKIP_UI, true))) {
                    onClose()
                    actions.message("Timer started for ${spellTimer(seconds)}")
                }
            })
        }
        parseAlarm(trimmed)?.let { time ->
            add(Hit("alarm", "Set an alarm", time.toString(), Icons.Rounded.Alarm) {
                actions.open(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, time.hour).putExtra(AlarmClock.EXTRA_MINUTES, time.minute))
            })
        }
        apps.forEach { app -> add(Hit("app:${app.key}", app.label, if (app.isWork) "Work" else null, null, app) { actions.launch(app, spots[app.key]?.takeIf { it.isAttached }?.boundsInWindow()) }) }
        parseTask(trimmed, System.currentTimeMillis())?.let { task ->
            add(Hit("task", "Add a task", listOfNotNull(task.text, task.due.takeIf { it > 0 }?.let { dueLabel(it, locale) }).joinToString(", "), Icons.Rounded.CheckBox) {
                actions.edit { it.addTask(TaskItem(UUID.randomUUID().toString(), task.text, due = task.due), UUID.randomUUID().toString()) }
                if (task.due > 0) actions.allowReminders(graph)
                onClose()
                actions.message("Added to your tasks")
            })
        }
        parseNote(trimmed)?.let { text ->
            add(Hit("note", "Save a note", text, Icons.AutoMirrored.Rounded.StickyNote2) {
                actions.edit { it.copy(cards = it.cards + Card.Note(UUID.randomUUID().toString(), text)) }
                onClose()
                actions.message("Saved as a new note on your cards")
            })
        }
        contacts.forEach { contact ->
            add(Hit("contact:${contact.id}", contact.name, contact.number, Icons.Rounded.Person, number = contact.number) {
                actions.open(Intent(Intent.ACTION_VIEW, contact.lookup))
            })
        }
        if (trimmed.length >= 3) {
            settingLinks.filter { link -> link.terms.split(' ').any { it.startsWith(trimmed.lowercase()) } }.take(3).forEach { link ->
                add(Hit("setting:${link.title}", link.title, "Device settings", Icons.Rounded.Settings) { actions.open(Intent(link.action)) })
            }
        }
        if (!focused) {
            if (trimmed.length >= 3 && (GameKind.entries.any { it.title.startsWith(trimmed, true) } || "games".startsWith(trimmed, true) || "arcade".startsWith(trimmed, true))) {
                add(Hit("games", "Games", "Ping pong, snake and more", Icons.Rounded.SportsEsports, run = onGames))
            }
            helper?.let { add(Hit("ask", "Ask ${it.label}", trimmed, Icons.Rounded.AutoAwesome) { actions.ask(it, trimmed) }) }
            add(Hit("web", "Search the web", trimmed, Icons.Rounded.Search) {
                val opened = actions.open(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, trimmed))
                if (!opened) actions.open(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(trimmed))))
            })
            add(Hit("store", "Find in Play Store", trimmed, Icons.Rounded.Shop) {
                actions.open(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?c=apps&q=" + Uri.encode(trimmed))))
            })
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().imePadding(), Alignment.BottomCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 12.dp)) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), reverseLayout = true, verticalArrangement = Arrangement.Bottom) {
                items(hits, key = { it.id }) { hit ->
                    val leading: @Composable () -> Unit = { hit.app?.let { AppIcon(it, 36.dp, state.settings.iconPack, state.settings.iconStyle, Modifier.onPlaced { at -> spots[it.key] = at }) } }
                    Row(moving(), verticalAlignment = Alignment.CenterVertically) {
                        leading()
                        Box(Modifier.weight(1f)) {
                            ActionRow(hit.title, hit.icon, hit.detail, onClick = hit.run) {
                                hit.number?.let { number ->
                                    IconButton({ actions.open(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))) }) {
                                        Icon(Icons.Rounded.Call, "Call ${hit.title}", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
                if (trimmed.isEmpty()) {
                    if (!graph.contacts.allowed()) {
                        item { ActionRow("Search contacts too", Icons.Rounded.Person, "Allow access to contacts", onClick = { actions.requestPermission(Manifest.permission.READ_CONTACTS) }) }
                    }
                    items(suggested.chunked(4).asReversed()) { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEachIndexed { index, app ->
                                Tile(
                                    app, state.settings, badges[app.packageName] ?: 0, app.packageName in state.lockedPackages, false, 1f,
                                    { actions.launch(app, it) }, { onAppMenu(app) }, Modifier.weight(1f).appear(index * 35),
                                )
                            }
                            repeat(4 - row.size) { Box(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            OutlinedTextField(
                query,
                Modifier.fillMaxWidth().padding(vertical = 10.dp).focusRequester(focus),
                placeholder = { Text("Apps, contacts, sums, task buy milk") },
                lineLimits = TextFieldLineLimits.SingleLine,
                inputTransformation = InputTransformation.maxLength(200),
                shape = MaterialTheme.shapes.extraLarge,
                leadingIcon = { SearchGlyph(24.dp) },
                trailingIcon = { IconButton({ if (query.text.isEmpty()) onClose() else query.clearText() }) { Icon(Icons.Rounded.Close, if (query.text.isEmpty()) "Close search" else "Clear") } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                onKeyboardAction = { hits.firstOrNull()?.run?.invoke() },
            )
        }
    }
}
