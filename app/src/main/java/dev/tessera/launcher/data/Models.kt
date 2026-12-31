package dev.tessera.launcher.data

import dev.tessera.launcher.feeds.Article
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LauncherState(
    val version: Int = 1,
    val sortRules: Int = 0,
    val dockReady: Boolean = false,
    val onboarded: Boolean = false,
    val drawers: List<Drawer> = emptyList(),
    val favourites: List<String> = emptyList(),
    val appPrefs: Map<String, AppPrefs> = emptyMap(),
    val launches: Map<String, List<Int>> = emptyMap(),
    val cards: List<Card> = defaultCards(),
    val settings: Settings = Settings(),
    val focus: FocusState = FocusState(),
    val timer: TimerState = TimerState(),
    val shortcuts: List<PinnedShortcut> = emptyList(),
    val setupSeen: Boolean = false,
    val touring: Boolean = false,
    val scores: Map<String, Int> = emptyMap(),
    val looks: List<Look> = emptyList(),
    val feeds: List<FeedSource> = emptyList(),
    val readArticles: List<String> = emptyList(),
    val savedArticles: List<Article> = emptyList(),
    val pairs: List<AppPair> = emptyList(),
    val digest: Digest = Digest(),
) {
    val hiddenKeys: Set<String> by lazy { appPrefs.filterValues { it.hidden }.keys }
    val homeDrawers: List<Drawer> by lazy { drawers.filter { it.id != APP_BOX_ID || settings.showAppBox || it.locked } }
    val glyphs: Map<String, Glyph> by lazy { appPrefs.entries.mapNotNull { (key, prefs) -> prefs.glyph?.let { key to it } }.toMap() }
    val marks: Map<String, Mark> by lazy { appPrefs.entries.mapNotNull { (key, prefs) -> prefs.mark?.let { key to it } }.toMap() }
    val hiddenPackages: Set<String> by lazy { hiddenKeys.mapTo(HashSet(), ::packageOf) }
    val lockedPackages: Set<String> by lazy {
        val direct = appPrefs.filterValues { it.locked }.keys
        val viaDrawer = drawers.filter { it.locked }.flatMap { it.apps }
        (direct + viaDrawer).flatMapTo(HashSet(), ::packagesOf)
    }
    val limits: Map<String, Int> by lazy {
        appPrefs.entries.filter { it.value.limitMinutes > 0 }.associate { packageOf(it.key) to it.value.limitMinutes }
    }
    val pauses: Map<String, Int> by lazy {
        appPrefs.entries.filter { it.value.pauseSeconds > 0 }.associate { packageOf(it.key) to it.value.pauseSeconds }
    }
}

@Serializable
data class Drawer(
    val id: String,
    val name: String,
    val apps: List<String> = emptyList(),
    val collapsed: Boolean = false,
    val locked: Boolean = false,
    val glyph: Glyph? = null,
    val accent: Int? = null,
)

@Serializable
data class AppPrefs(
    val label: String? = null,
    val hidden: Boolean = false,
    val locked: Boolean = false,
    val limitMinutes: Int = 0,
    val glyph: Glyph? = null,
    val mark: Mark? = null,
    val size: TileSize = TileSize.Normal,
    val pauseSeconds: Int = 0,
)

@Serializable
enum class MarkStyle(val title: String) { Border("Border"), Filled("Background") }

@Serializable
data class Mark(val style: MarkStyle = MarkStyle.Border, val colour: Int? = null)

@Serializable
enum class Motion(val title: String) { Lively("Lively"), Gentle("Gentle"), Off("Off") }

@Serializable
enum class DrawerPosition(val title: String) { Top("Top"), Centre("Centre"), Bottom("Bottom") }

@Serializable
enum class DrawerSide(val title: String) { Left("Left"), Centre("Centre"), Right("Right") }

@Serializable
enum class ThemeMode { System, Dark, Black, Calm, Light, Sun }

@Serializable
enum class ClockStyle(val title: String) {
    Digital("Digital"), Bold("Bold"), Flip("Flip"), Words("Words"), Binary("Binary"), Progress("Day progress"), Analogue("Analogue"), Dots("Dots")
}

@Serializable
enum class HourFormat(val title: String) { System("System"), Twelve("12-hour"), TwentyFour("24-hour") }

@Serializable
data class PinnedShortcut(val packageName: String, val id: String, val userSerial: Long, val label: String)

@Serializable
enum class IconStyle(val title: String) { Lines("Black and white"), Accent("Primary colour"), Grey("Grey"), Colour("Colour") }

@Serializable
enum class IconShape(val title: String, val corner: Int) { Rounded("Rounded", 28), Circle("Circle", 50), Square("Square", 8) }

@Serializable
enum class AppFont(val title: String) {
    ChakraPetch("Chakra Petch"), Oxanium("Oxanium"), SpaceGrotesk("Space Grotesk"), System("System"), Serif("Serif"), Monospace("Monospace")
}

@Serializable
enum class SwipeDownAction { Search, Notifications, Nothing }

@Serializable
data class Place(val name: String, val latitude: Double, val longitude: Double)

