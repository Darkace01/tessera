package dev.tessera.launcher.search

import java.text.Normalizer

object AppMatcher {
    private val marks = Regex("\\p{Mn}+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")

    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(marks, "").lowercase().trim()

    fun score(query: String, label: String): Int {
        val q = normalize(query)
        val l = normalize(label)
        if (q.isEmpty()) return 0
        if (l == q) return 1000
        if (l.startsWith(q)) return 900 - (l.length - q.length).coerceAtMost(50)
        val words = l.split(separators).filter { it.isNotEmpty() }
        if (words.any { it.startsWith(q) }) return 800 - l.length.coerceAtMost(50)
        val acronym = acronym(label)
        if (q.length >= 2 && acronym.startsWith(q)) return 700
        if (q.length >= 2 && q in l) return 600 - l.length.coerceAtMost(50)
        if (q.length >= 3 && words.any { withinOneEdit(q, it.take(q.length)) || withinOneEdit(q, it) }) return 400
        if (q.length >= 3 && isSubsequence(q, l)) return 200
        return 0
    }

    private fun acronym(label: String): String = buildString {
        label.forEachIndexed { i, c ->
            val previous = label.getOrNull(i - 1)
            if (c.isLetterOrDigit() && (previous == null || !previous.isLetterOrDigit() || (c.isUpperCase() && previous.isLowerCase()))) {
                append(normalize(c.toString()))
            }
        }
    }

    private fun isSubsequence(q: String, l: String): Boolean {
        if (q[0] != l.firstOrNull()) return false
        var i = 0
        for (c in l) if (i < q.length && q[i] == c) i++
        return i == q.length
    }

    fun withinOneEdit(a: String, b: String): Boolean {
        if (a == b) return true
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        var i = 0
        while (i < minOf(a.length, b.length) && a[i] == b[i]) i++
        val restA = a.substring(i)
        val restB = b.substring(i)
        return when {
            a.length > b.length -> restA.drop(1) == restB
            b.length > a.length -> restB.drop(1) == restA
            restA.drop(1) == restB.drop(1) -> true
            else -> restA.length >= 2 && restA[0] == restB[1] && restA[1] == restB[0] && restA.drop(2) == restB.drop(2)
        }
    }
}
