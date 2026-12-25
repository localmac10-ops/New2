package com.recipeatlas.domain

data class DetectedTimer(val seconds: Int, val label: String, val start: Int, val end: Int)

/** Finds durations like "10 minutes", "1-2 hrs", "1 hour 30 minutes", "१० मिनट" in step text. */
object TimerDetector {
    private const val NUM = """(\d+(?:[.,]\d+)?|½|¼|¾|a|an|one|two|three|four|five|six|ten|fifteen|twenty|thirty)"""
    private const val SEC = """sec|secs|second|seconds|सेकंड|सेकेंड"""
    private const val MIN = """min|mins|minute|minutes|मिनट|मिनिट|मिनटों"""
    private const val HR = """h|hr|hrs|hour|hours|घंटा|घंटे|घण्टा|घण्टे"""

    private val single = Regex(
        """(?i)(?<![\p{L}\d])$NUM(?:\s*(?:-|–|to|से)\s*$NUM)?\s*($HR|$MIN|$SEC)(?![\p{L}])""",
    )

    private val words = mapOf(
        "a" to 1.0, "an" to 1.0, "one" to 1.0, "two" to 2.0, "three" to 3.0, "four" to 4.0, "five" to 5.0,
        "six" to 6.0, "ten" to 10.0, "fifteen" to 15.0, "twenty" to 20.0, "thirty" to 30.0,
        "½" to 0.5, "¼" to 0.25, "¾" to 0.75,
    )

    /** Converts Devanagari, Bengali, Gujarati, Gurmukhi, Tamil, Telugu, Kannada, Malayalam, Odia, Arabic-Indic digits to ASCII. */
    fun normalizeDigits(s: String): String {
        val zeros = intArrayOf(0x0966, 0x09E6, 0x0AE6, 0x0A66, 0x0BE6, 0x0C66, 0x0CE6, 0x0D66, 0x0B66, 0x0660, 0x06F0)
        val sb = StringBuilder(s.length)
        for (ch in s) {
            val c = ch.code
            val z = zeros.firstOrNull { c in it..it + 9 }
            sb.append(if (z != null) ('0' + (c - z)) else ch)
        }
        return sb.toString()
    }

    private fun num(token: String): Double? =
        words[token.lowercase()] ?: token.replace(',', '.').toDoubleOrNull()

    private fun unitSeconds(u: String): Int {
        val l = u.lowercase()
        return when {
            Regex("^($HR)$", RegexOption.IGNORE_CASE).matches(l) -> 3600
            Regex("^($MIN)$", RegexOption.IGNORE_CASE).matches(l) -> 60
            else -> 1
        }
    }

    fun detect(text: String): List<DetectedTimer> {
        val norm = normalizeDigits(text)
        val raw = single.findAll(norm).mapNotNull { m ->
            val a = num(m.groupValues[1]) ?: return@mapNotNull null
            // Use the lower bound of a range: check early, extend if needed.
            val secs = (a * unitSeconds(m.groupValues[3])).toInt()
            if (secs < 5 || secs > 48 * 3600) null
            else DetectedTimer(secs, text.substring(m.range.first, m.range.last + 1), m.range.first, m.range.last + 1)
        }.toList()
        // Merge "1 hour 30 minutes" into one timer.
        val merged = mutableListOf<DetectedTimer>()
        for (t in raw) {
            val prev = merged.lastOrNull()
            val gap = prev?.let { norm.substring(it.end, t.start) }
            if (prev != null && gap != null && gap.matches(Regex("""\s*(and|और)?\s*""", RegexOption.IGNORE_CASE)) && prev.seconds >= 60 && t.seconds < prev.seconds) {
                merged[merged.lastIndex] = DetectedTimer(prev.seconds + t.seconds, text.substring(prev.start, t.end), prev.start, t.end)
            } else {
                merged += t
            }
        }
        return merged
    }

    fun format(seconds: Int): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }
}
