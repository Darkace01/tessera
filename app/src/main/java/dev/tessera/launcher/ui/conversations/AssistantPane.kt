package dev.tessera.launcher.ui.conversations

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.tessera.launcher.assist.pick
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.touch.Button
import dev.tessera.launcher.ui.touch.FilterChip
import dev.tessera.launcher.ui.touch.IconButton
import dev.tessera.launcher.ui.touch.TextButton
import dev.tessera.launcher.ui.touch.clickable

private val ideas = listOf("Plan my day", "Explain something simply", "Help me write a message", "What can I cook tonight?")

@Composable
fun AssistantPane(state: LauncherState) {
    val actions = LocalActions.current
    val assistants = LocalContext.current.graph.assistants
    var helpers by remember { mutableStateOf(assistants.installed()) }
    LifecycleResumeEffect(Unit) {
        helpers = assistants.installed()
        onPauseOrDispose {}
    }
    val draft = rememberTextFieldState()
    val helper = helpers.pick(state.assistant)
    if (helper == null) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
            Text("No assistant found on this phone.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button({ actions.open(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) }) { Text("Choose an assistant") }
        }
        return
    }
    fun send(text: String) {
        if (text.isBlank()) return
        actions.ask(helper, text.trim())
        draft.clearText()
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp), Arrangement.spacedBy(10.dp)) {
            if (helpers.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    helpers.forEach { FilterChip(it == helper, { actions.edit { s -> s.copy(assistant = it.packageName) } }, { Text(it.label) }) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable(onClickLabel = "Talk") { actions.talk(helper) },
                    Alignment.Center,
                ) { Icon(Icons.Rounded.Mic, "Talk to ${helper.label}", Modifier.size(34.dp), tint = MaterialTheme.colorScheme.onPrimary) }
                Column(Modifier.weight(1f)) {
                    Text(helper.label, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        if (helper.takesText) "Tap to talk, or type below. The answer opens in ${helper.label}." else "Tap to talk. Typed questions are copied so you can paste them in ${helper.label}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (state.asked.isEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ideas.forEach { idea -> SuggestionChip({ send(idea) }, { Text(idea) }) }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Asked before", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                    TextButton({ actions.edit { it.copy(asked = emptyList()) } }) { Text("Clear") }
                }
                state.asked.forEach { question -> ActionRow(question, Icons.Rounded.History, onClick = { send(question) }) }
            }
        }
        OutlinedTextField(
            draft,
            Modifier.fillMaxWidth().padding(8.dp),
            placeholder = { Text("Ask ${helper.label}") },
            shape = MaterialTheme.shapes.extraLarge,
            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
            inputTransformation = InputTransformation.maxLength(2_000),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
            onKeyboardAction = { send(draft.text.toString()) },
            trailingIcon = { IconButton({ send(draft.text.toString()) }, enabled = draft.text.isNotBlank()) { Icon(Icons.AutoMirrored.Rounded.Send, "Ask") } },
        )
    }
}
