package dev.tessera.launcher.ui.cards

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.updateCard
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.settings.FullPane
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

@Composable
fun NoteScreen(card: Card.Note, onBack: () -> Unit) {
    val field = rememberNote(card)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    FullPane("Note", onBack) {
        BasicTextField(
            field,
            Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 8.dp).focusRequester(focus).semantics { contentDescription = "Note text" },
            inputTransformation = InputTransformation.maxLength(NOTE_LIMIT),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
    }
}
