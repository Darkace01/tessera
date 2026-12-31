package dev.tessera.launcher

import dev.tessera.launcher.feeds.decodeFeed
import dev.tessera.launcher.feeds.feedTime
import dev.tessera.launcher.feeds.findFeedLink
import dev.tessera.launcher.feeds.parseFeed
import dev.tessera.launcher.feeds.plainText
import dev.tessera.launcher.feeds.secureUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FeedParserTest {
    private val rss = """
        <?xml version="1.0" encoding="UTF-8"?>
        <rss version="2.0" xmlns:content="http://purl.org/rss/1.0/modules/content/" xmlns:media="http://search.yahoo.com/mrss/">
        <channel><title>Daily &amp; Weekly</title><link>https://a.example</link>
        <item><title>First &nbsp;story</title><link>http://a.example/1</link><guid>one</guid><pubDate>Mon, 04 May 2026 09:30:00 GMT</pubDate>
        <description><![CDATA[<p>Short <b>text</b></p>]]></description><content:encoded><![CDATA[<p>Long text</p><script>bad()</script>]]></content:encoded>
        <media:thumbnail url="http://a.example/p.jpg"/></item>
        <item><title>Second</title><link>https://a.example/2</link><description>&lt;img src="https://a.example/q.png"&gt;Words</description></item>
        <item></item></channel></rss>
    """.trimIndent()

    @Test
    fun readsRss() {
        val feed = parseFeed("https://a.example/rss", rss)!!
        assertEquals("Daily & Weekly", feed.title)
        assertEquals(2, feed.articles.size)
        val (first, second) = feed.articles
        assertEquals("First story", first.title)
        assertEquals("one", first.id)
        assertEquals("Short text", first.summary)
        assertEquals("<p>Long text</p><script>bad()</script>", first.html)
        assertEquals("https://a.example/p.jpg", first.image)
        assertEquals(1777887000000, first.time)
        assertEquals("https://a.example/q.png", second.image)
        assertEquals("Words", second.summary)
        assertEquals("https://a.example/2", second.id)
    }

    @Test
    fun readsAtom() {
        val feed = parseFeed(
            "https://b.example/atom",
            """<feed xmlns="http://www.w3.org/2005/Atom"><title>B</title><entry><id>x</id><title type="html">A &amp;amp; B</title><link rel="self" href="https://b.example/self"/><link rel="alternate" href="https://b.example/x"/><updated>2026-05-04T09:30:00Z</updated><content type="xhtml"><div>Hello <b>you</b></div></content></entry></feed>""",
        )!!
        val entry = feed.articles.single()
        assertEquals("A & B", entry.title)
        assertEquals("https://b.example/x", entry.link)
        assertEquals("<div>Hello <b>you</b></div>", entry.html)
        assertEquals(1777887000000, entry.time)
    }

    @Test
    fun refusesWhatIsNotAFeed() {
        assertNull(parseFeed("https://a.example", "<html><body>Hi</body></html>"))
        assertNull(parseFeed("https://a.example", "not xml"))
        assertNull(parseFeed("https://a.example", "<!DOCTYPE r [<!ENTITY a \"b\">]><rss><channel><title>&a;</title></channel></rss>"))
    }

    @Test
    fun findsTheFeedOfAWebsite() {
        val page = """<html><head><link rel="stylesheet" href="/a.css"><link rel="alternate" type="application/rss+xml" title="x" href="/feed?a=1&amp;b=2"></head></html>"""
        assertEquals("https://c.example/feed?a=1&b=2", findFeedLink(page, "https://c.example/news/"))
        assertNull(findFeedLink("<html></html>", "https://c.example"))
    }

    @Test
    fun addressesAlwaysUseASecureConnection() {
        assertEquals("https://d.example/rss", secureUrl(" http://d.example/rss "))
        assertEquals("https://d.example", secureUrl("d.example"))
        assertNull(secureUrl("file:///sdcard/a"))
        assertNull(secureUrl("javascript:alert(1)"))
        assertNull(secureUrl("two words"))
        assertNull(secureUrl(""))
    }

    @Test
    fun datesInTheUsualFormats() {
        assertEquals(1777887000000, feedTime("Mon, 04 May 2026 09:30:00 +0000"))
        assertEquals(1777887000000, feedTime("Mon, 04 May 2026 05:30:00 EDT"))
        assertEquals(1777887000000, feedTime("2026-05-04T11:30:00+02:00"))
        assertEquals(0, feedTime("yesterday"))
        assertEquals(0, feedTime(null))
    }

    @Test
    fun decodesOtherEncodings() {
        assertEquals("é", decodeFeed("<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?>é".toByteArray(Charsets.ISO_8859_1)).last().toString())
        assertEquals("a < b & c", plainText("<p>a &lt; b &amp; c</p>"))
    }
}
