package dev.tessera.launcher.ui.cards

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.TaskItem
import dev.tessera.launcher.data.updateCard
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.Actions
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.motion.glide
import dev.tessera.launcher.ui.settings.FullPane
import java.util.UUID
import kotlinx.coroutines.delay

const val NOTE_LIMIT = 20_000

class NoteFields {
    private val fields = HashMap<String, TextFieldState>()

    fun of(card: Card.Note) = fields.getOrPut(card.id) { TextFieldState(card.text) }

    fun replaceWith(state: LauncherState) = state.cards.filterIsInstance<Card.Note>().forEach { note -> fields[note.id]?.setTextAndPlaceCursorAtEnd(note.text) }
}

@Composable
fun rememberNote(card: Card.Note): TextFieldState {
    val actions = LocalActions.current
    val notes = LocalContext.current.graph.notes
    val field = remember(card.id) { notes.of(card) }
    val text = field.text.toString()
    fun save(value: String) = actions.edit { s -> s.updateCard(card.id) { if (it is Card.Note) it.copy(text = value) else it } }
    LaunchedEffect(text) {
        if (text != card.text) {
            delay(250)
            save(text)
        }
    }
    LifecycleResumeEffect(card.id) { onPauseOrDispose { save(field.text.toString()) } }
    return field
}

fun Actions.editNote(id: String, change: (List<TaskItem>) -> List<TaskItem>) =
    edit { s -> s.updateCard(id) { if (it is Card.Note) it.copy(items = change(it.items)) else it } }

@Composable
fun Checklist(id: String, items: List<TaskItem>, placeholder: String, onChange: ((List<TaskItem>) -> List<TaskItem>) -> Unit) {
    val draft = key(id) { rememberTextFieldState() }
    Column {
        items.forEach { item ->
            key(item.id) {
                Row(
                    Modifier.fillMaxWidth().glide().clip(MaterialTheme.shapes.small).toggleable(item.done, role = Role.Checkbox) { done ->
                        onChange { rows -> rows.map { if (it.id == item.id) it.copy(done = done) else it } }
                    }.heightIn(min = 48.dp),
                    Arrangement.spacedBy(12.dp),
                    Alignment.CenterVertically,
                ) {
                    val ink by animateColorAsState(if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface, label = "task")
                    Checkbox(item.done, null)
                    Text(item.text, Modifier.weight(1f), color = ink, textDecoration = if (item.done) TextDecoration.LineThrough else null)
                }
            }
        }
        PlainField(draft, placeholder, 200, onDone = {
            val text = draft.text.toString().trim()
            if (text.isNotEmpty()) onChange { it + TaskItem(UUID.randomUUID().toString(), text) }
            draft.clearText()
        })
    }
}

@Composable
fun NoteScreen(card: Card.Note, onBack: () -> Unit) {
    val actions = LocalActions.current
    val field = rememberNote(card)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (card.items.isEmpty()) focus.requestFocus() }
    FullPane("Note", onBack, buttons = {
        if (card.items.any { it.done }) TextButton({ actions.editNote(card.id) { items -> items.filterNot { it.done } } }) { Text("Clear done") }
    }) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 8.dp), Arrangement.spacedBy(20.dp)) {
            BasicTextField(
                field,
                Modifier.fillMaxWidth().heightIn(min = 160.dp).focusRequester(focus).semantics { contentDescription = "Note text" },
                inputTransformation = InputTransformation.maxLength(NOTE_LIMIT),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
            Text("To-do", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Checklist(card.id, card.items, "Add a to-do") { change -> actions.editNote(card.id, change) }
        }
    }
}
