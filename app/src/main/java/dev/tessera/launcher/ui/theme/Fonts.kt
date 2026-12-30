package dev.tessera.launcher.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import dev.tessera.launcher.R
import dev.tessera.launcher.data.AppFont

private val ChakraPetch = FontFamily(
    Font(R.font.chakra_petch_regular, FontWeight.Normal),
    Font(R.font.chakra_petch_medium, FontWeight.Medium),
    Font(R.font.chakra_petch_semibold, FontWeight.SemiBold),
)

private fun variable(id: Int, vararg weights: FontWeight) =
    FontFamily(weights.map { Font(id, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight))) })

private val Oxanium = variable(R.font.oxanium, FontWeight.Light, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold)
private val SpaceGrotesk = variable(R.font.space_grotesk, FontWeight.Light, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold)

val AppFont.family: FontFamily
    get() = when (this) {
        AppFont.ChakraPetch -> ChakraPetch
        AppFont.Oxanium -> Oxanium
        AppFont.SpaceGrotesk -> SpaceGrotesk
        AppFont.System -> FontFamily.Default
        AppFont.Serif -> FontFamily.Serif
        AppFont.Monospace -> FontFamily.Monospace
    }

fun Typography.withFont(family: FontFamily) = Typography(
    displayLarge.copy(fontFamily = family), displayMedium.copy(fontFamily = family), displaySmall.copy(fontFamily = family),
    headlineLarge.copy(fontFamily = family), headlineMedium.copy(fontFamily = family), headlineSmall.copy(fontFamily = family),
    titleLarge.copy(fontFamily = family), titleMedium.copy(fontFamily = family), titleSmall.copy(fontFamily = family),
    bodyLarge.copy(fontFamily = family), bodyMedium.copy(fontFamily = family), bodySmall.copy(fontFamily = family),
    labelLarge.copy(fontFamily = family), labelMedium.copy(fontFamily = family), labelSmall.copy(fontFamily = family),
)

fun Typography.scaledBy(scale: Float): Typography {
    if (scale == 1f) return this
    fun TextStyle.scaled() = copy(fontSize = fontSize * scale, lineHeight = lineHeight * scale)
    return Typography(
        displayLarge = displayLarge.scaled(),
        displayMedium = displayMedium.scaled(),
        displaySmall = displaySmall.scaled(),
        headlineLarge = headlineLarge.scaled(),
        headlineMedium = headlineMedium.scaled(),
        headlineSmall = headlineSmall.scaled(),
        titleLarge = titleLarge.scaled(),
        titleMedium = titleMedium.scaled(),
        titleSmall = titleSmall.scaled(),
        bodyLarge = bodyLarge.scaled(),
        bodyMedium = bodyMedium.scaled(),
        bodySmall = bodySmall.scaled(),
        labelLarge = labelLarge.scaled(),
        labelMedium = labelMedium.scaled(),
        labelSmall = labelSmall.scaled(),
    )
}
