package dev.tessera.launcher.search

data class Conversion(val from: String, val to: String)

object UnitConverter {
    private enum class Kind { Length, Mass, Volume, Speed, Data, Time, Temperature }

    private class Measure(val kind: Kind, val symbol: String, val factor: Double, vararg val names: String)

    private val measures = listOf(
        Measure(Kind.Length, "mm", 0.001, "mm", "millimetre", "millimeter"),
        Measure(Kind.Length, "cm", 0.01, "cm", "centimetre", "centimeter"),
        Measure(Kind.Length, "m", 1.0, "m", "metre", "meter"),
        Measure(Kind.Length, "km", 1000.0, "km", "kilometre", "kilometer"),
        Measure(Kind.Length, "in", 0.0254, "in", "inch", "inches"),
        Measure(Kind.Length, "ft", 0.3048, "ft", "foot", "feet"),
        Measure(Kind.Length, "yd", 0.9144, "yd", "yard"),
        Measure(Kind.Length, "mi", 1609.344, "mi", "mile"),
        Measure(Kind.Mass, "g", 0.001, "g", "gram"),
        Measure(Kind.Mass, "kg", 1.0, "kg", "kilo", "kilogram"),
        Measure(Kind.Mass, "oz", 0.028349523125, "oz", "ounce"),
        Measure(Kind.Mass, "lb", 0.45359237, "lb", "lbs", "pound"),
        Measure(Kind.Mass, "st", 6.35029318, "st", "stone"),
        Measure(Kind.Volume, "ml", 0.001, "ml", "millilitre", "milliliter"),
        Measure(Kind.Volume, "l", 1.0, "l", "litre", "liter"),
        Measure(Kind.Volume, "US cup", 0.2365882365, "cup"),
        Measure(Kind.Volume, "UK pint", 0.56826125, "pint"),
        Measure(Kind.Volume, "US gal", 3.785411784, "gal", "gallon"),
        Measure(Kind.Speed, "km/h", 1 / 3.6, "kph", "kmh", "km/h"),
        Measure(Kind.Speed, "mph", 0.44704, "mph"),
        Measure(Kind.Speed, "m/s", 1.0, "m/s", "mps"),
        Measure(Kind.Speed, "kn", 1852.0 / 3600, "knot", "kn"),
        Measure(Kind.Data, "KB", 1e3, "kb"),
        Measure(Kind.Data, "MB", 1e6, "mb"),
        Measure(Kind.Data, "GB", 1e9, "gb"),
        Measure(Kind.Data, "TB", 1e12, "tb"),
        Measure(Kind.Time, "s", 1.0, "s", "sec", "second"),
        Measure(Kind.Time, "min", 60.0, "min", "minute"),
        Measure(Kind.Time, "h", 3600.0, "h", "hr", "hour"),
        Measure(Kind.Time, "days", 86400.0, "day"),
        Measure(Kind.Time, "weeks", 604800.0, "week"),
        Measure(Kind.Temperature, "°C", 0.0, "c", "°c", "celsius"),
        Measure(Kind.Temperature, "°F", 0.0, "f", "°f", "fahrenheit"),
        Measure(Kind.Temperature, "K", 0.0, "k", "kelvin"),
    )

    private val byName = measures.flatMap { m -> m.names.map { it to m } }.toMap()
    private val pattern = Regex("(-?[0-9][0-9.,]*)\\s*([a-z°/]+)\\s+(?:to|in|as)\\s+([a-z°/]+)")

    fun convert(input: String): Conversion? {
        val match = pattern.matchEntire(input.trim().lowercase()) ?: return null
        val amount = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        val from = find(match.groupValues[2]) ?: return null
        val to = find(match.groupValues[3]) ?: return null
        if (from.kind != to.kind) return null
        val result = if (from.kind == Kind.Temperature) {
            fromCelsius(toCelsius(amount, from.symbol), to.symbol)
        } else {
            amount * from.factor / to.factor
        }
        return Conversion("${Calculator.format(amount)} ${from.symbol}", "${trim(result)} ${to.symbol}")
    }

    private fun find(name: String) = byName[name] ?: byName[name.removeSuffix("s")]

    private fun trim(value: Double): String {
        val scaled = java.math.BigDecimal(value).round(java.math.MathContext(6)).stripTrailingZeros()
        return scaled.toPlainString()
    }

    private fun toCelsius(value: Double, symbol: String) = when (symbol) {
        "°F" -> (value - 32) * 5 / 9
        "K" -> value - 273.15
        else -> value
    }

    private fun fromCelsius(value: Double, symbol: String) = when (symbol) {
        "°F" -> value * 9 / 5 + 32
        "K" -> value + 273.15
        else -> value
    }
}
