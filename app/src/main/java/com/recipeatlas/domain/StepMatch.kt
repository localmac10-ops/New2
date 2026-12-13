package com.recipeatlas.domain

object StepMatch {
    /**
     * Ingredients mentioned in a step. [names] maps ingredient id to the names it can appear as
     * (display name, English name, aliases). Longest names are tried first so "green chili" wins over "chili".
     */
    fun ingredientsIn(step: String, lines: List<RecipeLine>, names: Map<String, List<String>>): List<RecipeLine> {
        val text = " " + TextNorm.norm(step) + " "
        val ids = lines.map { it.ingredientId }.toSet()
        val candidates = ids.flatMap { id -> names[id].orEmpty().map { id to TextNorm.norm(it) } }
            .filter { it.second.length >= 3 }
            .sortedByDescending { it.second.length }
        val found = linkedSetOf<String>()
        var remaining = text
        for ((id, n) in candidates) {
            if (id in found) continue
            val re = Regex("""(?<![\p{L}])${Regex.escape(n)}(?:es|s)?(?![\p{L}])""")
            if (re.containsMatchIn(remaining)) {
                found += id
                remaining = re.replace(remaining, " ")
            }
        }
        return lines.filter { it.ingredientId in found }
    }
}
