package dev.tessera.launcher.ui.settings

import android.content.ClipboardManager
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.data.DrawerStyle
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Look
import dev.tessera.launcher.data.ThemeMode
import dev.tessera.launcher.data.look
import dev.tessera.launcher.data.readLook
import dev.tessera.launcher.data.readyLooks
import dev.tessera.launcher.data.saveLook
import dev.tessera.launcher.data.share
import dev.tessera.launcher.data.wearing
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.TextPrompt
import dev.tessera.launcher.ui.theme.Accents
import dev.tessera.launcher.ui.theme.isDark
import dev.tessera.launcher.ui.touch.IconButton
import dev.tessera.launcher.ui.touch.TextButton
import dev.tessera.launcher.ui.touch.clickable
import kotlinx.coroutines.launch

@Composable
fun LooksRow(state: LauncherState) {
    val actions = LocalActions.current
    val context = LocalContext.current
    var naming by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    val worn = state.settings.look("")
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 6.dp), Arrangement.spacedBy(10.dp)) {
        (state.looks + readyLooks).forEachIndexed { index, look ->
            LookTile(look, look.copy(name = "") == worn, if (index < state.looks.size) ({ actions.edit { s -> s.copy(looks = s.looks.filterNot { it.name == look.name }) } }) else null) {
                actions.edit { it.copy(settings = it.settings.wearing(look)) }
            }
        }
    }
    ActionRow("Save this look", detail = "Colours, font, icons, corners and spacing", onClick = { naming = true })
    ActionRow("Share this look", onClick = {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, state.settings.look("Shared look").share())
        actions.open(Intent.createChooser(send, null))
    })
    ActionRow("Add a shared look", detail = "Paste the text someone sent you", onClick = { adding = true })
    if (naming) TextPrompt("Name this look", "", "Save", onDismiss = { naming = false }) { name -> actions.edit { it.saveLook(it.settings.look(name.take(40))) } }
    if (adding) {
        val clip = remember { context.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString().orEmpty().takeIf { readLook(it) != null }.orEmpty() }
        val field = rememberTextFieldState(clip)
        val found = readLook(field.text.toString())
        AlertDialog(
            { adding = false },
            title = { Text("Add a shared look") },
            text = {
                OutlinedTextField(
                    field, Modifier.fillMaxWidth(), label = { Text("Shared text") }, isError = field.text.isNotEmpty() && found == null,
                    supportingText = { Text(if (field.text.isNotEmpty() && found == null) "That isn't a Tessera look." else found?.name.orEmpty()) },
                    lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 5), inputTransformation = InputTransformation.maxLength(4_100),
                )
            },
            confirmButton = {
                TextButton({
                    found?.let { look -> actions.edit { s -> s.saveLook(look).let { it.copy(settings = it.settings.wearing(look)) } } }
                    adding = false
                }, enabled = found != null) { Text("Use look") }
            },
            dismissButton = { TextButton({ adding = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun LookTile(look: Look, worn: Boolean, onRemove: (() -> Unit)?, onWear: () -> Unit) {
    val dark = isDark(look.theme, look.backdrop)
    val ground = look.backdrop?.let { Color(it) } ?: when {
        look.theme == ThemeMode.Black -> Color.Black
        look.theme == ThemeMode.Sun -> Color(0xFFF6E7C1)
        dark -> Color(0xFF0E0F11)
        else -> Color(0xFFF3F4F5)
    }
    fun shade(index: Int) = Accents.getOrElse(index) { Accents[0] }.let { if (dark) it.onDark else it.onLight }
    val tone = look.customAccent?.let { Color(it) } ?: shade(look.accent)
    val outer = MaterialTheme.shapes.medium
    Column(Modifier.width(92.dp).clip(outer).clickable(onClickLabel = "Use ${look.name}", onClick = onWear)) {
        Column(
            Modifier.fillMaxWidth().height(116.dp).clip(outer).background(ground).border(if (worn) 2.dp else 1.dp, if (worn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, outer).padding(8.dp),
            Arrangement.spacedBy((look.gap / 2 + 2).dp),
        ) {
            repeat(5) { index ->
                val colour = if (look.rainbowDrawers) shade(index) else tone
                when (look.drawerStyle) {
                    DrawerStyle.Filled -> Box(Modifier.fillMaxWidth().height(14.dp).background(colour, RoundedCornerShape((look.corners / 3).dp)))
                    DrawerStyle.Card -> Box(Modifier.fillMaxWidth().height(14.dp).background(tone.copy(alpha = 0.25f), RoundedCornerShape((look.corners / 3).dp)))
                    DrawerStyle.Plain -> Box(Modifier.width((30 + index * 7 % 20).dp).height(6.dp).background(tone, RoundedCornerShape(2.dp)))
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(look.name, Modifier.weight(1f).padding(top = 4.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
            if (onRemove != null) IconButton(onRemove) { Icon(Icons.Rounded.Close, "Remove ${look.name}", Modifier.padding(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
fun PhotoRows() {
    val graph = LocalContext.current.graph
    val actions = LocalActions.current
    val scope = rememberCoroutineScope()
    val version by graph.backdrops.version.collectAsStateWithLifecycle()
    listOf(false to "Day photo", true to "Night photo").forEach { (night, title) ->
        val chosen = remember(version) { graph.backdrops.has(night) }
        val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) scope.launch { if (!graph.backdrops.save(night, uri)) actions.message("Couldn't use that photo") }
        }
        ActionRow(title, detail = if (chosen) "Tap to change" else if (night) "Shown with dark themes" else "Shown with light themes", onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
            if (chosen) IconButton({ graph.backdrops.remove(night) }) { Icon(Icons.Rounded.Close, "Remove ${title.lowercase()}") }
        }
    }
}
