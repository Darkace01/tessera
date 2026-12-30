package dev.tessera.launcher.ui.cards

import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.tessera.launcher.data.ClockStyle
import dev.tessera.launcher.data.HourFormat
import dev.tessera.launcher.data.Motion
import dev.tessera.launcher.data.Settings
import dev.tessera.launcher.ui.currentLocale
import dev.tessera.launcher.ui.motion.LocalMotion
import dev.tessera.launcher.ui.motion.RollingText
import dev.tessera.launcher.ui.motion.lively
import dev.tessera.launcher.ui.motion.rise
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.PointMode

private val ones = listOf(
    "twelve", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen",
    "fifteen", "sixteen", "seventeen", "eighteen", "nineteen",
)
private val tens = listOf("", "", "twenty", "thirty", "forty", "fifty")

fun timeInWords(hour: Int, minute: Int): String {
    val minutes = when {
        minute == 0 -> "o'clock"
        minute < 10 -> "oh ${ones[minute]}"
        minute < 20 -> ones[minute]
        minute % 10 == 0 -> tens[minute / 10]
        else -> "${tens[minute / 10]} ${ones[minute % 10]}"
    }
    return "${ones[hour % 12]} $minutes"
}

private val dotFont = listOf(
    ".###.#...##...##...##...##...#.###.", "..#...##....#....#....#....#...###.", ".###.#...#....#...#...#...#...#####", ".###.#...#....#..##.....##...#.###.",
    "...#...##..#.#.#..#.#####...#....#.", "######....####.....#....##...#.###.", ".###.#....#....####.#...##...#.###.", "#####....#...#...#...#....#....#...",
    ".###.#...##...#.###.#...##...#.###.", ".###.#...##...#.####....#....#.###.",
).map { it.chunked(5) }

fun dotLines(text: String): List<String> = (0 until 7).map { row ->
    text.map { if (it == ':') (if (row == 2 || row == 4) "#" else ".") else dotFont[it - '0'][row] }.joinToString(".")
}

@Composable
fun uses24Hours(settings: Settings): Boolean = when (settings.hours) {
    HourFormat.System -> DateFormat.is24HourFormat(LocalContext.current)
    HourFormat.Twelve -> false
    HourFormat.TwentyFour -> true
}

@Composable
private fun rememberTime(seconds: Boolean): LocalTime {
    val minute = rememberMinute()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var visible by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        visible = true
        onPauseOrDispose { visible = false }
    }
    LaunchedEffect(seconds, visible) {
        while (seconds && visible) {
            now = System.currentTimeMillis()
            delay(1_000 - now % 1_000)
        }
    }
    return Instant.ofEpochMilli(if (seconds) maxOf(now, minute) else minute).atZone(ZoneId.systemDefault()).toLocalTime()
}

