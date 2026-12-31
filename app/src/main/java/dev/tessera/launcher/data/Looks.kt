package dev.tessera.launcher.data

import kotlinx.serialization.Serializable

val ICON_SIZES = 20..112
val CORNERS = 0..36
val GAPS = 0..16

@Serializable
data class Look(
    val name: String,
    val theme: ThemeMode = ThemeMode.System,
    val accent: Int = 0,
    val customAccent: Int? = null,
    val backdrop: Int? = null,
    val font: AppFont = AppFont.ChakraPetch,
    val textScale: Float = 1f,
    val iconStyle: IconStyle = IconStyle.Lines,
    val iconBackground: Boolean = false,
    val iconShape: IconShape = IconShape.Rounded,
    val iconSize: Int = 42,
    val showLabels: Boolean = true,
    val clockStyle: ClockStyle = ClockStyle.Digital,
    val drawerStyle: DrawerStyle = DrawerStyle.Card,
    val rainbowDrawers: Boolean = false,
    val drawerPosition: DrawerPosition = DrawerPosition.Top,
    val drawerSide: DrawerSide = DrawerSide.Left,
    val corners: Int = 20,
    val gap: Int = 3,
    val cardOpacity: Float = 0.94f,
    val drawerIconBackground: Boolean = false,
)

fun Settings.look(name: String) = Look(
    name, theme, accent, customAccent, backdrop, font, textScale, iconStyle, iconBackground, iconShape, iconSize, showLabels,
    clockStyle, drawerStyle, rainbowDrawers, drawerPosition, drawerSide, corners, gap, cardOpacity, drawerIconBackground,
)

fun Settings.wearing(look: Look) = copy(
    theme = look.theme,
    accent = look.accent,
    customAccent = look.customAccent,
    backdrop = look.backdrop,
    font = look.font,
    textScale = look.textScale.coerceIn(0.8f, 1.5f),
    iconStyle = look.iconStyle,
    iconBackground = look.iconBackground,
    iconShape = look.iconShape,
    iconSize = look.iconSize.coerceIn(ICON_SIZES),
    showLabels = look.showLabels,
    clockStyle = look.clockStyle,
    drawerStyle = look.drawerStyle,
    rainbowDrawers = look.rainbowDrawers,
    drawerPosition = look.drawerPosition,
    drawerSide = look.drawerSide,
    corners = look.corners.coerceIn(CORNERS),
    gap = look.gap.coerceIn(GAPS),
    cardOpacity = look.cardOpacity.coerceIn(0.2f, 1f),
    drawerIconBackground = look.drawerIconBackground,
)

fun Look.share(): String = "My Tessera look: " + LauncherJson.encodeToString(Look.serializer(), this)

fun readLook(text: String): Look? {
    val from = text.indexOf('{')
    val to = text.lastIndexOf('}')
    if (from < 0 || to < from || to - from > 4_000) return null
    return runCatching { LauncherJson.decodeFromString(Look.serializer(), text.substring(from, to + 1)) }.getOrNull()
        ?.let { it.copy(name = it.name.trim().take(40).ifEmpty { "Shared look" }) }
}

private const val OWN = -2

private fun ink(hex: Long) = hex.toInt()

val readyLooks = listOf(
    Look("Tessera"),
    Look("Quiet", theme = ThemeMode.Black, accent = 5, font = AppFont.System, drawerStyle = DrawerStyle.Plain, drawerPosition = DrawerPosition.Centre, gap = 6),
    Look("Paper", theme = ThemeMode.Light, accent = OWN, customAccent = ink(0xFF8A4B14), backdrop = ink(0xFFF1EEE6), font = AppFont.Serif, drawerStyle = DrawerStyle.Plain, corners = 4),
    Look("Signal", accent = OWN, customAccent = ink(0xFFFFFFFF), backdrop = ink(0xFFB92B21), font = AppFont.SpaceGrotesk, drawerStyle = DrawerStyle.Plain, drawerPosition = DrawerPosition.Centre),
    Look("Cobalt", accent = OWN, customAccent = ink(0xFFFFFFFF), backdrop = ink(0xFF2D27C4), font = AppFont.SpaceGrotesk, drawerStyle = DrawerStyle.Filled, corners = 28, gap = 4),
    Look("Lemon", theme = ThemeMode.Light, accent = OWN, customAccent = ink(0xFFF6D223), backdrop = ink(0xFFFFFFFF), font = AppFont.System, drawerStyle = DrawerStyle.Filled, corners = 28, gap = 4),
    Look("Rainbow", theme = ThemeMode.Light, accent = 1, backdrop = ink(0xFFFFFFFF), font = AppFont.System, drawerStyle = DrawerStyle.Filled, rainbowDrawers = true, corners = 24, gap = 0),
    Look("Console", theme = ThemeMode.Dark, accent = 0, font = AppFont.Monospace, iconStyle = IconStyle.Accent, iconBackground = true, iconShape = IconShape.Square, clockStyle = ClockStyle.Dots, corners = 0, gap = 1),
)
