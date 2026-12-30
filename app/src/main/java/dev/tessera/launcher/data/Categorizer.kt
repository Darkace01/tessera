package dev.tessera.launcher.data

import kotlinx.serialization.Serializable

@Serializable
enum class DrawerCategory(val title: String) {
    Social("Social"),
    Productivity("Productivity"),
    Creativity("Creativity"),
    Media("Media"),
    Finance("Finance"),
    Shopping("Shopping"),
    Travel("Travel"),
    Health("Health"),
    News("News"),
    Games("Games"),
    Tools("Tools"),
    Other("App box"),
}

object Categorizer {
    private const val GAME = 0
    private const val AUDIO = 1
    private const val VIDEO = 2
    private const val IMAGE = 3
    private const val SOCIAL = 4
    private const val NEWS = 5
    private const val MAPS = 6
    private const val PRODUCTIVITY = 7

    private val packages = mapOf(
        "com.android.vending" to DrawerCategory.Tools,
        "com.sec.android.app.samsungapps" to DrawerCategory.Tools,
        "com.google.android.play.games" to DrawerCategory.Games,
        "com.scee.psxandroid" to DrawerCategory.Games,
        "com.yoyowallet.caffenero" to DrawerCategory.Shopping,
        "com.amazon.kindle" to DrawerCategory.Media,
    )

    private class Rule(val category: DrawerCategory, words: String, stems: String = "") {
        private val words = words.split(' ').toSet()
        private val stems = stems.split(' ').filter { it.isNotEmpty() }

        fun matches(tokens: Set<String>) = tokens.any { token -> token in words || stems.any { it in token } }
    }

    private val rules = listOf(
        Rule(
            DrawerCategory.Finance,
            "wallet pay paypal money invest crypto coinbase binance monzo revolut starling wise walletnfcrel spay budget tax hmrc " +
                "opay kuda abegapp cowrywise piggyvest pension",
            "bank finance trading blockchain",
        ),
        Rule(
            DrawerCategory.Shopping,
            "shop shopping store mshop ebay etsy vinted market deliveroo ubereats justeat grocery tesco lidl lidlplus aldi " +
                "jumia temu myunidays unidays",
        ),
        Rule(
            DrawerCategory.Health,
            "health shealth healthdata shealthmonitor fit gym thegymgroup workout strava fitbit meditation calm headspace sleep " +
                "medical nhs nhsonline vitality",
            "fitness",
        ),
        Rule(
            DrawerCategory.Travel,
            "maps travel uber ubercab bolt taxi transit citymapper airbnb booking flight airline rail train bus flixbus tfl gotfl",
        ),
        Rule(
            DrawerCategory.Social,
            "whatsapp telegram messaging messenger signal securesms discord instagram facebook katana orca twitter snapchat tiktok " +
                "musically reddit linkedin pinterest dialer contacts chat threads",
        ),
        Rule(
            DrawerCategory.Creativity,
            "photos photo gallery gallery3d lightroom canva draw paint snapseed capcut editor sketchbook penup",
            "camera",
        ),
        Rule(
            DrawerCategory.Media,
            "music spotify youtube netflix video videos player iplayer podcast podcasts audible tv tvplus radio soundcloud mixlr",
        ),
        Rule(DrawerCategory.News, "news magazines guardian bbc economist feedly substack theathletic premierleague"),
        Rule(DrawerCategory.Games, "game games gamehome playstation"),
        Rule(
            DrawerCategory.Productivity,
            "calendar gmail gm mail outlook docs sheets slides drive keep notes notion office teams slack zoom meet meetings " +
                "tasks todoist trello asana word excel",
        ),
        Rule(
            DrawerCategory.Tools,
            "settings deskclock clock clockpackage files myfiles documentsui filemanager vending chrome emmx firefox opera " +
                "duckduckgo vivaldi vpn authenticator googlequicksearchbox translate recorder voicenote safetyhub weather compass " +
                "termux goodlock scloud",
            "browser calculator vpn",
        ),
    )

    fun categorize(packageName: String, label: String, systemCategory: Int): DrawerCategory {
        packages[packageName]?.let { return it }
        when (systemCategory) {
            GAME -> return DrawerCategory.Games
            AUDIO, VIDEO -> return DrawerCategory.Media
            IMAGE -> return DrawerCategory.Creativity
            NEWS -> return DrawerCategory.News
        }
        val packageTokens = packageName.lowercase().split('.', '_').filterNot { it in publishers }
        val labelTokens = label.lowercase().split(' ', '-', '.', '\u00a0')
        val tokens = (packageTokens + labelTokens).toSet()
        rules.firstOrNull { it.matches(tokens) }?.let { return it.category }
        return when (systemCategory) {
            SOCIAL -> DrawerCategory.Social
            MAPS -> DrawerCategory.Travel
            PRODUCTIVITY -> DrawerCategory.Productivity
            else -> DrawerCategory.Other
        }
    }

    private val publishers = setOf("facebook", "amazon", "netflix")
}
