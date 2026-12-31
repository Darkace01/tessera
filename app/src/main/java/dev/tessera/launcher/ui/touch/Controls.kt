package dev.tessera.launcher.ui.touch

import androidx.compose.foundation.Indication
import androidx.compose.foundation.clickable as plainClickable
import androidx.compose.foundation.combinedClickable as plainCombinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.selection.selectable as plainSelectable
import androidx.compose.foundation.selection.toggleable as plainToggleable
import androidx.compose.material3.SegmentedButton as plainSegmentedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import kotlin.math.roundToInt

@Composable
private fun felt(touch: Touch = Touch.Tap, action: () -> Unit): () -> Unit {
    val haptics = LocalTouch.current
    return {
        haptics?.play(touch)
        action()
    }
}

@Composable
private fun switched(action: (Boolean) -> Unit): (Boolean) -> Unit {
    val haptics = LocalTouch.current
    return { on ->
        haptics?.play(if (on) Touch.Confirm else Touch.Tap)
        action(on)
    }
}

@Composable
fun Modifier.clickable(enabled: Boolean = true, onClickLabel: String? = null, role: Role? = null, onClick: () -> Unit): Modifier =
    plainClickable(enabled, onClickLabel, role, onClick = felt(action = onClick))

@Composable
fun Modifier.clickable(
    interactionSource: MutableInteractionSource?,
    indication: Indication?,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier = plainClickable(interactionSource, indication, enabled, onClickLabel, role, felt(action = onClick))

@Composable
fun Modifier.combinedClickable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = plainCombinedClickable(enabled, onClickLabel, role, onLongClickLabel, onLongClick, onClick = felt(action = onClick))

@Composable
fun Modifier.combinedClickable(
    interactionSource: MutableInteractionSource?,
    indication: Indication?,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = plainCombinedClickable(interactionSource, indication, enabled, onClickLabel, role, onLongClickLabel, onLongClick, onClick = felt(action = onClick))

@Composable
fun Modifier.selectable(selected: Boolean, enabled: Boolean = true, role: Role? = null, onClick: () -> Unit): Modifier =
    plainSelectable(selected, enabled, role, onClick = felt(action = onClick))

@Composable
fun Modifier.toggleable(value: Boolean, enabled: Boolean = true, role: Role? = null, onValueChange: (Boolean) -> Unit): Modifier =
    plainToggleable(value, enabled, role, onValueChange = switched(onValueChange))

@Composable
fun FilledIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) =
    androidx.compose.material3.FilledIconButton(felt(action = onClick), modifier, enabled, content = content)

@Composable
fun FilledTonalIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) =
    androidx.compose.material3.FilledTonalIconButton(felt(action = onClick), modifier, enabled, content = content)

@Composable
fun SingleChoiceSegmentedButtonRowScope.SegmentedButton(selected: Boolean, onClick: () -> Unit, shape: Shape, label: @Composable () -> Unit) =
    plainSegmentedButton(selected, felt(action = onClick), shape, label = label)

@Composable
fun IconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) =
    androidx.compose.material3.IconButton(felt(action = onClick), modifier, enabled, content = content)

@Composable
fun Button(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    androidx.compose.material3.Button(felt(action = onClick), modifier, enabled, content = content)

@Composable
fun TextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    androidx.compose.material3.TextButton(felt(action = onClick), modifier, enabled, content = content)

@Composable
fun FilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) = androidx.compose.material3.FilterChip(selected, felt(action = onClick), label, modifier, enabled, leadingIcon)

@Composable
fun DropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) = androidx.compose.material3.DropdownMenuItem(text, felt(action = onClick), modifier, leadingIcon, trailingIcon, enabled)

@Composable
fun Switch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    androidx.compose.material3.Switch(checked, switched(onCheckedChange), modifier, enabled = enabled)

@Composable
fun Checkbox(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) =
    androidx.compose.material3.Checkbox(checked, onCheckedChange?.let { switched(it) }, modifier, enabled)

fun notch(value: Float, range: ClosedFloatingPointRange<Float>, steps: Int): Int {
    val notches = if (steps > 0) steps + 1 else 20
    return ((value - range.start) / (range.endInclusive - range.start) * notches).roundToInt()
}

@Composable
fun notches(value: Float, range: ClosedFloatingPointRange<Float>, steps: Int = 0, onNotch: ((Float) -> Unit)? = null): (Float) -> Unit {
    val haptics = LocalTouch.current
    var last by remember { mutableIntStateOf(notch(value, range, steps)) }
    return { next ->
        val at = notch(next, range, steps)
        if (at != last) {
            last = at
            if (onNotch != null) onNotch(next) else haptics?.play(Touch.Step)
        }
    }
}

@Composable
fun Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    onNotch: ((Float) -> Unit)? = null,
) {
    val feel = notches(value, valueRange, steps, onNotch)
    androidx.compose.material3.Slider(
        value,
        { next ->
            feel(next)
            onValueChange(next)
        },
        modifier,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
    )
}
