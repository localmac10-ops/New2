package com.recipeatlas.domain

/**
 * Diet labels. "VEG" follows the Indian meaning (no meat, fish or egg);
 * EGGETARIAN allows eggs. Flags are stackable filters stored as a bitmask.
 */
enum class Diet(val bit: Int) {
    VEG(1 shl 0),
    EGGETARIAN(1 shl 1),
    VEGAN(1 shl 2),
    JAIN(1 shl 3),
    VRAT(1 shl 4),
    NO_PORK_ALCOHOL(1 shl 5),
    NO_BEEF(1 shl 6),
    GLUTEN_FREE(1 shl 7),
    DAIRY_FREE(1 shl 8),
    NUT_FREE(1 shl 9),
    EGG_FREE(1 shl 10);

    companion object {
        fun toMask(set: Set<Diet>): Int = set.fold(0) { acc, d -> acc or d.bit }
        fun fromMask(mask: Int): Set<Diet> = entries.filterTo(mutableSetOf()) { mask and it.bit != 0 }
        fun matches(recipeMask: Int, wanted: Set<Diet>): Boolean {
            val w = toMask(wanted)
            return recipeMask and w == w
        }
    }
}

data class RecipeAnalysis(
    val diets: Set<Diet>,
    val allergens: Set<String>,
    /** Allergens that only come from optional ingredients. */
    val optionalAllergens: Set<String>,
    val perServing: Nutrition,
    /** Ingredient ids whose amount could not be converted to grams (excluded from nutrition/cost). */
    val unknownAmounts: List<String>,
    val costInrPerServing: Double,
    val costUsdPerServing: Double,
)

object Analysis {
    private val MEAT = setOf("meat", "poultry", "fish", "seafood", "pork", "beef", "gelatin")

    fun diets(required: List<IngredientInfo>): Set<Diet> {
        val tags = required.flatMap { it.tags }.toSet()
        val allergens = required.flatMap { it.allergens }.toSet()
        val noMeat = tags.none { it in MEAT }
        val noEgg = "egg" !in tags && "egg" !in allergens
        val out = mutableSetOf<Diet>()
        if (noMeat) out += Diet.EGGETARIAN
        if (noMeat && noEgg) out += Diet.VEG
        if (noMeat && noEgg && "dairy" !in tags && "honey" !in tags && "dairy" !in allergens) out += Diet.VEGAN
        if (noMeat && noEgg && tags.none { it in setOf("honey", "root", "allium", "mushroom", "alcohol") }) out += Diet.JAIN
        if (required.isNotEmpty() && required.all { "vrat_ok" in it.tags }) out += Diet.VRAT
        if ("pork" !in tags && "alcohol" !in tags && "gelatin" !in tags) out += Diet.NO_PORK_ALCOHOL
        if ("beef" !in tags) out += Diet.NO_BEEF
        if ("gluten" !in allergens && "gluten" !in tags) out += Diet.GLUTEN_FREE
        if ("dairy" !in allergens && "dairy" !in tags) out += Diet.DAIRY_FREE
        if ("peanut" !in allergens && "tree_nut" !in allergens) out += Diet.NUT_FREE
        if (noEgg) out += Diet.EGG_FREE
        return out
    }

    /**
     * Full analysis. Ingredients absent from [infos] are treated as unknown: they block
     * every diet label (we cannot vouch for them) and are reported in unknownAmounts.
     */
    fun analyze(lines: List<RecipeLine>, infos: Map<String, IngredientInfo>, servings: Int): RecipeAnalysis {
        val required = lines.filterNot { it.optional }
        val missingInfo = required.any { it.ingredientId !in infos }
        val reqInfos = required.mapNotNull { infos[it.ingredientId] }
        val diets = if (missingInfo) emptySet() else diets(reqInfos)
        val allergens = reqInfos.flatMap { it.allergens }.toSortedSet()
        val optionalAllergens = lines.filter { it.optional }.mapNotNull { infos[it.ingredientId] }
            .flatMap { it.allergens }.filterNot { it in allergens }.toSortedSet()

        var total = Nutrition.ZERO
        var inr = 0.0
        var usd = 0.0
        val unknown = mutableListOf<String>()
        for (line in required) {
            val info = infos[line.ingredientId]
            val g = info?.let { Units.grams(it, line.qty, line.unit) }
            if (info == null || g == null) {
                unknown += line.ingredientId
                continue
            }
            total += info.nutrition * (g / 100.0)
            inr += info.priceInrPerKg * g / 1000.0
            usd += info.priceUsdPerKg * g / 1000.0
        }
        val s = servings.coerceAtLeast(1).toDouble()
        return RecipeAnalysis(
            diets = diets,
            allergens = allergens,
            optionalAllergens = optionalAllergens,
            perServing = total * (1.0 / s),
            unknownAmounts = unknown,
            costInrPerServing = inr / s,
            costUsdPerServing = usd / s,
        )
    }
}
