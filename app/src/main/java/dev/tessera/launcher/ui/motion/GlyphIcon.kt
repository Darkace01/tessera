package dev.tessera.launcher.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import dev.tessera.launcher.data.Glyph
import dev.tessera.launcher.data.Motion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val PLAY_MILLIS = 1_150

@Composable
fun GlyphIcon(glyph: Glyph, size: Dp, tint: Color, modifier: Modifier = Modifier, trigger: Any? = null, wait: Int = 0, onAppear: Boolean = true, repeatAfter: Int = 0) {
    val motion = LocalMotion.current
    val active = LocalPaneActive.current
    val progress = remember { Animatable(0f) }
    val memory = remember { TriggerMemory() }
    LaunchedEffect(glyph, trigger, motion, active, repeatAfter) {
        val first = memory.trigger === TriggerMemory.Unset
        val changed = !first && (memory.trigger != trigger || memory.glyph != glyph)
        memory.trigger = trigger
        memory.glyph = glyph
        progress.snapTo(0f)
        if (motion == Motion.Off || !active) return@LaunchedEffect
        val looping = repeatAfter > 0 && motion == Motion.Lively
        if (!changed && !(onAppear && motion == Motion.Lively)) {
            if (!looping) return@LaunchedEffect
            delay(repeatAfter + Random.nextLong(repeatAfter.toLong()))
        }
        if (!changed) delay(wait.toLong())
        do {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(PLAY_MILLIS, easing = LinearEasing))
            if (looping) delay(repeatAfter + Random.nextLong(repeatAfter.toLong()))
        } while (looping)
    }
    Canvas(modifier.size(size)) { drawGlyph(glyph, tint, progress.value) }
}

private class TriggerMemory {
    var trigger: Any? = Unset
    var glyph: Glyph? = null

    companion object {
        val Unset = Any()
    }
}

fun DrawScope.drawGlyph(glyph: Glyph, ink: Color, progress: Float) {
    val unit = size.minDimension / 24f
    scale(unit, unit, Offset.Zero) { Pen(this, ink, if (progress >= 1f) 0f else progress).draw(glyph) }
}

private class Pen(val on: DrawScope, val ink: Color, val p: Float) {
    val stroke = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val bump = sin(PI * p).toFloat()
    val fade = 1 - p

    fun swing(times: Int) = sin(2 * PI * times * p).toFloat() * fade
    fun hop(index: Int, of: Int): Float {
        val spread = 0.25f
        val local = (p * (1 + spread * (of - 1)) - spread * index).coerceIn(0f, 1f)
        return sin(PI * local).toFloat()
    }

