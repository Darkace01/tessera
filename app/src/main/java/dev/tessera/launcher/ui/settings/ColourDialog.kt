package dev.tessera.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.tessera.launcher.ui.theme.inkOn
import dev.tessera.launcher.ui.touch.TextButton
import dev.tessera.launcher.ui.touch.notches

fun parseHex(text: String): Int? {
    val digits = text.trim().removePrefix("#")
    if (digits.length != 6 || digits.any { it.digitToIntOrNull(16) == null }) return null
    return digits.toInt(16) or 0xFF000000.toInt()
}

fun hexOf(color: Int) = "%06X".format(color and 0xFFFFFF)

@Composable
fun ColourDialog(title: String, initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) } }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var depth by remember { mutableFloatStateOf(start[1]) }
    var light by remember { mutableFloatStateOf(start[2]) }
    val field = rememberTextFieldState(hexOf(initial))
    val typed = parseHex(field.text.toString())
    val shown = typed ?: Color.hsv(hue, depth, light).toArgb()
    LaunchedEffect(typed) {
        if (typed == null || typed == Color.hsv(hue, depth, light).toArgb()) return@LaunchedEffect
        val parts = FloatArray(3).also { android.graphics.Color.colorToHSV(typed, it) }
        hue = parts[0]
        depth = parts[1]
        light = parts[2]
    }
    fun slide(change: () -> Unit) {
        change()
        field.setTextAndPlaceCursorAtEnd(hexOf(Color.hsv(hue, depth, light).toArgb()))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().height(64.dp).background(Color(shown), MaterialTheme.shapes.medium), Alignment.Center) {
                    Text("Sample", color = inkOn(Color(shown)), style = MaterialTheme.typography.titleMedium)
                }
                Gradient("Colour", hue, 360f, (0..6).map { Color.hsv(it * 60f % 360f, 1f, 1f) }, Color.hsv(hue, 1f, 1f)) { slide { hue = it.coerceAtMost(359.9f) } }
                Gradient("Strength", depth, 1f, listOf(Color.hsv(hue, 0f, light.coerceAtLeast(0.3f)), Color.hsv(hue, 1f, light.coerceAtLeast(0.3f))), Color(shown)) { slide { depth = it } }
                Gradient("Brightness", light, 1f, listOf(Color.Black, Color.hsv(hue, depth, 1f)), Color(shown)) { slide { light = it } }
                OutlinedTextField(
                    field,
                    Modifier.fillMaxWidth(),
                    label = { Text("Colour code") },
                    prefix = { Text("#") },
                    isError = typed == null,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    inputTransformation = InputTransformation.maxLength(7),
                )
            }
        },
        confirmButton = {
            TextButton({
                onPick(shown)
                onDismiss()
            }, enabled = typed != null) { Text("Use colour") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Gradient(label: String, value: Float, most: Float, colors: List<Color>, thumb: Color, onChange: (Float) -> Unit) {
    val feel = notches(value, 0f..most)
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Slider(
            value,
            { next ->
                feel(next)
                onChange(next)
            },
            Modifier.semantics { contentDescription = label },
            valueRange = 0f..most,
            thumb = { Box(Modifier.size(26.dp).background(thumb, CircleShape).border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)) },
            track = { Box(Modifier.fillMaxWidth().height(14.dp).background(Brush.horizontalGradient(colors), CircleShape)) },
        )
    }
}
