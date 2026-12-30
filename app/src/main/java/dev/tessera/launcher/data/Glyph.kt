package dev.tessera.launcher.data

import kotlinx.serialization.Serializable

@Serializable
enum class Glyph(val title: String, words: String = "") {
    Chat("Chat bubble", "social chat chats messages messaging friends talk"),
    Briefcase("Briefcase", "productivity work office business job"),
    Palette("Palette", "creativity art design draw creative"),
    Play("Play", "media video videos tv films movies streaming watch"),
    Music("Music", "music audio podcasts radio songs"),
    Coins("Coin", "finance money bank banking banks crypto budget investing"),
    Bag("Shopping bag", "shopping shops shop stores deals"),
    Plane("Paper plane", "travel trips holiday flights"),
    Heart("Heart", "health love family favourites dating"),
    Pulse("Pulse", "medical doctor wellbeing"),
    News("Newspaper", "news reading magazines articles"),
    Gamepad("Gamepad", "games game gaming play"),
    Gear("Gear", "tools utilities system settings admin"),
    Box("Box", "box other misc stuff archive"),
    Folder("Folder"),
    Star("Star", "best top starred important"),
    Home("House", "home house smart"),
    Book("Book", "books study learning school education bible"),
    Camera("Camera", "photos photo camera pictures photography"),
    Cup("Cup", "food drink coffee restaurants takeaway eating cooking"),
    Car("Car", "car driving transport cars taxi"),
    Rocket("Rocket", "projects startup launch new"),
    Bulb("Light bulb", "ideas notes"),
    Leaf("Leaf", "nature garden plants green calm"),
    Moon("Moon", "sleep night evening"),
    Bolt("Lightning", "quick fast energy daily power"),
    Globe("Globe", "web internet browsers world language languages"),
    Code("Code", "code dev development developer programming"),
    Lock("Padlock", "private security secret secure passwords"),
    Dumbbell("Dumbbell", "fitness gym sport sports workout exercise"),
    Bell("Bell", "alerts reminders"),
    Cap("Graduation cap", "university college courses student"),
    Paw("Paw", "pets animals dog cat"),
    Sun("Sun", "weather summer morning"),
    Cloud("Cloud", "cloud storage"),
    Rain("Rain"),
    Snow("Snowflake", "winter christmas"),
    Storm("Storm"),
    Fog("Fog");

    val words = words.split(' ').filter { it.isNotEmpty() }.toSet()
}

private val categoryGlyphs = mapOf(
    DrawerCategory.Social to Glyph.Chat,
    DrawerCategory.Productivity to Glyph.Briefcase,
    DrawerCategory.Creativity to Glyph.Palette,
    DrawerCategory.Media to Glyph.Play,
    DrawerCategory.Finance to Glyph.Coins,
    DrawerCategory.Shopping to Glyph.Bag,
    DrawerCategory.Travel to Glyph.Plane,
    DrawerCategory.Health to Glyph.Heart,
    DrawerCategory.News to Glyph.News,
    DrawerCategory.Games to Glyph.Gamepad,
    DrawerCategory.Tools to Glyph.Gear,
    DrawerCategory.Other to Glyph.Box,
)

val Drawer.shownGlyph: Glyph
    get() = glyph ?: guessGlyph(name) ?: categoryGlyphs.entries.firstOrNull { it.key.drawerId == id }?.value ?: Glyph.Folder

fun guessGlyph(name: String): Glyph? {
    val words = name.lowercase().split(Regex("[^\\p{L}]+"))
    return words.firstNotNullOfOrNull { word -> Glyph.entries.firstOrNull { word in it.words } }
}

fun weatherGlyph(code: Int, night: Boolean = false): Glyph = when (code) {
    0 -> if (night) Glyph.Moon else Glyph.Sun
    in 1..3 -> Glyph.Cloud
    45, 48 -> Glyph.Fog
    in 71..77, 85, 86 -> Glyph.Snow
    in 51..67, in 80..82 -> Glyph.Rain
    in 95..99 -> Glyph.Storm
    else -> Glyph.Cloud
}
