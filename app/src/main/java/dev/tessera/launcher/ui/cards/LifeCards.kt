package dev.tessera.launcher.ui.cards

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.Glyph
import dev.tessera.launcher.data.Habit
import dev.tessera.launcher.data.Motion
import dev.tessera.launcher.data.streak
import dev.tessera.launcher.data.toggle
import dev.tessera.launcher.data.updateCard
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.currentLocale
import dev.tessera.launcher.ui.motion.GlyphIcon
import dev.tessera.launcher.ui.motion.LocalMotion
import dev.tessera.launcher.ui.motion.LocalPaneActive
import dev.tessera.launcher.ui.motion.Pop
import dev.tessera.launcher.ui.motion.Swap
import dev.tessera.launcher.ui.motion.rise
import dev.tessera.launcher.usage.formatDuration
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.UUID
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun HabitsCard(card: Card.Habits, now: Long) {
    val actions = LocalActions.current
    val haptics = LocalHapticFeedback.current
    val locale = currentLocale()
    val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    val draft = key(card.id) { rememberTextFieldState() }
    var editing by rememberSaveable(card.id) { mutableStateOf(false) }
    fun edit(change: (List<Habit>) -> List<Habit>) =
        actions.edit { s -> s.updateCard(card.id) { if (it is Card.Habits) it.copy(items = change(it.items)) else it } }
    CardSurface {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Habits", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (card.items.isNotEmpty()) TextButton({ editing = !editing }) { Text(if (editing) "Finish" else "Edit habits") }
        }
        card.items.forEach { habit ->
            key(habit.id) {
                Column(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                        Text(habit.name, Modifier.weight(1f))
                        val streak = habit.streak(today)
                        Swap(streak) { days -> Text(if (days == 1) "1 day" else "$days days", color = if (days > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium) }
                        if (editing) IconButton({ edit { items -> items.filterNot { it.id == habit.id } } }) { Icon(Icons.Rounded.Close, "Remove ${habit.name}", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        (6L downTo 0L).forEach { ago ->
                            val day = today - ago
                            val date = LocalDate.ofEpochDay(day)
                            val done = day in habit.days
                            val fill by animateColorAsState(if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest, label = "habit")
                            Column(
                                Modifier.weight(1f).clip(MaterialTheme.shapes.small).toggleable(done, role = Role.Checkbox) {
                                    haptics.performHapticFeedback(if (it) HapticFeedbackType.Confirm else HapticFeedbackType.SegmentTick)
                                    edit { items -> items.map { item -> if (item.id == habit.id) item.toggle(day) else item } }
                                }.semantics(mergeDescendants = true) { contentDescription = "${habit.name}, ${date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)}" }.height(52.dp),
                                Arrangement.Center,
                                Alignment.CenterHorizontally,
                            ) {
                                Box(Modifier.size(28.dp).background(fill, CircleShape), Alignment.Center) {
                                    Pop(done) { Icon(Icons.Rounded.Check, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimary) }
                                }
                                Text(
                                    date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale), fontSize = 11.sp, lineHeight = 14.sp,
                                    color = if (ago == 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
        PlainField(draft, "Add a habit", 60, onDone = {
            val name = draft.text.toString().trim()
            if (name.isNotEmpty()) edit { it + Habit(UUID.randomUUID().toString(), name) }
            draft.clearText()
        })
    }
}

private enum class Breath(val title: String, val seconds: Int, val scale: Float) {
    In("Breathe in", 4, 1f), Hold("Hold", 4, 1f), Out("Breathe out", 6, 0.45f)
}

private const val BREATHS = 5

@Composable
fun BreatheCard() {
    val haptics = LocalHapticFeedback.current
    var running by remember { mutableStateOf(false) }
    var step by remember { mutableStateOf<Breath?>(null) }
    val size = remember { Animatable(0.45f) }
    LaunchedEffect(running) {
        if (!running) {
            step = null
            size.animateTo(0.45f, tween(500))
            return@LaunchedEffect
        }
        repeat(BREATHS) {
            Breath.entries.forEach { breath ->
                step = breath
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                val started = System.currentTimeMillis()
                size.animateTo(breath.scale, tween(breath.seconds * 1_000))
                delay(breath.seconds * 1_000 - (System.currentTimeMillis() - started))
            }
        }
        running = false
    }
    val accent = MaterialTheme.colorScheme.primary
    CardSurface {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Breathe", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton({ running = !running }) { Text(if (running) "Stop" else "Start") }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {
            Canvas(Modifier.size(104.dp)) {
                repeat(3) { ring -> drawCircle(accent.copy(alpha = 0.18f + ring * 0.14f), this.size.minDimension / 2 * size.value * (1 - ring * 0.24f)) }
            }
            Swap(step) { current -> Text(current?.title ?: "A little over a minute", fontSize = if (current == null) 16.sp else 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Light) }
        }
    }
}

private class Power(val level: Int, val charging: Boolean, val celsius: Float, val full: Long)

@Composable
private fun rememberPower(): Power? {
    val context = LocalContext.current
    var power by remember { mutableStateOf<Power?>(null) }
    DisposableEffect(context) {
        val manager = context.getSystemService(BatteryManager::class.java)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val charging = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                power = Power(
                    intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1),
                    charging,
                    intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f,
                    if (charging && Build.VERSION.SDK_INT >= 28) manager.computeChargeTimeRemaining() else -1,
                )
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return power
}

@Composable
fun BatteryCard(fahrenheit: Boolean) {
    val actions = LocalActions.current
    val power = rememberPower() ?: return
    val level by rise(power.level / 100f)
    val low = power.level <= 15 && !power.charging
    val fill by animateColorAsState(if (low) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, label = "battery")
    val moving = power.charging && power.level < 100 && LocalPaneActive.current && LocalMotion.current == Motion.Lively
    CardSurface(onClick = { actions.open(Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Battery", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Pop(power.charging) { GlyphIcon(Glyph.Bolt, 22.dp, fill, repeatAfter = 2_500) }
        }
        Box(Modifier.fillMaxWidth().height(56.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
            val phase = if (moving) rememberInfiniteTransition(label = "wave").animateFloat(0f, 1f, infiniteRepeatable(tween(2_600, easing = LinearEasing), RepeatMode.Restart), "wave") else null
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 0.55f }) {
                val edge = size.width * level
                val wave = Path().apply {
                    moveTo(0f, 0f)
                    (0..14).forEach { i ->
                        val y = size.height * i / 14
                        val sway = phase?.let { sin((i / 14f + it.value) * 2 * PI).toFloat() * 5.dp.toPx() } ?: 0f
                        lineTo(edge + sway, y)
                    }
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(wave, fill)
            }
            Text("${power.level}%", Modifier.align(Alignment.Center), fontSize = 26.sp, lineHeight = 30.sp, color = MaterialTheme.colorScheme.onSurface)
        }
        val heat = if (fahrenheit) "${(power.celsius * 9 / 5 + 32).toInt()}°F" else "${power.celsius.toInt()}°C"
        val state = when {
            power.charging && power.level == 100 -> "Fully charged"
            power.charging && power.full > 60_000 -> "Full in ${formatDuration(power.full)}"
            power.charging -> "Charging"
            else -> "On battery"
        }
        Quiet("$state, $heat")
    }
}
