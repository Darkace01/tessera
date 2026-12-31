package dev.tessera.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

class Backdrops(private val context: Context) {
    private val stamps = MutableStateFlow(0)

    val version: StateFlow<Int> = stamps

    private fun file(night: Boolean) = File(context.filesDir, if (night) "backdrop-night.jpg" else "backdrop-day.jpg")

    fun has(night: Boolean) = file(night).exists()

    suspend fun load(night: Boolean): Bitmap? = withContext(Dispatchers.IO) {
        val source = listOf(file(night), file(!night)).firstOrNull { it.exists() } ?: return@withContext null
        runCatching { android.graphics.BitmapFactory.decodeFile(source.path) }.getOrNull()
    }

    suspend fun save(night: Boolean, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val saved = runCatching {
            val screen = context.resources.displayMetrics
            val most = max(screen.widthPixels, screen.heightPixels).coerceAtMost(2_600)
            val picture = if (Build.VERSION.SDK_INT >= 28) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val scale = most.toFloat() / max(info.size.width, info.size.height)
                    if (scale < 1) decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
                }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
            val part = File(context.filesDir, "backdrop.part")
            part.outputStream().use { check(picture.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
            check(part.renameTo(file(night)))
        }.isSuccess
        stamps.update { it + 1 }
        saved
    }

    fun remove(night: Boolean) {
        file(night).delete()
        stamps.update { it + 1 }
    }
}