    fun ease(x: Float) = x * x * (3 - 2 * x)
    fun redraw() = if (p < 0.3f) 1 - ease(p / 0.3f) else ease((p - 0.3f) / 0.7f)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, alpha: Float = 1f) = on.drawLine(ink, Offset(x1, y1), Offset(x2, y2), 1.8f, StrokeCap.Round, alpha = alpha.coerceIn(0f, 1f))
    fun dot(x: Float, y: Float, r: Float, alpha: Float = 1f) = on.drawCircle(ink, r, Offset(x, y), alpha.coerceIn(0f, 1f))
    fun ring(x: Float, y: Float, r: Float) = on.drawCircle(ink, r, Offset(x, y), style = stroke)
    fun box(x: Float, y: Float, w: Float, h: Float, r: Float = 1.5f) = on.drawRoundRect(ink, Offset(x, y), Size(w, h), CornerRadius(r), stroke)
    fun fill(x: Float, y: Float, w: Float, h: Float, r: Float = 0.9f) = on.drawRoundRect(ink, Offset(x, y), Size(w, h), CornerRadius(r))
    fun path(build: Path.() -> Unit) = on.drawPath(Path().apply(build), ink, style = stroke)
    fun arc(x: Float, y: Float, rx: Float, ry: Float, start: Float, sweep: Float) =
        on.drawArc(ink, start, sweep, false, Offset(x - rx, y - ry), Size(rx * 2, ry * 2), style = stroke)

    fun traced(amount: Float, build: Path.() -> Unit) {
        val whole = Path().apply(build)
        if (amount >= 1f) return on.drawPath(whole, ink, style = stroke)
        val measure = PathMeasure().apply { setPath(whole, false) }
        val part = Path()
        measure.getSegment(0f, measure.length * amount, part)
        on.drawPath(part, ink, style = stroke)
    }

    fun turn(degrees: Float, x: Float = 12f, y: Float = 12f, block: Pen.() -> Unit) = on.rotate(degrees, Offset(x, y)) { Pen(this, ink, p).block() }
    fun move(x: Float, y: Float, block: Pen.() -> Unit) = on.translate(x, y) { Pen(this, ink, p).block() }
    fun grow(x: Float, y: Float = x, cx: Float = 12f, cy: Float = 12f, block: Pen.() -> Unit) = on.scale(x, y, Offset(cx, cy)) { Pen(this, ink, p).block() }
    fun clip(left: Float, top: Float, right: Float, bottom: Float, block: Pen.() -> Unit) = on.clipRect(left, top, right, bottom) { Pen(this, ink, p).block() }

    fun cloud(y: Float) = path {
        moveTo(7f, 17f + y)
        cubicTo(2f, 17f + y, 2f, 10.5f + y, 6.6f, 10.5f + y)
        cubicTo(7.5f, 4.5f + y, 16f, 4.5f + y, 17f, 10f + y)
        cubicTo(22f, 10f + y, 22f, 17f + y, 17.5f, 17f + y)
        close()
    }

    fun draw(glyph: Glyph) { when (glyph) {
        Glyph.Chat -> grow(1 + 0.06f * bump) {
            path {
                moveTo(6f, 4f)
                lineTo(18f, 4f)
                quadraticTo(21f, 4f, 21f, 7f)
                lineTo(21f, 13f)
                quadraticTo(21f, 16f, 18f, 16f)
                lineTo(12f, 16f)
                lineTo(7.5f, 20f)
                lineTo(7.5f, 16f)
                lineTo(6f, 16f)
                quadraticTo(3f, 16f, 3f, 13f)
                lineTo(3f, 7f)
                quadraticTo(3f, 4f, 6f, 4f)
            }
            repeat(3) { dot(8f + it * 4, 10f - 2.4f * hop(it, 3), 1.25f) }
        }
        Glyph.Briefcase -> turn(swing(2) * 9, 12f, 7f) {
            box(3f, 8f, 18f, 12f, 2f)
            path {
                moveTo(9f, 8f)
                lineTo(9f, 5.2f - bump)
                lineTo(15f, 5.2f - bump)
                lineTo(15f, 8f)
            }
            line(3.4f, 13f, 10f, 13f)
            line(14f, 13f, 20.6f, 13f)
            fill(10.6f, 11.6f, 2.8f, 3f, 0.6f)
        }
        Glyph.Palette -> turn(swing(1) * 14) {
            path {
                moveTo(12f, 3f)
                cubicTo(6.5f, 3f, 3f, 7f, 3f, 12f)
                cubicTo(3f, 17f, 7f, 21f, 12f, 21f)
                cubicTo(14.5f, 21f, 13.4f, 18.6f, 13f, 17.6f)
                cubicTo(12.6f, 16f, 14f, 15f, 15.5f, 15f)
                lineTo(18f, 15f)
                cubicTo(20f, 15f, 21f, 13.6f, 21f, 11.5f)
                cubicTo(21f, 6.5f, 17f, 3f, 12f, 3f)
            }
            listOf(Offset(7.2f, 12.4f), Offset(9f, 7.8f), Offset(13.6f, 7f), Offset(17f, 10.4f)).forEachIndexed { i, at -> dot(at.x, at.y, 1.25f + 0.8f * hop(i, 4)) }
        }
        Glyph.Play -> {
            arc(12f, 12f, 9f, 9f, -90f, 360f * redraw())
            grow(1 + 0.28f * bump) {
                path {
                    moveTo(10f, 8.4f)
                    lineTo(16f, 12f)
                    lineTo(10f, 15.6f)
                    close()
                }
            }
        }
        Glyph.Music -> listOf(5f, 11f, 16f, 8f, 12f).forEachIndexed { i, base ->
            val height = (base + 5f * sin(2 * PI * 2 * p + i * 1.7).toFloat() * bump).coerceIn(3f, 18f)
            val x = 4f + i * 4
            line(x, 12 - height / 2, x, 12 + height / 2)
        }
        Glyph.Coins -> grow(abs(cos(2 * PI * p)).toFloat().coerceAtLeast(0.08f), 1f) {
            ring(12f, 12f, 9f)
            path {
                moveTo(15f, 9f)
                cubicTo(14f, 7f, 9f, 7.2f, 9f, 9.7f)
                cubicTo(9f, 12.4f, 15f, 11.4f, 15f, 14.3f)
                cubicTo(15f, 17f, 10f, 17f, 9f, 15f)
            }
            line(12f, 5.8f, 12f, 7.4f)
            line(12f, 16.6f, 12f, 18.2f)
        }
        Glyph.Bag -> turn(swing(2) * 13, 12f, 3f) {
            path {
                moveTo(5f, 8f)
                lineTo(19f, 8f)
                lineTo(20f, 20.5f)
                lineTo(4f, 20.5f)
                close()
            }
            path {
                moveTo(8.5f, 11f)
                lineTo(8.5f, 7f)
                cubicTo(8.5f, 2.2f, 15.5f, 2.2f, 15.5f, 7f)
                lineTo(15.5f, 11f)
            }
        }
        Glyph.Plane -> clip(0f, 0f, 24f, 24f) {
            val out = p < 0.5f
            val along = if (out) (p * 2) * (p * 2) * 24 else -(1 - ease((p - 0.5f) * 2)) * 24
            move(along, -along) {
                path {
                    moveTo(21f, 3f)
                    lineTo(3f, 10.4f)
                    lineTo(10f, 14f)
                    lineTo(13.6f, 21f)
                    close()
                }
                line(21f, 3f, 10f, 14f)
            }
        }
        Glyph.Heart -> grow(1 + 0.16f * (abs(sin(2 * PI * p)).toFloat()) * (0.5f + fade / 2)) {
            path {
                moveTo(12f, 20f)
                cubicTo(3f, 14f, 2.6f, 9f, 3.6f, 7f)
                cubicTo(5.4f, 3f, 10.6f, 3.4f, 12f, 7.4f)
                cubicTo(13.4f, 3.4f, 18.6f, 3f, 20.4f, 7f)
                cubicTo(21.4f, 9f, 21f, 14f, 12f, 20f)
            }
        }
        Glyph.Pulse -> traced(redraw()) {
            moveTo(2.5f, 12f)
            lineTo(7f, 12f)
            lineTo(9.5f, 5f)
            lineTo(14f, 19f)
            lineTo(16.5f, 12f)
            lineTo(21.5f, 12f)
        }
        Glyph.News -> {
            box(3f, 4f, 18f, 16f, 2f)
            fill(6.4f, 7.6f, 4.6f, 4.6f, 0.6f)
            listOf(Triple(13.6f, 8.2f, 4f), Triple(13.6f, 11.6f, 4f), Triple(6.8f, 15.8f, 10.8f)).forEachIndexed { i, (x, y, length) ->
                line(x, y, x + length * (1 - hop(i, 3)), y)
            }
        }
        Glyph.Gamepad -> turn(swing(3) * 9) {
            path {
                moveTo(7.5f, 7f)
                lineTo(16.5f, 7f)
                cubicTo(20.5f, 7f, 22f, 12f, 22f, 15.6f)
                cubicTo(22f, 19.4f, 18.6f, 19.2f, 16.4f, 15.6f)
                lineTo(7.6f, 15.6f)
                cubicTo(5.4f, 19.2f, 2f, 19.4f, 2f, 15.6f)
                cubicTo(2f, 12f, 3.5f, 7f, 7.5f, 7f)
            }
            line(8.4f, 9.6f, 8.4f, 13f)
            line(6.7f, 11.3f, 10.1f, 11.3f)
            dot(14.8f, 12.4f, 1.1f + 0.7f * hop(0, 2))
            dot(17.4f, 10.2f, 1.1f + 0.7f * hop(1, 2))
        }
        Glyph.Gear -> turn(180 * ease(p)) {
            ring(12f, 12f, 3.1f)
            path {
                repeat(8) { tooth ->
                    listOf(-15f to 9.4f, 15f to 9.4f, 20f to 6.9f, 25f to 6.9f).forEachIndexed { i, (offset, radius) ->
                        val angle = Math.toRadians((tooth * 45 + offset).toDouble())
                        val at = Offset(12 + radius * cos(angle).toFloat(), 12 + radius * sin(angle).toFloat())
                        if (tooth == 0 && i == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y)
                    }
                }
                close()
            }
        }
        Glyph.Box -> {
            path {
                moveTo(4.5f, 10f)
                lineTo(4.5f, 20f)
                lineTo(19.5f, 20f)
                lineTo(19.5f, 10f)
            }
            line(10f, 13.6f, 14f, 13.6f)
            turn(-16 * bump, 3f, 10f) { move(0f, -1.6f * bump) { box(3f, 5f, 18f, 5f, 1.2f) } }
        }
        Glyph.Folder -> {
            clip(0f, 0f, 24f, 8.4f) { move(0f, -3.4f * bump) { box(8f, 5.6f, 9.6f, 8f, 1f) } }
            path {
                moveTo(3f, 18f)
                lineTo(3f, 6f)
                lineTo(9f, 6f)
                lineTo(11.4f, 8.6f)
                lineTo(21f, 8.6f)
                lineTo(21f, 19.4f)
                lineTo(3f, 19.4f)
                close()
            }
        }
        Glyph.Star -> turn(72 * ease(p)) {
            grow(1 + 0.12f * bump) {
                path {
                    repeat(10) { i ->
                        val radius = if (i % 2 == 0) 9.6f else 4.3f
                        val angle = -PI / 2 + i * PI / 5
                        val x = 12 + radius * cos(angle).toFloat()
                        val y = 12 + radius * sin(angle).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
            }
        }
        Glyph.Home -> {
            move(0f, -1.6f * bump) {
                path {
                    moveTo(2.8f, 11.4f)
                    lineTo(12f, 3.6f)
                    lineTo(21.2f, 11.4f)
                }
            }
            path {
                moveTo(5.4f, 11.6f)
                lineTo(5.4f, 20.2f)
                lineTo(18.6f, 20.2f)
                lineTo(18.6f, 11.6f)
            }
            path {
                val width = 4.4f * (1 - 0.7f * bump)
                moveTo(9.8f, 20.2f)
                lineTo(9.8f, 14f)
                lineTo(9.8f + width, 14f)
                lineTo(9.8f + width, 20.2f)
            }
        }
        Glyph.Book -> {
            path {
                moveTo(12f, 6.4f)
                cubicTo(9f, 4.4f, 5.6f, 4.4f, 3f, 5f)
                lineTo(3f, 18.6f)
                cubicTo(5.6f, 18f, 9f, 18f, 12f, 20f)
                cubicTo(15f, 18f, 18.4f, 18f, 21f, 18.6f)
                lineTo(21f, 5f)
                cubicTo(18.4f, 4.4f, 15f, 4.4f, 12f, 6.4f)
                lineTo(12f, 20f)
            }
            if (p > 0f) {
                val x = 12 + 8.6f * cos(PI * ease(p)).toFloat()
                val lift = 3f * bump
                path {
                    moveTo(12f, 6.4f)
                    quadraticTo((12 + x) / 2, 4.6f - lift, x, 5.2f - lift)
                    lineTo(x, 18.4f - lift)
                    quadraticTo((12 + x) / 2, 18f - lift, 12f, 20f)
                }
            }
        }
        Glyph.Camera -> {
            path {
                moveTo(8f, 6.8f)
                lineTo(9.6f, 4.4f)
                lineTo(14.4f, 4.4f)
                lineTo(16f, 6.8f)
                lineTo(21f, 6.8f)
                lineTo(21f, 19.4f)
                lineTo(3f, 19.4f)
                lineTo(3f, 6.8f)
                close()
            }
            ring(12f, 13f, 3.9f - 2.6f * bump)
            dot(18f, 9.8f, 0.9f + 1.2f * bump)
        }
        Glyph.Cup -> {
            path {
                moveTo(4f, 9.6f)
                lineTo(17f, 9.6f)
                lineTo(17f, 15.6f)
                cubicTo(17f, 21.4f, 4f, 21.4f, 4f, 15.6f)
                close()
            }
            path {
                moveTo(17f, 11.4f)
                cubicTo(21.6f, 10.6f, 21.6f, 16.8f, 16.6f, 16.2f)
            }
            repeat(3) { i ->
                val sway = 1.3f * sin(2 * PI * (p * 2 + i * 0.3)).toFloat() * bump
                path {
                    moveTo(7f + i * 3.5f, 6.8f - bump)
                    quadraticTo(7f + i * 3.5f + 1f + sway, 5f - bump, 7f + i * 3.5f, 3.2f - bump)
                }
            }
        }
        Glyph.Car -> move(swing(1) * 2f, -abs(swing(3)) * 0.9f) {
            path {
                moveTo(3f, 16.6f)
                lineTo(3f, 12f)
                lineTo(5.4f, 11f)
                lineTo(7.4f, 6.6f)
                lineTo(16f, 6.6f)
                lineTo(18.8f, 11f)
                lineTo(21f, 12f)
                lineTo(21f, 16.6f)
                close()
            }
            line(5.6f, 11f, 18.6f, 11f)
            turn(360 * ease(p), 7.4f, 17f) {
                ring(7.4f, 17f, 2f)
                dot(7.4f, 16.2f, 0.7f)
            }
            turn(360 * ease(p), 16.6f, 17f) {
                ring(16.6f, 17f, 2f)
                dot(16.6f, 16.2f, 0.7f)
            }
        }
        Glyph.Rocket -> turn(45f) {
            move(swing(5) * 0.7f, -2.6f * bump) {
                path {
                    moveTo(12f, 1.6f)
                    cubicTo(16.6f, 5f, 16.4f, 11f, 15.4f, 15.4f)
                    lineTo(8.6f, 15.4f)
                    cubicTo(7.6f, 11f, 7.4f, 5f, 12f, 1.6f)
                }
                ring(12f, 8.6f, 1.6f)
                path {
                    moveTo(8f, 11f)
                    lineTo(4.8f, 14.6f)
                    lineTo(5.4f, 18f)
                    lineTo(8.8f, 15.4f)
                }
                path {
                    moveTo(16f, 11f)
                    lineTo(19.2f, 14.6f)
                    lineTo(18.6f, 18f)
                    lineTo(15.2f, 15.4f)
                }
                line(12f, 18.4f, 12f, 20f + 3.4f * bump)
            }
        }
        Glyph.Bulb -> {
            path {
                moveTo(9f, 17f)
                cubicTo(9f, 14.6f, 6f, 13.6f, 6f, 10f)
                cubicTo(6f, 2f, 18f, 2f, 18f, 10f)
                cubicTo(18f, 13.6f, 15f, 14.6f, 15f, 17f)
                close()
            }
            line(10f, 20.4f, 14f, 20.4f)
            if (p > 0f) listOf(-150f, -120f, -90f, -60f, -30f).forEachIndexed { i, degrees ->
                val angle = Math.toRadians(degrees.toDouble())
                val far = 9f + 2.4f * hop(i, 5)
                if (hop(i, 5) > 0.02f) line(12 + 8.6f * cos(angle).toFloat(), 10 + 8.6f * sin(angle).toFloat(), 12 + far * cos(angle).toFloat(), 10 + far * sin(angle).toFloat(), hop(i, 5))
            }
            line(12f, 17f, 12f, 11f, 0.35f + 0.65f * bump)
        }
        Glyph.Leaf -> turn(swing(2) * 14, 5f, 20f) {
            path {
                moveTo(5f, 19f)
                cubicTo(1.6f, 9f, 10f, 4f, 20.4f, 3.6f)
                cubicTo(21f, 14f, 15.6f, 21.6f, 6.6f, 17.4f)
            }
            path {
                moveTo(4f, 21f)
                quadraticTo(7f, 14f, 14f, 10f)
            }
        }
        Glyph.Moon -> {
            turn(swing(1) * 16) {
                path {
                    moveTo(19.6f, 14.6f)
                    cubicTo(12f, 17f, 6.6f, 11f, 9.6f, 3.6f)
                    cubicTo(4.6f, 5.4f, 2.4f, 10.6f, 4.2f, 15f)
                    cubicTo(6.8f, 21.4f, 16.4f, 22f, 19.6f, 14.6f)
                }
            }
            dot(16.4f, 5.4f, 1f + 0.9f * hop(0, 2))
            dot(20f, 9.4f, 0.8f + 0.9f * hop(1, 2))
        }
        Glyph.Bolt -> {
            val shape: Path.() -> Unit = {
                moveTo(13.4f, 2.6f)
                lineTo(5f, 13.6f)
                lineTo(11.4f, 13.6f)
                lineTo(10.4f, 21.4f)
                lineTo(19f, 10.2f)
                lineTo(12.6f, 10.2f)
                close()
            }
            path(shape)
            if (p > 0f) on.drawPath(Path().apply(shape), ink, alpha = abs(sin(3 * PI * p)).toFloat() * fade)
        }
        Glyph.Globe -> {
            ring(12f, 12f, 9f)
            line(3.4f, 12f, 20.6f, 12f)
            repeat(4) { i ->
                var angle = -PI / 4 + i * PI / 4 + ease(p) * PI / 2
                while (angle > PI / 2) angle -= PI
                val reach = sin(angle).toFloat() * 9
                if (abs(reach) > 8.9f) Unit else if (abs(reach) < 0.3f) line(12f, 3f, 12f, 21f) else arc(12f, 12f, abs(reach), 9f, if (reach > 0) -90f else 90f, 180f)
            }
        }
        Glyph.Code -> {
            path {
                moveTo(7.6f - 2 * bump, 7f)
                lineTo(2.8f - 1.2f * bump, 12f)
                lineTo(7.6f - 2 * bump, 17f)
            }
            path {
                moveTo(16.4f + 2 * bump, 7f)
                lineTo(21.2f + 1.2f * bump, 12f)
                lineTo(16.4f + 2 * bump, 17f)
            }
            turn(180 * ease(p)) { line(13.8f, 5.4f, 10.2f, 18.6f) }
        }
        Glyph.Lock -> {
            box(4.6f, 10.6f, 14.8f, 10f, 2f)
            move(0f, -2.4f * bump) {
                path {
                    moveTo(8f, 10.6f)
                    lineTo(8f, 7.4f)
                    cubicTo(8f, 2f, 16f, 2f, 16f, 7.4f)
                    lineTo(16f, if (p > 0f) 10.6f - 2.4f * bump else 10.6f)
                }
            }
            dot(12f, 15.6f, 1.5f)
        }
        Glyph.Dumbbell -> move(0f, -2f * abs(swing(2))) {
            turn(swing(2) * 16) {
                line(8f, 12f, 16f, 12f)
                box(5f, 6.4f, 3f, 11.2f, 1f)
                box(16f, 6.4f, 3f, 11.2f, 1f)
                line(2.4f, 9.8f, 2.4f, 14.2f)
                line(21.6f, 9.8f, 21.6f, 14.2f)
            }
        }
        Glyph.Bell -> {
            turn(swing(3) * 20, 12f, 3f) {
                path {
                    moveTo(4f, 17.4f)
                    lineTo(20f, 17.4f)
                    cubicTo(17.6f, 15f, 18.4f, 11.6f, 17.6f, 8.6f)
                    cubicTo(16f, 2.6f, 8f, 2.6f, 6.4f, 8.6f)
                    cubicTo(5.6f, 11.6f, 6.4f, 15f, 4f, 17.4f)
                }
            }
            move(-swing(3) * 3, 0f) { line(10.4f, 20.6f, 13.6f, 20.6f) }
        }
        Glyph.Cap -> {
            move(0f, -1.8f * bump) {
                path {
                    moveTo(12f, 4.6f)
                    lineTo(22f, 9.4f)
                    lineTo(12f, 14.2f)
                    lineTo(2f, 9.4f)
                    close()
                }
                turn(swing(2) * 22, 21f, 9.8f) {
                    line(21f, 9.8f, 21f, 15f)
                    dot(21f, 16f, 1.1f)
                }
            }
            path {
                moveTo(6.4f, 12f)
                lineTo(6.4f, 17f)
                quadraticTo(12f, 21f, 17.6f, 17f)
                lineTo(17.6f, 12f)
            }
        }
        Glyph.Paw -> {
            path {
                moveTo(12f, 11.6f)
                cubicTo(15f, 11.6f, 18f, 16f, 17f, 18.4f)
                cubicTo(16f, 21f, 13.6f, 19.4f, 12f, 19.4f)
                cubicTo(10.4f, 19.4f, 8f, 21f, 7f, 18.4f)
                cubicTo(6f, 16f, 9f, 11.6f, 12f, 11.6f)
            }
            listOf(Offset(4.4f, 11.6f), Offset(8.8f, 6.4f), Offset(15.2f, 6.4f), Offset(19.6f, 11.6f)).forEachIndexed { i, at -> dot(at.x, at.y - 2 * hop(i, 4), 1.9f) }
        }
        Glyph.Sun -> {
            ring(12f, 12f, 4f + 0.6f * bump)
            turn(90 * ease(p)) {
                repeat(8) { ray ->
                    val angle = ray * PI / 4
                    val far = 9.8f + 0.9f * bump
                    line(12 + 7.6f * cos(angle).toFloat(), 12 + 7.6f * sin(angle).toFloat(), 12 + far * cos(angle).toFloat(), 12 + far * sin(angle).toFloat())
                }
            }
        }
        Glyph.Cloud -> move(swing(1) * 3.4f, 1f) { cloud(0f) }
        Glyph.Rain -> {
            cloud(-2.6f)
            repeat(3) { i ->
                val fall = (p * 2 + i * 0.33f) % 1f
                if (p == 0f) line(8.4f + i * 4, 18f, 7.4f + i * 4, 21f)
                else line(8.6f + i * 4 - fall, 16.8f + fall * 3, 8f + i * 4 - fall, 18.8f + fall * 3, sin(PI * fall).toFloat() + 0.15f)
            }
        }
        Glyph.Snow -> turn(60 * ease(p)) {
            repeat(6) { arm ->
                turn(arm * 60f) {
                    line(12f, 12f, 12f, 3f)
                    line(12f, 6.4f, 9.8f, 4.4f)
                    line(12f, 6.4f, 14.2f, 4.4f)
                }
            }
        }
        Glyph.Storm -> {
            cloud(-2.6f)
            on.drawPath(
                Path().apply {
                    moveTo(13.4f, 12.4f)
                    lineTo(9.4f, 18f)
                    lineTo(12f, 18f)
                    lineTo(10.8f, 22.4f)
                    lineTo(15.4f, 16.4f)
                    lineTo(12.6f, 16.4f)
                    close()
                },
                ink,
                alpha = if (p == 0f) 1f else abs(cos(3 * PI * p)).toFloat(),
            )
        }
        Glyph.Fog -> listOf(6f, 10f, 14f, 18f).forEachIndexed { i, y ->
            val drift = swing(1) * if (i % 2 == 0) 2.6f else -2.6f
            line((if (i % 2 == 0) 4f else 6.4f) + drift, y, (if (i % 2 == 0) 17.6f else 20f) + drift, y)
        }
    } }
}
