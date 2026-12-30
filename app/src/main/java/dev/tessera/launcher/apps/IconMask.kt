package dev.tessera.launcher.apps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object IconMask {
    private const val WORK_SIZE = 192
    private const val FAINT = 40
    private const val SOLID = 128
    private const val VISIBLE = 40
    private const val SHADED_SHARE = 0.12f

    fun square(icon: AdaptiveIconDrawable, size: Int): ImageBitmap {
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        listOfNotNull(icon.background, icon.foreground).forEach {
            it.setBounds(-size / 4, -size / 4, size + size / 4, size + size / 4)
            it.draw(canvas)
        }
        bitmap.prepareToDraw()
        return bitmap.asImageBitmap()
    }

    fun render(icon: Drawable, size: Int): ImageBitmap? {
        val raw = (if (icon is AdaptiveIconDrawable) adaptive(icon) else legacy(pixels { icon.fill(it, 0) })) ?: return null
        val alpha = sharpen(raw, WORK_SIZE)
        val box = contentBox(alpha, WORK_SIZE) ?: return null
        val source = Bitmap.createBitmap(IntArray(alpha.size) { (alpha[it] shl 24) or 0xFFFFFF }, WORK_SIZE, WORK_SIZE, Bitmap.Config.ARGB_8888)
        return fit(source, box, size)
    }

    fun bare(icon: AdaptiveIconDrawable, size: Int, dark: Boolean): LoadedIcon? {
        val inset = WORK_SIZE / 4
        val front = pixels { icon.foreground?.fill(it, inset) }
        for (index in front.indices) if (front[index] ushr 24 < FAINT) front[index] = 0
        val alpha = IntArray(front.size) { front[it] ushr 24 }
        if (coverage(alpha) !in 0.05f..0.7f) return null
        val back = pixels { icon.background?.fill(it, inset) }
        val picture = when (val paint = lift(front, back, dark)) {
            Lift.Keep -> front
            Lift.Ink -> return render(icon, size)?.let { LoadedIcon(it, true) }
            Lift.Tile -> return null
            is Lift.Tint -> IntArray(front.size) { (front[it] and 0xFF000000.toInt()) or (paint.colour and 0xFFFFFF) }
        }
        val box = contentBox(alpha, WORK_SIZE) ?: return null
        return LoadedIcon(fit(Bitmap.createBitmap(picture, WORK_SIZE, WORK_SIZE, Bitmap.Config.ARGB_8888), box, size), false)
    }

    sealed interface Lift {
        data object Keep : Lift
        data object Ink : Lift
        data object Tile : Lift
        data class Tint(val colour: Int) : Lift
    }

    fun lift(front: IntArray, back: IntArray, dark: Boolean): Lift {
        val seen = front.filter { it ushr 24 >= SOLID }
        if (seen.isEmpty()) return Lift.Tile
        fun washed(color: Int) = spread(color) < 40
        fun lost(color: Int) = if (dark) brightness(color) < 60 && maxOf(channel(color, 16), channel(color, 8), channel(color, 0)) < 150 else brightness(color) > 215
        if (seen.count(::washed) > seen.size * 0.92f) {
            val ground = back.filter { it ushr 24 >= SOLID }.takeIf { it.isNotEmpty() }?.let { dominant(it.toIntArray()) }
            return if (ground != null && spread(ground) >= 60 && !lost(ground)) Lift.Tint(ground) else Lift.Ink
        }
        return if (seen.count(::lost) > seen.size * 0.3f) Lift.Tile else Lift.Keep
    }

    private fun spread(color: Int) = maxOf(channel(color, 16), channel(color, 8), channel(color, 0)) - minOf(channel(color, 16), channel(color, 8), channel(color, 0))

    private fun brightness(color: Int) = (channel(color, 16) * 54 + channel(color, 8) * 183 + channel(color, 0) * 19) / 256

    private fun fit(source: Bitmap, box: Box, size: Int): ImageBitmap {
        val target = createBitmap(size, size)
        val scale = size / max(box.width, box.height).toFloat()
        val width = box.width * scale
        val height = box.height * scale
        val left = (size - width) / 2
        val top = (size - height) / 2
        val canvas = Canvas(target)
        if (min(box.width, box.height) > WORK_SIZE * 0.95f) {
            val corner = size * 0.24f
            canvas.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), corner, corner, Path.Direction.CW) })
        }
        canvas.drawBitmap(
            source,
            Rect(box.left, box.top, box.left + box.width, box.top + box.height),
            RectF(left, top, left + width, top + height),
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
        )
        target.prepareToDraw()
        return target.asImageBitmap()
    }

    private fun adaptive(icon: AdaptiveIconDrawable): IntArray? {
        val inset = WORK_SIZE / 4
        if (Build.VERSION.SDK_INT >= 33) {
            icon.monochrome?.let { layer ->
                val alpha = pixels { layer.fill(it, inset) }.map(Color::alpha).toIntArray()
                if (coverage(alpha) in 0.01f..0.9f) return alpha
            }
        }
        val backdrop = pixels { icon.background?.fill(it, inset) }
        val whole = pixels {
            icon.background?.fill(it, inset)
            icon.foreground?.fill(it, inset)
        }
        return fromLayers(whole, backdrop)
    }

    private fun Drawable.fill(canvas: Canvas, inset: Int) {
        setBounds(-inset, -inset, WORK_SIZE + inset, WORK_SIZE + inset)
        draw(canvas)
    }

    private fun pixels(draw: (Canvas) -> Unit): IntArray {
        val bitmap = createBitmap(WORK_SIZE, WORK_SIZE)
        draw(Canvas(bitmap))
        return IntArray(WORK_SIZE * WORK_SIZE).also { bitmap.getPixels(it, 0, WORK_SIZE, 0, 0, WORK_SIZE, WORK_SIZE) }
    }

    fun fromLayers(whole: IntArray, backdrop: IntArray): IntArray? {
        val alpha = contrast(whole) { backdrop[it] }
        return if (coverage(alpha) in 0.01f..0.75f) alpha else legacy(whole)
    }

    fun legacy(pixels: IntArray): IntArray? {
        val outline = IntArray(pixels.size) { pixels[it] ushr 24 }
        val opaque = coverage(outline)
        if (opaque < 0.01f) return null
        if (opaque < 0.5f) return outline
        val main = dominant(pixels)
        val alpha = contrast(pixels) { main }
        return alpha.takeIf { coverage(it) in 0.01f..0.9f }
    }

    private inline fun contrast(pixels: IntArray, against: (Int) -> Int): IntArray {
        val distance = IntArray(pixels.size) { i ->
            val a = pixels[i]
            val b = against(i)
            if (a ushr 24 < SOLID) 0 else maxOf(abs(channel(a, 16) - channel(b, 16)), abs(channel(a, 8) - channel(b, 8)), abs(channel(a, 0) - channel(b, 0)))
        }
        val peak = distance.max()
        if (peak < 24) return IntArray(pixels.size)
        return IntArray(pixels.size) { (distance[it] * 360 / peak - 30).coerceIn(0, 255) }
    }

    private fun channel(color: Int, shift: Int) = (color shr shift) and 0xFF

    private fun dominant(pixels: IntArray): Int {
        val counts = IntArray(4096)
        fun bucket(color: Int) = (channel(color, 16) shr 4 shl 8) or (channel(color, 8) shr 4 shl 4) or (channel(color, 0) shr 4)
        pixels.forEach { if (it ushr 24 >= SOLID) counts[bucket(it)]++ }
        val best = counts.indices.maxBy { counts[it] }
        return pixels.first { it ushr 24 >= SOLID && bucket(it) == best }
    }

    private fun coverage(alpha: IntArray) = alpha.count { it >= SOLID } / alpha.size.toFloat()

    fun sharpen(alpha: IntArray, side: Int): IntArray {
        val shown = alpha.count { it > VISIBLE }
        val shaded = alpha.count { it in VISIBLE + 1..215 }
        if (shown == 0 || shaded < shown * SHADED_SHARE) return alpha
        val peak = brightest(alpha, shown)
        val level = IntArray(alpha.size) { (alpha[it] * 255 / peak).coerceAtMost(255) }
        val reach = side / 17
        val around = transpose(slidingMax(transpose(slidingMax(level, side, reach), side), side, reach), side)
        return IntArray(alpha.size) {
            val share = level[it] / around[it].coerceAtLeast(90).toFloat()
            val t = ((share - 0.43f) / 0.08f).coerceIn(0f, 1f)
            (t * t * (3 - 2 * t) * 255).toInt()
        }
    }

    private fun brightest(alpha: IntArray, shown: Int): Int {
        val counts = IntArray(256)
        alpha.forEach { counts[it]++ }
        var left = shown / 50
        for (value in 255 downTo VISIBLE + 1) {
            left -= counts[value]
            if (left < 0) return value
        }
        return 255
    }

    private fun slidingMax(values: IntArray, side: Int, reach: Int) = IntArray(values.size) { i ->
        val row = i / side * side
        var best = 0
        for (x in max(row, i - reach)..min(row + side - 1, i + reach)) if (values[x] > best) best = values[x]
        best
    }

    private fun transpose(values: IntArray, side: Int) = IntArray(values.size) { values[it % side * side + it / side] }

    data class Box(val left: Int, val top: Int, val width: Int, val height: Int)

    fun contentBox(alpha: IntArray, side: Int): Box? {
        var left = side
        var top = side
        var right = -1
        var bottom = -1
        for (y in 0 until side) for (x in 0 until side) if (alpha[y * side + x] >= VISIBLE) {
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
        }
        return if (right < 0) null else Box(left, top, right - left + 1, bottom - top + 1)
    }
}
