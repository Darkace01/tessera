package dev.tessera.launcher.ui.tiles

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import dev.tessera.launcher.data.removeFavourite
import dev.tessera.launcher.data.shiftFavourite
import dev.tessera.launcher.search.AppMatcher
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.motion.moving
import dev.tessera.launcher.ui.settings.FullPane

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
        OutlinedTextField(
            field,
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            placeholder = { Text("Find an app to add") },
            lineLimits = TextFieldLineLimits.SingleLine,
            shape = MaterialTheme.shapes.extraLarge,
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton({ field.clearText() }) { Icon(Icons.Rounded.Close, "Clear") } },
        )
        LazyColumn(Modifier.padding(horizontal = 8.dp)) {
            if (query.isEmpty()) item(key = "pinned") { Heading(if (pinned.isEmpty()) "Your dock is empty" else "In your dock, left to right") }
            if (query.isEmpty()) itemsIndexed(pinned, key = { _, app -> "in:${app.key}" }) { index, app ->
                AppLine(app, state, moving()) {
                    IconButton({ actions.edit { it.shiftFavourite(app.key, -1) } }, enabled = index > 0) { Icon(Icons.Rounded.ArrowUpward, "Move ${app.label} left") }
                    IconButton({ actions.edit { it.shiftFavourite(app.key, 1) } }, enabled = index < pinned.lastIndex) { Icon(Icons.Rounded.ArrowDownward, "Move ${app.label} right") }
                    IconButton({ actions.edit { it.removeFavourite(app.key) } }) { Icon(Icons.Rounded.Close, "Remove ${app.label} from dock", tint = MaterialTheme.colorScheme.error) }
                }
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
private fun Heading(text: String) =
    Text(text, Modifier.padding(start = 14.dp, top = 16.dp, bottom = 6.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

@Composable
private fun AppLine(app: AppEntry, state: LauncherState, modifier: Modifier, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit) {
    Row(modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(app, 40.dp, state.settings.iconPack, state.settings.iconStyle)
        ActionRow(app.label, detail = if (app.isWork) "Work" else null, onClick = onClick) { trailing() }
    }
}
