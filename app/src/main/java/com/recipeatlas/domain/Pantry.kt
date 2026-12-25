package com.recipeatlas.domain

data class PantryCandidate(val recipeId: String, val requiredIds: Set<String>)

data class PantryMatch(
    val recipeId: String,
    val missing: List<String>,
    /** Missing ingredients that a substitution can cover with what the user has. */
    val substitutable: List<String>,
    val have: Int,
    val total: Int,
) {
    val trulyMissing get() = missing.size - substitutable.size
}

object PantryMatcher {
    /**
     * Ranks recipes by how few required ingredients are missing.
     * @param have ingredient ids the user has (staples should already be added by caller if wanted)
     * @param mustInclude every result must use all of these (leftover remix)
     * @param substitutions ingredient id -> alternative sets of ingredient ids that can replace it
     * @param maxMissing drop recipes missing more than this many (after substitutions)
     */
    fun rank(
        candidates: List<PantryCandidate>,
        have: Set<String>,
        mustInclude: Set<String> = emptySet(),
        substitutions: Map<String, List<Set<String>>> = emptyMap(),
        maxMissing: Int = 3,
        ignore: Set<String> = setOf("water"),
    ): List<PantryMatch> = candidates.asSequence()
        .filter { c -> mustInclude.all { it in c.requiredIds } }
        .map { c ->
            val req = c.requiredIds - ignore
            val missing = req.filterNot { it in have }.sorted()
            val subs = missing.filter { m -> substitutions[m].orEmpty().any { opt -> opt.isNotEmpty() && opt.all { it in have } } }
            PantryMatch(c.recipeId, missing, subs, req.size - missing.size, req.size)
        }
        .filter { it.trulyMissing <= maxMissing && it.have > 0 }
        .sortedWith(
            compareBy<PantryMatch> { it.trulyMissing }
                .thenBy { it.missing.size }
                .thenByDescending { if (it.total == 0) 0.0 else it.have.toDouble() / it.total }
                .thenBy { it.recipeId },
        )
        .toList()
}