@Serializable
data class Settings(
    val theme: ThemeMode = ThemeMode.System,
    val accent: Int = 0,
    val customAccent: Int? = null,
    val backdrop: Int? = null,
    val showWallpaper: Boolean = false,
    val wallpaperDim: Float = 0.6f,
    val iconStyle: IconStyle = IconStyle.Lines,
    val iconBackground: Boolean = false,
    val iconShape: IconShape = IconShape.Rounded,
    val font: AppFont = AppFont.ChakraPetch,
    val motion: Motion = Motion.Lively,
    val drawerPosition: DrawerPosition = DrawerPosition.Bottom,
    val drawerSide: DrawerSide = DrawerSide.Left,
    val showAppBox: Boolean = false,
    val appGrid: Boolean = false,
    val iconSize: Int = 42,
    val showLabels: Boolean = true,
    val showBadges: Boolean = true,
    val showUsage: Boolean = true,
    val showGlance: Boolean = true,
    val showSuggestions: Boolean = true,
    val suggestDocked: Boolean = false,
    val clockStyle: ClockStyle = ClockStyle.Digital,
    val hours: HourFormat = HourFormat.System,
    val showSeconds: Boolean = false,
    val textScale: Float = 1f,
    val hideStatusBar: Boolean = false,
    val goalMinutes: Int = 0,
    val iconPack: String? = null,
    val autoSort: Boolean = true,
    val fahrenheit: Boolean = false,
    val place: Place? = null,
    val swipeDown: SwipeDownAction = SwipeDownAction.Search,
    val swipeDownLeft: SwipeDownAction = SwipeDownAction.Notifications,
    val doubleTapToLock: Boolean = true,
    val haptics: Boolean = true,
    val hapticStrength: Float = 0.6f,
    val swipeUp: SwipeUpAction = SwipeUpAction.Apps,
    val closeOnLeave: Boolean = false,
    val liveTiles: Boolean = true,
    val drawerStyle: DrawerStyle = DrawerStyle.Card,
    val rainbowDrawers: Boolean = false,
    val drawerIconBackground: Boolean = false,
    val corners: Int = 20,
    val gap: Int = 3,
    val cardOpacity: Float = 0.94f,
    val backdropBlur: Int = 0,
) {
    fun pullDown(left: Boolean): SwipeDownAction = if (left) swipeDownLeft else swipeDown
    val touchStrength: Float get() = if (haptics) hapticStrength else 0f
    val cellWidth: Int get() = maxOf(iconSize + 16 + gap * 4, if (showLabels) 68 else 52)
    val dockIcon: Int get() = iconSize.coerceAtMost(72)
    val dockSlot: Int get() = maxOf(dockIcon + 8, 48)
}

@Serializable
data class TaskItem(
    val id: String,
    val text: String,
    val done: Boolean = false,
    val due: Long = 0,
    val repeat: Repeat = Repeat.Never,
    val reminded: Long = 0,
)

const val CARD_COLUMNS = 4

@Serializable
sealed interface Card {
    val id: String

    @Serializable
    @SerialName("clock")
    data class Clock(override val id: String) : Card

    @Serializable
    @SerialName("weather")
    data class Weather(override val id: String, val design: WeatherDesign = WeatherDesign.Detailed) : Card

    @Serializable
    @SerialName("calendar")
    data class Calendar(
        override val id: String,
        val design: CalendarDesign = CalendarDesign.List,
        val colour: EventColour = EventColour.Primary,
        val custom: Int? = null,
    ) : Card

    @Serializable
    @SerialName("news")
    data class News(override val id: String) : Card

    @Serializable
    @SerialName("media")
    data class Media(override val id: String) : Card

    @Serializable
    @SerialName("screentime")
    data class ScreenTime(override val id: String) : Card

    @Serializable
    @SerialName("timer")
    data class Timer(override val id: String) : Card

    @Serializable
    @SerialName("toggles")
    data class Toggles(override val id: String) : Card

    @Serializable
    @SerialName("shortcuts")
    data class Shortcuts(override val id: String) : Card

    @Serializable
    @SerialName("habits")
    data class Habits(override val id: String, val items: List<Habit> = emptyList()) : Card

    @Serializable
    @SerialName("breathe")
    data class Breathe(override val id: String) : Card

    @Serializable
    @SerialName("battery")
    data class Battery(override val id: String) : Card

    @Serializable
    @SerialName("arcade")
    data class Arcade(override val id: String) : Card

    @Serializable
    @SerialName("year")
    data class Year(override val id: String) : Card

    @Serializable
    @SerialName("review")
    data class Review(override val id: String) : Card

    @Serializable
    @SerialName("dice")
    data class Dice(override val id: String) : Card

    @Serializable
    @SerialName("note")
    data class Note(override val id: String, val text: String = "", val items: List<TaskItem> = emptyList()) : Card

    @Serializable
    @SerialName("tasks")
    data class Tasks(override val id: String, val items: List<TaskItem> = emptyList()) : Card

    @Serializable
    @SerialName("countdown")
    data class Countdown(override val id: String, val title: String, val epochDay: Long) : Card

    @Serializable
    @SerialName("widget")
    data class Widget(override val id: String, val appWidgetId: Int, val heightDp: Int, val columns: Int = CARD_COLUMNS) : Card
}

fun defaultCards(): List<Card> = listOf(
    Card.Clock("clock"),
    Card.Weather("weather"),
    Card.Media("media"),
    Card.Calendar("calendar"),
    Card.Tasks("tasks"),
    Card.Note("note"),
    Card.ScreenTime("screentime"),
)

fun packageOf(key: String) = key.substringBefore('/')

fun profileKeyOf(key: String) = packageOf(key) + "#" + key.substringAfterLast('#')

@Serializable
data class AppEntry(
    val key: String,
    val packageName: String,
    val className: String,
    val userSerial: Long,
    val label: String,
    val category: DrawerCategory,
    val isWork: Boolean = false,
) {
    val profileKey get() = "$packageName#$userSerial"
}

fun appKey(packageName: String, className: String, userSerial: Long) = "$packageName/$className#$userSerial"
