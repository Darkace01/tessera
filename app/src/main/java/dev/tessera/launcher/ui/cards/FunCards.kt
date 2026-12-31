package dev.tessera.launcher.ui.cards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.tessera.launcher.data.Motion
import dev.tessera.launcher.games.GameKind
import dev.tessera.launcher.ui.games.DotPicture
import dev.tessera.launcher.ui.motion.LocalMotion
import dev.tessera.launcher.ui.touch.TextButton
import dev.tessera.launcher.ui.touch.clickable
import java.time.Instant
import java.time.ZoneId
import kotlin.random.Random
import kotlinx.coroutines.launch

@Composable
fun ArcadeCard(onPlay: (GameKind) -> Unit) = CardSurface {
    Text("Arcade", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth()) {
        GameKind.entries.forEach { game ->
            Column(
                Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable { onPlay(game) }.padding(vertical = 6.dp, horizontal = 4.dp),
                Arrangement.spacedBy(6.dp),
                Alignment.CenterHorizontally,
            ) {
                DotPicture(game.picture, Modifier.fillMaxWidth(0.8f).aspectRatio(8f / 7f))
                Text(game.title, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2)
            }
        }
    }
}

private const val YEAR_COLUMNS = 31

@Composable
fun YearCard(now: Long) {
    val date = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
    val total = date.lengthOfYear()
    val today = date.dayOfYear
    val colors = MaterialTheme.colorScheme
    val rows = (total + YEAR_COLUMNS - 1) / YEAR_COLUMNS
    val left = total - today
    CardSurface {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${date.year}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Quiet(if (left == 1) "1 day left" else "$left days left")
        }
        Canvas(Modifier.fillMaxWidth().aspectRatio(YEAR_COLUMNS / rows.toFloat()).semantics { contentDescription = "Day $today of $total" }) {
            val cell = size.width / YEAR_COLUMNS
            fun at(day: Int) = Offset((day % YEAR_COLUMNS + 0.5f) * cell, (day / YEAR_COLUMNS + 0.5f) * cell)
            drawPoints((0 until today - 1).map(::at), PointMode.Points, colors.onSurface, cell * 0.6f, StrokeCap.Round)
            drawPoints((today until total).map(::at), PointMode.Points, colors.onSurface.copy(alpha = 0.16f), cell * 0.6f, StrokeCap.Round)
            drawCircle(colors.primary, cell * 0.48f, at(today - 1))
        }
    }
}

private val pips = mapOf(
    1 to listOf(4), 2 to listOf(0, 8), 3 to listOf(0, 4, 8), 4 to listOf(0, 2, 6, 8), 5 to listOf(0, 2, 4, 6, 8), 6 to listOf(0, 2, 3, 5, 6, 8),
)

@Composable
fun DiceCard() {
    var one by rememberSaveable { mutableIntStateOf(5) }
    var two by rememberSaveable { mutableIntStateOf(2) }
    var coin by rememberSaveable { mutableIntStateOf(0) }
    val turn = remember { Animatable(0f) }
    val flip = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val still = LocalMotion.current == Motion.Off
    fun roll() {
        one = Random.nextInt(1, 7)
        two = Random.nextInt(1, 7)
        if (!still) scope.launch {
            turn.snapTo(-300f)
            turn.animateTo(0f, tween(550))
        }
    }
    fun toss() {
        coin = Random.nextInt(2)
        if (!still) scope.launch {
            flip.snapTo(-720f)
            flip.animateTo(0f, tween(650))
        }
    }
    CardSurface {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Dice and coin", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text("${one + two}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            listOf(one, two).forEach { value ->
                Die(value, Modifier.weight(1f).graphicsLayer { rotationZ = turn.value }.clip(RoundedCornerShape(22)).clickable(onClickLabel = "Roll dice", onClick = ::roll))
            }
            Coin(coin == 0, Modifier.weight(1f).graphicsLayer {
                rotationY = flip.value
                cameraDistance = 16 * density
            }.clip(CircleShape).clickable(onClickLabel = "Flip the coin", onClick = ::toss))
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
            TextButton(::roll, Modifier.weight(2f)) { Text("Roll dice") }
            TextButton(::toss, Modifier.weight(1f)) { Text("Flip coin", maxLines = 1) }
        }
    }
}

@Composable
private fun Die(value: Int, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier.aspectRatio(1f).semantics { contentDescription = "$value" }) {
        drawRoundRect(colors.surfaceContainerHighest, cornerRadius = CornerRadius(size.width * 0.22f))
        pips.getValue(value).forEach { spot ->
            drawCircle(colors.onSurface, size.width * 0.085f, Offset(size.width * (0.25f + 0.25f * (spot % 3)), size.height * (0.25f + 0.25f * (spot / 3))))
        }
    }
}

@Composable
private fun Coin(heads: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.aspectRatio(1f).background(colors.primaryContainer).padding(6.dp).border(2.dp, colors.primary, CircleShape), Alignment.Center) {
        Text(if (heads) "Heads" else "Tails", style = MaterialTheme.typography.titleMedium, color = colors.onPrimaryContainer, maxLines = 1)
    }
}
