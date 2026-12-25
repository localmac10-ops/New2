package com.recipeatlas.domain

/** A need coming from a planned recipe, already scaled to planned servings. */
data class GroceryNeed(val ingredientId: String, val qty: Double?, val unit: MeasureUnit)

data class GroceryLine(
    val ingredientId: String,
    val aisle: String,
    /** Merged amount; null value = "as needed". */
    val amount: Amount,
    /** Amounts that could not be merged into [amount] (different, unconvertible units). */
    val extra: List<Amount> = emptyList(),
)

object GroceryMerger {
    val AISLE_ORDER = listOf(
        "produce", "herbs", "dairy", "eggs", "meat", "seafood", "bakery", "grains", "pulses", "spices",
        "oils", "condiments", "baking", "nuts", "frozen", "canned", "beverages", "international", "other",
    )

    /**
     * Merges needs per ingredient. Countable items stay in pieces when any need is in pieces;
     * liquids are shown in ml/l; everything else in g/kg. Unconvertible amounts are listed in [GroceryLine.extra].
     * Ingredients in [skip] (pantry/staples the user has) are left out.
     */
    fun merge(needs: List<GroceryNeed>, infos: Map<String, IngredientInfo>, skip: Set<String> = emptySet()): List<GroceryLine> {
        val out = mutableListOf<GroceryLine>()
        for ((id, group) in needs.groupBy { it.ingredientId }) {
            if (id in skip || id == "water") continue
            val info = infos[id]
            val aisle = info?.aisle ?: "other"
            val extra = mutableListOf<Amount>()
            var grams = 0.0
            var anyGrams = false
            var asNeeded = false
            val piecePer = info?.gramsPer?.get("piece")
            val usesPieces = group.any { it.unit == MeasureUnit.PIECE }
            for (n in group) {
                when {
                    n.unit == MeasureUnit.TO_TASTE || n.qty == null -> asNeeded = true
                    info != null && Units.grams(info, n.qty, n.unit) != null -> {
                        grams += Units.grams(info, n.qty, n.unit)!!
                        anyGrams = true
                    }
                    else -> extra += Amount(n.qty, n.unit.key)
                }
            }
            val amount = when {
                !anyGrams -> Amount(null, MeasureUnit.TO_TASTE.key)
                usesPieces && piecePer != null && piecePer > 0 -> Amount(roundUpHalf(grams / piecePer), MeasureUnit.PIECE.key)
                info?.tags?.contains("liquid") == true && Units.density(info) != null -> {
                    val ml = grams / Units.density(info)!!
                    if (ml >= 1000) Amount(ml / 1000.0, "l") else Amount(ml, "ml")
                }
                grams >= 1000 -> Amount(grams / 1000.0, "kg")
                else -> Amount(grams, "g")
            }
            if (!anyGrams && !asNeeded && extra.isNotEmpty()) {
                out += GroceryLine(id, aisle, extra.first(), extra.drop(1))
            } else {
                out += GroceryLine(id, aisle, amount, extra)
            }
        }
        return out.sortedWith(compareBy<GroceryLine>({ aisleRank(it.aisle) }, { infos[it.ingredientId]?.name ?: it.ingredientId }))
    }

    fun aisleRank(aisle: String): Int = AISLE_ORDER.indexOf(aisle).let { if (it < 0) AISLE_ORDER.size else it }

    private fun roundUpHalf(v: Double): Double = kotlin.math.ceil(v * 2 - 1e-9) / 2.0
}
