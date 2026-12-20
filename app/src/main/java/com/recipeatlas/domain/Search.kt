package com.recipeatlas.domain

import java.text.Normalizer

/** Lightweight data for listing, filtering and searching every recipe in memory. */
data class RecipeSummary(
    val id: String,
    val title: String,
    val country: String,
    val cuisine: String,
    val course: String,
    val totalMin: Int,
    val difficulty: Int,
    val spice: Int,
    val dietMask: Int,
    val tags: Set<String>,
    val seasons: Set<String>,
    val kcal: Double,
    val costInr: Double,
    val costUsd: Double,
    val ingredientIds: Set<String>,
    val isUser: Boolean = false,
    /** Extra searchable words: localized titles, ingredient names in all languages, cuisine/country names. */
    val keywords: String = "",
    val vessel: String = "plate",
    val colors: List<String> = emptyList(),
    val imagePath: String? = null,
) {
    // Normalised once when the catalog is built (off the main thread), so each keystroke only compares strings.
    val normTitle: String = TextNorm.norm(title)
    val titleTokens: List<String> = TextNorm.tokens(title)
    val normKeywords: String = TextNorm.norm(keywords + " " + tags.joinToString(" ") + " " + cuisine + " " + course)
    val keywordTokens: List<String> = normKeywords.split(' ')
}

data class SearchFilters(
    val diets: Set<Diet> = emptySet(),
    val courses: Set<String> = emptySet(),
    val countries: Set<String> = emptySet(),
    val maxMinutes: Int? = null,
    val maxDifficulty: Int? = null,
    val maxSpice: Int? = null,
    val excludeAllergenIngredients: Set<String> = emptySet(),
) {
    val isEmpty get() = this == SearchFilters()
}

object TextNorm {
    private val spaces = Regex("\\s+")
    private val nonWord = Regex("[^\\p{L}\\p{N}\\p{M}]+")

    /** Lowercase, strip Latin diacritics (but keep Indic vowel signs), collapse spaces. */
    fun norm(s: String): String {
        val lower = s.lowercase()
        val decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD)
        val sb = StringBuilder()
        var i = 0
        while (i < decomposed.length) {
            val c = decomposed[i]
            val isMark = Character.getType(c) == Character.NON_SPACING_MARK.toInt()
            // Only drop marks that follow a Latin base letter (é -> e); Indic matras must stay.
            val prev = if (sb.isNotEmpty()) sb[sb.length - 1] else ' '
            if (!(isMark && prev.code < 0x250)) sb.append(c)
            i++
        }
        return Normalizer.normalize(sb.toString(), Normalizer.Form.NFC).replace(spaces, " ").trim()
    }

    fun tokens(s: String): List<String> = norm(s).split(nonWord).filter { it.isNotEmpty() }
}

object RecipeSearch {
    fun filter(all: List<RecipeSummary>, f: SearchFilters): List<RecipeSummary> = all.filter { r ->
        Diet.matches(r.dietMask, f.diets) &&
            (f.courses.isEmpty() || r.course in f.courses) &&
            (f.countries.isEmpty() || r.country in f.countries) &&
            (f.maxMinutes == null || r.totalMin <= f.maxMinutes) &&
            (f.maxDifficulty == null || r.difficulty <= f.maxDifficulty) &&
            (f.maxSpice == null || r.spice <= f.maxSpice) &&
            r.ingredientIds.none { it in f.excludeAllergenIngredients }
    }

    /** Scores: title prefix > title word > keyword prefix > substring. All query tokens must match. */
    fun search(all: List<RecipeSummary>, query: String, f: SearchFilters = SearchFilters()): List<RecipeSummary> {
        val candidates = filter(all, f)
        val q = TextNorm.tokens(query)
        if (q.isEmpty()) return candidates.sortedBy { it.title }
        return candidates.mapNotNull { r ->
            val title = r.normTitle
            val titleTokens = r.titleTokens
            val kw = r.normKeywords
            val kwTokens = r.keywordTokens
            var score = 0
            for (t in q) {
                score += when {
                    title.startsWith(t) -> 100
                    titleTokens.any { it.startsWith(t) } -> 60
                    kwTokens.any { it.startsWith(t) } -> 25
                    title.contains(t) || kw.contains(t) -> 10
                    else -> return@mapNotNull null
                }
            }
            r to score
        }.sortedWith(compareByDescending<Pair<RecipeSummary, Int>> { it.second }.thenBy { it.first.title }).map { it.first }
    }

    /** Stable "dish of the day": same pick for everyone on a day, rotates daily. */
    fun dishOfDay(all: List<RecipeSummary>, epochDay: Long): RecipeSummary? {
        if (all.isEmpty()) return null
        val sorted = all.sortedBy { it.id }
        val idx = ((epochDay * 2654435761L) ushr 1).mod(sorted.size.toLong()).toInt()
        return sorted[idx]
    }
}
