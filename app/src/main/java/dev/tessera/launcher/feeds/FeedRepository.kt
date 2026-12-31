package dev.tessera.launcher.feeds

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import dev.tessera.launcher.data.FeedSource
import dev.tessera.launcher.data.LauncherJson
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data class FeedCache(val fetchedAt: Long = 0, val articles: List<Article> = emptyList())

val suggestedFeeds = listOf(
    FeedSource("https://feeds.bbci.co.uk/news/world/rss.xml", "BBC World"),
    FeedSource("https://www.theverge.com/rss/index.xml", "The Verge"),
    FeedSource("https://hnrss.org/frontpage", "Hacker News"),
    FeedSource("https://www.nasa.gov/feed/", "NASA"),
    FeedSource("https://www.theguardian.com/football/rss", "Guardian Football"),
)

class FeedRepository(context: Context) {
    private val file = File(context.cacheDir, "feeds.json")
    private val lock = Mutex()
    private val mutable = MutableStateFlow(FeedCache())
    private val pictures = LruCache<String, Bitmap>(24)
    private val gate = Semaphore(3)
    private var loaded = false

    val news: StateFlow<FeedCache> = mutable

    suspend fun refresh(sources: List<FeedSource>, force: Boolean = false): Boolean = lock.withLock {
        withContext(Dispatchers.IO) {
            if (!loaded) {
                loaded = true
                runCatching { LauncherJson.decodeFromString(FeedCache.serializer(), file.readText()) }.onSuccess { mutable.value = it }
            }
            val held = mutable.value
            val wanted = sources.mapTo(HashSet()) { it.url }
            val covered = held.articles.mapTo(HashSet()) { it.feed }.containsAll(wanted)
            if (!force && covered && System.currentTimeMillis() - held.fetchedAt in 0 until REFRESH_AFTER) {
                if (held.articles.any { it.feed !in wanted }) mutable.value = held.copy(articles = held.articles.filter { it.feed in wanted })
                return@withContext true
            }
            val results = coroutineScope { sources.map { source -> async { source to runCatching { parseFeed(source.url, decodeFeed(fetch(source.url, FEED_LIMIT))) }.getOrNull() } }.awaitAll() }
            val articles = results.flatMap { (source, feed) ->
                feed?.articles?.map { it.copy(source = source.title) } ?: held.articles.filter { it.feed == source.url }
            }.distinctBy { it.id }.sortedByDescending { it.time }
            val worked = results.all { it.second != null }
            val next = FeedCache(if (results.any { it.second != null }) System.currentTimeMillis() else held.fetchedAt, articles)
            mutable.value = next
            runCatching { file.writeText(LauncherJson.encodeToString(FeedCache.serializer(), next)) }
            worked
        }
    }

    suspend fun find(address: String): FeedSource? = withContext(Dispatchers.IO) {
        val url = secureUrl(address) ?: return@withContext null
        runCatching {
            val text = decodeFeed(fetch(url, FEED_LIMIT))
            parseFeed(url, text)?.let { return@runCatching FeedSource(url, it.title) }
            val linked = findFeedLink(text, url)?.let(::secureUrl) ?: return@runCatching null
            parseFeed(linked, decodeFeed(fetch(linked, FEED_LIMIT)))?.let { FeedSource(linked, it.title) }
        }.getOrNull()
    }

    fun shownPicture(url: String): Bitmap? = pictures[url]

    suspend fun picture(url: String): Bitmap? = pictures[url] ?: withContext(Dispatchers.IO) {
        gate.withPermit {
            runCatching {
                val bytes = fetch(url, PICTURE_LIMIT)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= PICTURE_SIZE) sample *= 2
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            }.getOrNull()?.also { pictures.put(url, it) }
        }
    }

    private fun fetch(address: String, limit: Int): ByteArray {
        var url = URL(address)
        repeat(5) {
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 8_000
            connection.readTimeout = 10_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) FeedReader")
            try {
                val code = connection.responseCode
                if (code in 300..399) {
                    url = URL(url, connection.getHeaderField("Location") ?: throw IOException("Bad redirect"))
                    if (url.protocol == "http") url = URL("https" + url.toString().substring(4))
                    return@repeat
                }
                if (code != 200) throw IOException("HTTP $code")
                val out = ByteArrayOutputStream()
                connection.inputStream.use { input ->
                    val buffer = ByteArray(16_384)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        if (out.size() > limit) throw IOException("Too large")
                    }
                }
                return out.toByteArray()
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Too many redirects")
    }

    private companion object {
        const val REFRESH_AFTER = 30 * 60_000L
        const val FEED_LIMIT = 6_000_000
        const val PICTURE_LIMIT = 4_000_000
        const val PICTURE_SIZE = 200
    }
}
