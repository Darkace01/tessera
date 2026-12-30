package dev.tessera.launcher.search

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.pow
import kotlin.math.sqrt

object Calculator {
    private val shape = Regex("[0-9.,+\\-*/x×÷^%() sqrtpi√π]+")

    fun evaluate(input: String): Double? {
        val text = input.lowercase().trim().removeSuffix("=").trim()
        if (text.length > 200 || !shape.matches(text)) return null
        if (text.none { it in "+-*/x×÷^%√" } && "sqrt" !in text) return null
        if (text.toDoubleOrNull() != null) return null
        val source = text.replace(",", "").replace('×', '*').replace('x', '*').replace('÷', '/')
            .replace("sqrt", "√").replace("pi", "π")
        return runCatching { Parser(source).parse() }.getOrNull()?.takeIf { it.isFinite() }
    }

    fun format(value: Double): String {
        val rounded = BigDecimal(value).round(MathContext(12)).stripTrailingZeros()
        val plain = rounded.toPlainString()
        return if (plain.length > 18) rounded.toString() else plain
    }

    private class Parser(private val source: String) {
        private var pos = 0

        fun parse(): Double {
            val value = sum()
            skip()
            require(pos == source.length)
            return value
        }

        private fun skip() {
            while (pos < source.length && source[pos] == ' ') pos++
        }

        private fun take(c: Char): Boolean {
            skip()
            if (pos < source.length && source[pos] == c) {
                pos++
                return true
            }
            return false
        }

        private fun sum(): Double {
            var left = product()
            while (true) {
                left = when {
                    take('+') -> left + term(left)
                    take('-') -> left - term(left)
                    else -> return left
                }
            }
        }

        private fun term(base: Double): Double {
            val value = product()
            return if (percent) base * value else value
        }

        private var percent = false

        private fun product(): Double {
            var left = unary()
            var single = percent
            while (true) {
                left = when {
                    take('*') -> left * unary()
                    take('/') -> left / unary()
                    else -> {
                        percent = single
                        return left
                    }
                }
                single = false
            }
        }

        private fun unary(): Double = when {
            take('-') -> -unary()
            take('+') -> unary()
            else -> power()
        }

        private fun power(): Double {
            val base = postfix()
            if (!take('^')) return base
            val exponent = unary()
            percent = false
            return base.pow(exponent)
        }

        private fun postfix(): Double {
            val value = atom()
            percent = take('%')
            return if (percent) value / 100 else value
        }

        private fun atom(): Double {
            if (take('√')) return sqrt(atom())
            if (take('π')) return Math.PI
            if (take('(')) {
                val value = sum()
                require(take(')'))
                return value
            }
            skip()
            val start = pos
            while (pos < source.length && (source[pos].isDigit() || source[pos] == '.')) pos++
            return source.substring(start, pos).toDouble()
        }
    }
}
