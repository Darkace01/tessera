package dev.tessera.launcher.ui.tiles

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.addFavourite
import dev.tessera.launcher.data.moveApp
import dev.tessera.launcher.data.orderFavourites
import dev.tessera.launcher.data.removeFavourite
import dev.tessera.launcher.search.AppMatcher
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.SearchGlyph
import dev.tessera.launcher.ui.motion.moving
import dev.tessera.launcher.ui.settings.FullPane
import dev.tessera.launcher.ui.settings.ReorderList
import dev.tessera.launcher.ui.touch.IconButton

@Composable
fun DockEditor(state: LauncherState, model: TilesModel, onBack: () -> Unit) {
    val actions = LocalActions.current
    val field = rememberTextFieldState()
    val query = field.text.toString().trim()
    val pinned = model.favourites
    val rest = remember(model, query) {
        model.entries.values.filter { it.key !in state.favourites && (query.isEmpty() || AppMatcher.score(query, it.label) > 0) }.sortedBy { it.label.lowercase() }
    }
    FullPane("Add to dock", onBack) {
        AppFinder(field)
        LazyColumn(Modifier.padding(horizontal = 8.dp)) {
            if (query.isEmpty()) item(key = "pinned") { Heading(if (pinned.isEmpty()) "Your dock is empty" else "In your dock, left to right") }
            if (query.isEmpty() && pinned.isNotEmpty()) item(key = "order") {
                ReorderList(
                    remember(pinned) { pinned.map { it.key to it.label } },
                    { keys -> actions.edit { it.orderFavourites(keys) } },
                    leading = { key -> model.entries[key]?.let { AppIcon(it, 36.dp, state.settings.iconPack, state.settings.iconStyle, Modifier.padding(start = 12.dp)) } },
                    trailing = { key -> IconButton({ actions.edit { it.removeFavourite(key) } }) { Icon(Icons.Rounded.Close, "Remove ${model.entries[key]?.label} from dock", tint = MaterialTheme.colorScheme.error) } },
                )
            }
            item(key = "add") {
                Heading(if (query.isEmpty()) "Add an app" else if (rest.isEmpty()) "No other app matches" else "Tap to add")
            }
            items(rest, key = { "out:${it.key}" }) { app ->
                AppLine(app, state, moving(), {
                    actions.edit { it.addFavourite(app.key) }
                    field.clearText()
                }) {
                    Icon(Icons.Rounded.Add, "Add ${app.label} to dock", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
fun DrawerFiller(id: String, state: LauncherState, model: TilesModel, onBack: () -> Unit) {
    val actions = LocalActions.current
    val drawer = state.drawers.firstOrNull { it.id == id } ?: return
    val field = rememberTextFieldState()
    val query = field.text.toString().trim()
    val homes = remember(state.homeDrawers) { state.homeDrawers.flatMap { home -> home.apps.map { it to home.name } }.toMap() }
    val rest = remember(model, drawer.apps, query) {
        model.entries.values.filter { it.key !in drawer.apps && (query.isEmpty() || AppMatcher.score(query, it.label) > 0) }.sortedBy { it.label.lowercase() }
    }
    FullPane("Add to ${drawer.name}", onBack) {
        AppFinder(field)
        LazyColumn(Modifier.padding(horizontal = 8.dp)) {
            item(key = "add") { Heading(if (rest.isEmpty()) "No other app matches" else "Tap to move an app here") }
            items(rest, key = { it.key }) { app ->
                AppLine(app, state, moving(), {
                    actions.edit { it.moveApp(app.key, id) }
                    field.clearText()
                }, listOfNotNull("Work".takeIf { app.isWork }, homes[app.key]?.let { "In $it" }).joinToString(", ").ifEmpty { null }) {
                    Icon(Icons.Rounded.Add, "Add ${app.label} to ${drawer.name}", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun AppFinder(field: TextFieldState) = OutlinedTextField(
    field,
    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
    placeholder = { Text("Find an app to add") },
    lineLimits = TextFieldLineLimits.SingleLine,
    shape = MaterialTheme.shapes.extraLarge,
    leadingIcon = { SearchGlyph(24.dp) },
    trailingIcon = { if (field.text.isNotEmpty()) IconButton({ field.clearText() }) { Icon(Icons.Rounded.Close, "Clear") } },
)

@Composable
private fun Heading(text: String) =
    Text(text, Modifier.padding(start = 14.dp, top = 16.dp, bottom = 6.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

@Composable
private fun AppLine(app: AppEntry, state: LauncherState, modifier: Modifier, onClick: (() -> Unit)? = null, detail: String? = if (app.isWork) "Work" else null, trailing: @Composable () -> Unit) {
    Row(modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(app, 40.dp, state.settings.iconPack, state.settings.iconStyle)
        ActionRow(app.label, detail = detail, onClick = onClick) { trailing() }
    }
}
