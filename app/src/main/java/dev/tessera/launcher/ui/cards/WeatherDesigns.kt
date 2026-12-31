package dev.tessera.launcher.ui.cards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.WeatherDesign
import dev.tessera.launcher.data.updateCard
import dev.tessera.launcher.data.weatherGlyph
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.motion.GlyphIcon
import dev.tessera.launcher.ui.touch.FilterChip
import dev.tessera.launcher.ui.touch.TextButton
import dev.tessera.launcher.weather.Forecast
import dev.tessera.launcher.weather.HourForecast
import dev.tessera.launcher.weather.describeWeather
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun MinimalWeather(forecast: Forecast, town: String, night: Boolean, degrees: (Double) -> String) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Text(degrees(forecast.temperature), fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.Light)
        Column(Modifier.weight(1f)) {
            Text(town, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Quiet(forecast.days.firstOrNull()?.let { "${describeWeather(forecast.code)}, ${degrees(it.low)} to ${degrees(it.high)}" } ?: describeWeather(forecast.code))
        }
        GlyphIcon(weatherGlyph(forecast.code, night), 40.dp, MaterialTheme.colorScheme.primary, repeatAfter = 4_000)
    }
}

@Composable
fun WeatherGraph(hours: List<HourForecast>, full: Boolean, degrees: (Double) -> String) {
    if (hours.size < 2) return
    var at by remember(hours.first().time) { mutableIntStateOf(0) }
    val shown = hours[at.coerceIn(hours.indices)]
    val line = MaterialTheme.colorScheme.onSurface
    val mark = MaterialTheme.colorScheme.primary
    val faint = MaterialTheme.colorScheme.outlineVariant
    fun label(hour: HourForecast): String {
        val clock = Instant.ofEpochMilli(hour.time).atZone(ZoneId.systemDefault()).hour
        return if (full) "%02d:00".format(clock) else "${(clock + 11) % 12 + 1} ${if (clock < 12) "am" else "pm"}"
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GlyphIcon(weatherGlyph(shown.code), 22.dp, mark, onAppear = false)
        Text("${degrees(shown.temperature)} at ${label(shown)}", color = mark, fontWeight = FontWeight.Medium)
        Quiet(describeWeather(shown.code))
    }
    fun pick(x: Float, width: Int) {
        at = (x / width * (hours.size - 1)).roundToInt().coerceIn(hours.indices)
    }
    Canvas(
        Modifier.fillMaxWidth().height(96.dp)
            .semantics { contentDescription = "Temperature for the next ${hours.size} hours, from ${degrees(hours.minOf { it.temperature })} to ${degrees(hours.maxOf { it.temperature })}" }
            .pointerInput(hours.size) { detectTapGestures { pick(it.x, size.width) } }
            .pointerInput(hours.size) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    pick(change.position.x, size.width)
                }
            },
    ) {
        val low = hours.minOf { it.temperature }
        val span = (hours.maxOf { it.temperature } - low).coerceAtLeast(4.0)
        val pad = 8.dp.toPx()
        val points = hours.mapIndexed { index, hour ->
            Offset(index * size.width / (hours.size - 1), size.height - pad - ((hour.temperature - low) / span).toFloat() * (size.height - pad * 2))
        }
        val path = Path().apply {
            moveTo(points[0].x, points[0].y)
            points.zipWithNext { a, b ->
                val middle = (a.x + b.x) / 2
                cubicTo(middle, a.y, middle, b.y, b.x, b.y)
            }
        }
        val chosen = points[at.coerceIn(points.indices)]
        drawLine(faint, Offset(chosen.x, 0f), Offset(chosen.x, size.height), 1.dp.toPx())
        drawPath(path, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(mark, 5.dp.toPx(), chosen)
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        val step = (hours.size - 1) / 4
        if (step > 0) (0..4).forEach { Quiet(label(hours[it * step])) }
    }
}

@Composable
fun WeatherSheet(card: Card.Weather, onPlace: () -> Unit, onDismiss: () -> Unit) {
    val actions = LocalActions.current
    ModalBottomSheet(onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, scrimColor = Color.Black.copy(alpha = 0.2f)) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp), Arrangement.spacedBy(8.dp)) {
            Text("Weather design", style = MaterialTheme.typography.titleLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeatherDesign.entries.forEach { design ->
                    FilterChip(card.design == design, { actions.edit { s -> s.updateCard(card.id) { if (it is Card.Weather) it.copy(design = design) else it } } }, { Text(design.title) })
                }
            }
            TextButton({
                onDismiss()
                onPlace()
            }) { Text("Change location or units") }
        }
    }
}
