package dev.tessera.launcher.apps

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import android.util.Xml
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.packageOf
import dev.tessera.launcher.graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser

enum class IconKind { Mask, BareOnDark, BareOnLight, Full }

class LoadedIcon(val bitmap: ImageBitmap, val isMask: Boolean, val badged: Boolean = false, val square: Boolean = false)

data class IconPackInfo(val packageName: String, val label: String)

class IconLoader(private val context: Context) {
    private val dispatcher = Dispatchers.IO.limitedParallelism(4)
    private val cache = object : LruCache<String, LoadedIcon>((Runtime.getRuntime().maxMemory() / 8).toInt().coerceAtLeast(16 shl 20)) {
        override fun sizeOf(key: String, value: LoadedIcon) = value.bitmap.width * value.bitmap.height * 4
    }
    private val generation = MutableStateFlow(0)
    private var pack: IconPack? = null

    val version: StateFlow<Int> = generation

    fun cached(entry: AppEntry, pack: String?, size: Int, kind: IconKind): LoadedIcon? = cache.get(cacheKey(entry, pack, size, kind))

    suspend fun load(entry: AppEntry, packName: String?, size: Int, kind: IconKind): LoadedIcon? = withContext(dispatcher) {
        val key = cacheKey(entry, packName, size, kind)
        cache.get(key)?.let { return@withContext it }
        val info = context.graph.apps.activityInfo(entry) ?: return@withContext null
        val themed = packName?.let(::packFor)?.icon(entry.packageName, entry.className)
        val drawable = themed ?: runCatching { info.getIcon(context.resources.displayMetrics.densityDpi) }.getOrNull()
            ?: context.packageManager.defaultActivityIcon
        if (drawable is AdaptiveIconDrawable && (kind == IconKind.BareOnDark || kind == IconKind.BareOnLight)) {
            runCatching { IconMask.bare(drawable, size, kind == IconKind.BareOnDark) }.getOrNull()?.let { icon -> return@withContext icon.also { cache.put(key, it) } }
        }
        if (kind == IconKind.Mask) runCatching { IconMask.render(drawable.mutate(), size) }.getOrNull()?.let { glyph -> return@withContext LoadedIcon(glyph, true).also { cache.put(key, it) } }
        if (drawable is AdaptiveIconDrawable) runCatching { IconMask.square(drawable, size) }.getOrNull()?.let { icon -> return@withContext LoadedIcon(icon, false, square = true).also { cache.put(key, it) } }
        val badged = if (entry.isWork) context.packageManager.getUserBadgedIcon(drawable, info.user) else drawable
        runCatching { LoadedIcon(badged.render(size), false, entry.isWork) }.getOrNull()?.also { cache.put(key, it) }
    }

    fun evict(packageName: String) {
        cache.snapshot().keys.filter { packageOf(it) == packageName }.forEach(cache::remove)
        generation.value++
    }

    fun trim() = cache.trimToSize(cache.maxSize() / 3)

    fun packs(): List<IconPackInfo> {
        val manager = context.packageManager
        return listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME")
            .flatMap { manager.queryIntentActivities(Intent(it), 0) }
            .map { IconPackInfo(it.activityInfo.packageName, it.loadLabel(manager).toString()) }
            .distinctBy { it.packageName }
            .sortedBy { it.label }
    }

    private fun cacheKey(entry: AppEntry, pack: String?, size: Int, kind: IconKind) = "${entry.key}|$pack|$size|$kind"

    @Synchronized
    private fun packFor(name: String): IconPack? {
        pack?.takeIf { it.packageName == name }?.let { return it }
        return runCatching { IconPack(name, context.packageManager.getResourcesForApplication(name)) }.getOrNull().also { pack = it }
    }
}

fun Drawable.render(size: Int): ImageBitmap {
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    setBounds(0, 0, size, size)
    draw(Canvas(bitmap))
    bitmap.prepareToDraw()
    return bitmap.asImageBitmap()
}

@SuppressLint("DiscouragedApi")
private class IconPack(val packageName: String, private val resources: Resources) {
    private val byComponent = HashMap<String, String>()

    init {
        val id = resources.getIdentifier("appfilter", "xml", packageName)
        if (id != 0) {
            read(resources.getXml(id))
        } else {
            runCatching {
                resources.assets.open("appfilter.xml").use { stream ->
                    read(Xml.newPullParser().apply { setInput(stream, null) })
                }
            }
        }
    }

    private fun read(parser: XmlPullParser) {
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG || parser.name != "item") continue
            val component = parser.getAttributeValue(null, "component") ?: continue
            val drawable = parser.getAttributeValue(null, "drawable") ?: continue
            val name = component.removePrefix("ComponentInfo{").removeSuffix("}")
            val packagePart = name.substringBefore('/')
            val classPart = name.substringAfter('/', "").let { if (it.startsWith('.')) packagePart + it else it }
            byComponent.putIfAbsent("$packagePart/$classPart", drawable)
        }
    }

    fun icon(packageName: String, className: String): Drawable? {
        val name = byComponent["$packageName/$className"] ?: return null
        val id = resources.getIdentifier(name, "drawable", this.packageName)
        return if (id == 0) null else runCatching { resources.getDrawable(id, null) }.getOrNull()
    }
}
