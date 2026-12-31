package dev.tessera.launcher.feeds

import java.io.ByteArrayInputStream
import java.net.URI
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.serialization.Serializable
import org.w3c.dom.Element

@Serializable
data class Article(
    val id: String,
    val feed: String,
    val source: String,
    val title: String,
    val summary: String,
    val html: String,
    val link: String,
    val image: String? = null,
    val time: Long = 0,
)

data class ParsedFeed(val title: String, val articles: List<Article>)

private const val MAX_ARTICLES = 40
private const val MAX_HTML = 60_000
private val named = Regex("&(?!amp;|lt;|gt;|quot;|apos;|#)([a-zA-Z]+);")
private val entities = mapOf("nbsp" to "&#160;", "mdash" to "&#8212;", "ndash" to "&#8211;", "rsquo" to "&#8217;", "lsquo" to "&#8216;", "rdquo" to "&#8221;", "ldquo" to "&#8220;", "hellip" to "&#8230;", "copy" to "&#169;")
private val declared = Regex("""encoding\s*=\s*["']([A-Za-z0-9._-]+)["']""")
private val tags = Regex("<[^>]*>")
private val hiddenBlocks = Regex("<(script|style|iframe|figcaption)\\b[^>]*>.*?</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val picture = Regex("""<img[^>]+src\s*=\s*["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
private val spaces = Regex("[\\s\\u00A0]+")

fun secureUrl(text: String): String? {
    val trimmed = text.trim()
    if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
    val whole = when {
        trimmed.startsWith("https://", true) -> trimmed
        trimmed.startsWith("http://", true) -> "https://" + trimmed.substring(7)
        "://" in trimmed -> return null
        else -> "https://$trimmed"
    }
    return runCatching { URI(whole) }.getOrNull()?.takeIf { it.host?.contains('.') == true }?.toString()
}

fun plainText(html: String): String = html
    .replace(hiddenBlocks, " ").replace(tags, " ")
    .replace("&nbsp;", " ").replace("&#160;", " ").replace("&quot;", "\"").replace("&apos;", "'").replace("&#39;", "'").replace("&#8217;", "’").replace("&#8216;", "‘")
    .replace("&#8220;", "“").replace("&#8221;", "”").replace("&#8230;", "…").replace("&#8211;", "–").replace("&#8212;", "—").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
    .replace(spaces, " ").trim()

fun feedTime(text: String?): Long {
    val value = text?.trim().orEmpty()
    if (value.isEmpty()) return 0
    return runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }
        .recoverCatching { ZonedDateTime.parse(value.replace(Regex("\\b(UT|UTC|Z)$"), "GMT"), DateTimeFormatter.RFC_1123_DATE_TIME.withLocale(Locale.ENGLISH)).toInstant().toEpochMilli() }
        .recoverCatching { ZonedDateTime.parse(value.substringAfter(", "), DateTimeFormatter.ofPattern("d MMM yyyy HH:mm:ss z", Locale.ENGLISH)).toInstant().toEpochMilli() }
        .getOrDefault(0)
}

fun findFeedLink(html: String, base: String): String? =
    Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(html).map { it.value }
        .firstOrNull { it.contains("application/rss+xml", true) || it.contains("application/atom+xml", true) }
        ?.let { Regex("""href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1) }
        ?.let { runCatching { URI(base).resolve(it.replace("&amp;", "&")).toString() }.getOrNull() }

fun decodeFeed(bytes: ByteArray): String {
    val head = String(bytes, 0, minOf(bytes.size, 200), Charsets.ISO_8859_1)
    val charset = declared.find(head)?.let { runCatching { charset(it.groupValues[1]) }.getOrNull() } ?: Charsets.UTF_8
    return String(bytes, charset).removePrefix("\uFEFF").trimStart()
}

fun parseFeed(url: String, text: String): ParsedFeed? {
    if (text.contains("<!ENTITY", true)) return null
    val clean = text.replaceFirst(Regex("^<\\?xml[^>]*\\?>"), "").replace(named) { entities[it.groupValues[1]] ?: "" }
    val root = runCatching { DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(clean.toByteArray())).documentElement }.getOrNull() ?: return null
    val atom = root.local == "feed"
    if (!atom && root.local != "rss" && root.local != "RDF") return null
    val holder = if (atom) root else root.children("channel").firstOrNull() ?: return null
    val title = plainText(holder.text("title").orEmpty()).ifEmpty { runCatching { URI(url).host }.getOrNull() ?: url }
    val items = if (atom) root.children("entry") else holder.children("item").ifEmpty { root.children("item") }
    return ParsedFeed(title, items.take(MAX_ARTICLES).mapNotNull { item -> item.article(url, title, atom) })
}

private fun Element.article(feed: String, source: String, atom: Boolean): Article? {
    val link = if (atom) {
        val links = children("link")
        (links.firstOrNull { it.getAttribute("rel").let { rel -> rel.isEmpty() || rel == "alternate" } } ?: links.firstOrNull())?.getAttribute("href")
    } else {
        text("link") ?: text("guid")
    }.orEmpty().trim()
    val heading = plainText(text("title").orEmpty())
    val body = (text("content:encoded") ?: text("content") ?: text("description") ?: text("summary")).orEmpty().take(MAX_HTML)
    val words = plainText(text("description") ?: text("summary") ?: body)
    if (heading.isEmpty() && words.isEmpty()) return null
    val image = attached() ?: picture.find(body)?.groupValues?.get(1)
    return Article(
        id = (text("guid") ?: text("id") ?: link).ifBlank { "$feed|$heading" }.trim(),
        feed = feed,
        source = source,
        title = heading.ifEmpty { words.take(80) },
        summary = words.take(280),
        html = body,
        link = link.takeIf { it.startsWith("https://") || it.startsWith("http://") }.orEmpty(),
        image = image?.replace("&amp;", "&")?.let(::secureUrl),
        time = feedTime(text("pubDate") ?: text("published") ?: text("updated") ?: text("dc:date")),
    )
}

private fun Element.attached(): String? {
    val media = children("media:thumbnail") + children("media:content") + children("media:group").flatMap { it.children("media:content") + it.children("media:thumbnail") }
    val shown = media.firstOrNull { it.getAttribute("url").isNotEmpty() && (it.nodeName == "media:thumbnail" || it.getAttribute("medium") == "image" || it.getAttribute("type").startsWith("image")) }
    return (shown ?: children("enclosure").firstOrNull { it.getAttribute("type").startsWith("image") })?.getAttribute("url")
}

private val Element.local get() = nodeName.substringAfter(':')

private fun Element.children(name: String): List<Element> =
    (0 until childNodes.length).mapNotNull { childNodes.item(it) as? Element }.filter { it.nodeName == name }

private fun Element.text(name: String): String? = children(name).firstOrNull()?.let { node ->
    if (node.getAttribute("type") == "xhtml") node.markup() else node.textContent
}?.takeIf { it.isNotBlank() }

private fun Element.markup(): String = buildString {
    for (index in 0 until childNodes.length) {
        val child = childNodes.item(index)
        if (child is Element) append("<${child.local}>").append(child.markup()).append("</${child.local}>") else append(child.textContent)
    }
}
