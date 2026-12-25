package com.recipeatlas.domain

/** Units used in recipe content. Keys match content JSON and tools/content/build.py. */
enum class MeasureUnit(val key: String) {
    G("g"), KG("kg"), ML("ml"), L("l"), TSP("tsp"), TBSP("tbsp"), CUP("cup"),
    PIECE("piece"), PINCH("pinch"), TO_TASTE("to_taste"), SPRIG("sprig"), SLICE("slice"), HANDFUL("handful");

    val isMass get() = this == G || this == KG
    val isVolume get() = this == ML || this == L || this == TSP || this == TBSP || this == CUP
    val isCount get() = this == PIECE || this == SPRIG || this == SLICE || this == HANDFUL

    companion object {
        private val byKey = entries.associateBy { it.key }
        fun of(key: String): MeasureUnit? = byKey[key]
    }
}

/** Per 100 g, or per serving once computed. */
data class Nutrition(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
    val sugar: Double = 0.0,
    val sodiumMg: Double = 0.0,
) {
    operator fun plus(o: Nutrition) = Nutrition(
        kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat,
        fiber + o.fiber, sugar + o.sugar, sodiumMg + o.sodiumMg,
    )

    operator fun times(f: Double) = Nutrition(
        kcal * f, protein * f, carbs * f, fat * f, fiber * f, sugar * f, sodiumMg * f,
    )

    companion object {
        val ZERO = Nutrition()
    }
}

/** Everything the domain needs to know about one ingredient. */
data class IngredientInfo(
    val id: String,
    val name: String,
    val aisle: String = "other",
    val tags: Set<String> = emptySet(),
    val allergens: Set<String> = emptySet(),
    val nutrition: Nutrition = Nutrition.ZERO,
    val gramsPer: Map<String, Double> = emptyMap(),
    val priceInrPerKg: Double = 0.0,
    val priceUsdPerKg: Double = 0.0,
    val staple: Boolean = false,
    val aka: List<String> = emptyList(),
)

/** One ingredient line of a recipe. qty null means "as needed". */
data class RecipeLine(
    val ingredientId: String,
    val qty: Double?,
    val unit: MeasureUnit,
    val note: String? = null,
    val optional: Boolean = false,
    val group: String? = null,
)

enum class Currency { INR, USD }