@Composable
fun ClockFace(settings: Settings, small: Boolean, modifier: Modifier = Modifier) {
    val time = rememberTime(settings.showSeconds)
    val full = uses24Hours(settings)
    val locale = currentLocale()
    val spoken = remember(time.hour, time.minute, full, locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, if (full) "Hm" else "hm"), locale).format(time)
    }
    val ink = MaterialTheme.colorScheme.onBackground
    val accent = MaterialTheme.colorScheme.primary
    val fits = settings.clockStyle == ClockStyle.Digital || settings.clockStyle == ClockStyle.Bold || settings.clockStyle == ClockStyle.Flip || settings.clockStyle == ClockStyle.Dots
    Box(modifier.then(if (fits) Modifier.shrinkToFit() else Modifier).clearAndSetSemantics { contentDescription = spoken }) {
        when (settings.clockStyle) {
            ClockStyle.Digital, ClockStyle.Bold -> {
                val text = remember(time, full, settings.showSeconds, locale) {
                    val skeleton = (if (full) "Hm" else "hm") + if (settings.showSeconds) "s" else ""
                    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(time)
                }
                val size = if (settings.showSeconds) (if (small) 30 else 46) else if (small) 40 else 64
                RollingText(
                    text,
                    MaterialTheme.typography.displayLarge.copy(
                        fontSize = size.sp,
                        lineHeight = (size * 1.1f).sp,
                        fontWeight = if (settings.clockStyle == ClockStyle.Bold) FontWeight.Bold else FontWeight.Light,
                    ),
                    ink,
                )
            }
            ClockStyle.Flip -> Row(horizontalArrangement = Arrangement.spacedBy(if (small) 4.dp else 8.dp), verticalAlignment = Alignment.Bottom) {
                val hour = if (full) time.hour else (time.hour + 11) % 12 + 1
                FlipCard("%02d".format(hour), small)
                FlipCard("%02d".format(time.minute), small)
                if (settings.showSeconds) FlipCard("%02d".format(time.second), small)
                if (!full) Text(if (time.hour < 12) "AM" else "PM", color = ink, style = MaterialTheme.typography.labelMedium)
            }
            ClockStyle.Dots -> {
                val hour = if (full) time.hour else (time.hour + 11) % 12 + 1
                val text = (if (full) "%02d:%02d" else "%d:%02d").format(hour, time.minute) + if (settings.showSeconds) ":%02d".format(time.second) else ""
                val lines = remember(text) { dotLines(text) }
                val cell = if (small) 4.5.dp else 9.dp
                Canvas(Modifier.size(cell * lines[0].length, cell * lines.size)) {
                    val step = cell.toPx()
                    val spots = lines.flatMapIndexed { y, line -> line.mapIndexed { x, mark -> (mark == '#') to Offset((x + 0.5f) * step, (y + 0.5f) * step) } }
                    val (lit, dark) = spots.partition { it.first }
                    drawPoints(dark.map { it.second }, PointMode.Points, ink.copy(alpha = 0.1f), step * 0.78f, StrokeCap.Round)
                    drawPoints(lit.map { it.second }, PointMode.Points, accent, step * 0.78f, StrokeCap.Round)
                }
            }
            ClockStyle.Words -> Text(
                timeInWords(time.hour, time.minute),
                if (small) Modifier.widthIn(max = 150.dp) else Modifier,
                fontSize = if (small) 20.sp else 38.sp,
                lineHeight = if (small) 24.sp else 44.sp,
                fontWeight = FontWeight.Light,
                color = ink,
            )
            ClockStyle.Binary -> Column(verticalArrangement = Arrangement.spacedBy(if (small) 5.dp else 10.dp)) {
                listOfNotNull(time.hour, time.minute, time.second.takeIf { settings.showSeconds }).forEach { value ->
                    Row(horizontalArrangement = Arrangement.spacedBy(if (small) 5.dp else 10.dp)) {
                        (5 downTo 0).forEach { bit ->
                            val fill by animateColorAsState(if (value shr bit and 1 == 1) accent else ink.copy(alpha = 0.18f), label = "bit")
                            Box(Modifier.size(if (small) 10.dp else 22.dp).background(fill, CircleShape))
                        }
                    }
                }
            }
            ClockStyle.Progress -> {
                val done = time.toSecondOfDay() / 86_400f
                val filled by rise(done)
                Column(if (small) Modifier.width(120.dp) else Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
                        Text(spoken, fontSize = if (small) 20.sp else 38.sp, lineHeight = if (small) 24.sp else 42.sp, fontWeight = FontWeight.Light, color = ink, maxLines = 1)
                        Text("${(done * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    LinearProgressIndicator({ filled }, Modifier.fillMaxWidth().height(if (small) 6.dp else 10.dp), drawStopIndicator = {})
                }
            }
            ClockStyle.Analogue -> { val turned = animateFloatAsState(time.toSecondOfDay().toFloat(), lively(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "hands")
            Canvas(Modifier.size(if (small) 64.dp else 168.dp)) {
                val seconds = turned.value
                val radius = min(size.width, size.height) / 2
                val thin = radius * 0.03f
                fun hand(turn: Float, length: Float, width: Float, color: Color) {
                    val angle = turn * 2 * PI.toFloat() - PI.toFloat() / 2
                    drawLine(color, center, center + Offset(cos(angle), sin(angle)) * (radius * length), width, StrokeCap.Round)
                }
                drawCircle(ink.copy(alpha = 0.3f), radius - thin, style = Stroke(thin))
                repeat(12) { index ->
                    val angle = index / 12f * 2 * PI.toFloat()
                    val direction = Offset(cos(angle), sin(angle))
                    drawLine(ink.copy(alpha = 0.6f), center + direction * (radius * 0.82f), center + direction * (radius * 0.9f), thin, StrokeCap.Round)
                }
                hand(seconds / 43_200f, 0.5f, thin * 2.4f, ink)
                hand(seconds % 3_600 / 3_600f, 0.74f, thin * 1.8f, ink)
                if (settings.showSeconds) hand(seconds % 60 / 60f, 0.78f, thin, accent)
                drawCircle(accent, thin * 2)
            } }
        }
    }
}

private fun Modifier.shrinkToFit() = layout { measurable, constraints ->
    val item = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
    val scale = if (constraints.hasBoundedWidth && item.width > constraints.maxWidth) constraints.maxWidth.toFloat() / item.width else 1f
    layout((item.width * scale).toInt(), (item.height * scale).toInt()) {
        item.placeWithLayer(0, 0) {
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = scale
            scaleY = scale
        }
    }
}

@Composable
private fun FlipCard(value: String, small: Boolean) {
    var text by remember { mutableStateOf(value) }
    val turn = remember { Animatable(0f) }
    val still = LocalMotion.current == Motion.Off
    val settle = lively<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)
    LaunchedEffect(value) {
        if (text != value && !still) {
            turn.animateTo(-90f, tween(130))
            turn.snapTo(90f)
        }
        text = value
        turn.animateTo(0f, settle)
    }
    Box(
        Modifier.graphicsLayer {
            rotationX = turn.value
            cameraDistance = 14 * density
        }.background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(if (small) 8.dp else 14.dp)).padding(horizontal = if (small) 7.dp else 14.dp, vertical = if (small) 3.dp else 8.dp),
        Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.displayLarge.copy(fontSize = if (small) 32.sp else 60.sp, lineHeight = if (small) 36.sp else 66.sp), color = MaterialTheme.colorScheme.onSurface)
        Box(Modifier.matchParentSize(), Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(if (small) 1.dp else 2.dp).background(MaterialTheme.colorScheme.background))
        }
    }
}
