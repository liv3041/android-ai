package io.example.androidai

data class Roast(val roast: String, val fix: String, val score: Int)

// Labels are case-sensitive so Kotlin code such as "score: Int" is not mistaken for one.
// Optional * and # allow for replies that use Markdown, such as "**Roast:** ...".
private val roastLabel = Regex("""^[\s*#]*Roast:[\s*]*""")
private val fixLabel = Regex("""^[\s*#]*Fix:[\s*]*""")
private val scoreLabel = Regex("""^[\s*#]*Score:[\s*]*(\d+)""")

/** Returns null when a label is missing or empty, so the caller can show the plain reply. */
fun parseRoast(reply: String): Roast? {
    val lines = reply.lines()
    val roastAt = lines.indexOfFirst { roastLabel.containsMatchIn(it) }
    val fixAt = lines.indexOfFirst { fixLabel.containsMatchIn(it) }
    val scoreAt = lines.indexOfLast { scoreLabel.containsMatchIn(it) }
    if (roastAt < 0 || fixAt <= roastAt || scoreAt <= fixAt) return null

    val roast = lines.subList(roastAt, fixAt)
        .joinToString(" ") { it.replace(roastLabel, "").trim() }
        .trim(' ', '*')
    val fix = lines.subList(fixAt, scoreAt)
        .mapIndexed { i, line -> if (i == 0) line.replace(fixLabel, "") else line }
        .filterNot { it.trimStart().startsWith("```") }
        .dropWhile { it.isBlank() }
        .joinToString("\n")
        .trimEnd()
        .removeSurrounding("`")
    val score = scoreLabel.find(lines[scoreAt])?.groupValues?.get(1)?.toIntOrNull()

    if (roast.isEmpty() || fix.isEmpty() || score == null) return null
    return Roast(roast, fix, score.coerceIn(0, 10))
}
