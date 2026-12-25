package com.recipeatlas.data.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Mirrors tools/content/build.py compile_pack(). Unknown keys are ignored for forward compatibility. */
@Serializable
data class Pack(
    val schema: Int,
    val packId: String,
    val version: Int,
    val title: String = "",
    val notes: String = "",
    val ingredients: List<PIngredient> = emptyList(),
    val countries: List<PCountry> = emptyList(),
    val cuisines: List<PCuisine> = emptyList(),
    val recipes: List<PRecipe> = emptyList(),
    val substitutions: List<PSubstitution> = emptyList(),
    val collections: List<PCollection> = emptyList(),
    val badges: List<PBadge> = emptyList(),
    val l10n: Map<String, PL10n> = emptyMap(),
)

@Serializable
data class PNutrition(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
    val sugar: Double = 0.0,
    @SerialName("sodium_mg") val sodiumMg: Double = 0.0,
)

@Serializable
data class PIngredient(
    val id: String,
    val name: String,
    val aisle: String = "other",
    val tags: List<String> = emptyList(),
    val allergens: List<String> = emptyList(),
    val aka: List<String> = emptyList(),
    val nutrition: PNutrition = PNutrition(),
    val gramsPer: Map<String, Double> = emptyMap(),
    val price: Map<String, Double> = emptyMap(),
    val staple: Boolean = false,
)

@Serializable
data class PCountry(
    val code: String,
    val name: String,
    val region: String,
    val lat: Double,
    val lon: Double,
    val story: String = "",
)

@Serializable
data class PCuisine(
    val id: String,
    val name: String,
    val country: String,
    val region: String? = null,
    val description: String = "",
)

@Serializable
data class PLine(
    val id: String,
    val qty: Double? = null,
    val unit: String,
    val note: String? = null,
    val optional: Boolean = false,
    val group: String? = null,
)

@Serializable
data class PStep(val text: String, val timerSec: Int? = null)

@Serializable
data class PArt(val vessel: String = "plate", val colors: List<String> = emptyList())

@Serializable
data class PRecipe(
    val id: String,
    val title: String,
    val country: String,
    val cuisine: String,
    val course: String,
    val description: String = "",
    val story: String = "",
    val servings: Int = 2,
    val prepMin: Int = 0,
    val cookMin: Int = 0,
    val difficulty: Int = 1,
    val spice: Int = 0,
    val tags: List<String> = emptyList(),
    val seasons: List<String> = emptyList(),
    val ingredients: List<PLine> = emptyList(),
    val steps: List<PStep> = emptyList(),
    val tips: List<String> = emptyList(),
    val art: PArt? = null,
    /** Path inside the pack's image folder, e.g. "images/butter-chicken.webp". */
    val image: String? = null,
)

@Serializable
data class PSubOption(val text: String, val uses: List<String> = emptyList())

@Serializable
data class PSubstitution(val id: String, @SerialName("for") val forId: String, val options: List<PSubOption>)

@Serializable
data class PWindow(val from: String, val to: String)

@Serializable
data class PCollection(
    val id: String,
    val title: String,
    val description: String = "",
    val recipes: List<String> = emptyList(),
    val window: PWindow? = null,
    /** Dated windows (YYYY-MM-DD) for festivals that move each year; [window] covers years not listed. */
    val dates: List<PWindow> = emptyList(),
)

@Serializable
data class PRule(val type: String, val n: Int, val region: String? = null, val diet: String? = null, val course: String? = null)

@Serializable
data class PBadge(val id: String, val title: String, val description: String, val icon: String = "emoji_events", val rule: PRule)

@Serializable
data class PL10nIngredient(val name: String? = null, val aka: List<String> = emptyList())

@Serializable
data class PL10nNamed(val name: String? = null, val story: String? = null, val description: String? = null)

@Serializable
data class PL10nRecipe(
    val title: String? = null,
    val description: String? = null,
    val story: String? = null,
    val steps: List<String>? = null,
    val tips: List<String>? = null,
)

@Serializable
data class PL10nTitled(val title: String? = null, val description: String? = null)

@Serializable
data class PL10nSub(val options: List<String> = emptyList())

@Serializable
data class PL10n(
    val ingredients: Map<String, PL10nIngredient> = emptyMap(),
    val countries: Map<String, PL10nNamed> = emptyMap(),
    val cuisines: Map<String, PL10nNamed> = emptyMap(),
    val recipes: Map<String, PL10nRecipe> = emptyMap(),
    val substitutions: Map<String, PL10nSub> = emptyMap(),
    val collections: Map<String, PL10nTitled> = emptyMap(),
    val badges: Map<String, PL10nTitled> = emptyMap(),
)

/** Remote update manifest at PACK_BASE_URL/manifest.json. */
@Serializable
data class Manifest(val schema: Int, val packs: List<ManifestPack> = emptyList())

@Serializable
data class ManifestPack(
    val id: String,
    val version: Int,
    val file: String,
    val sha256: String,
    val size: Long,
    val minApp: Int = 1,
    val title: String = "",
    val notes: String = "",
    /** "content" = gzip JSON pack; "images" = zip of `<recipeId>.webp` pictures (see ImageStore). */
    val kind: String = KIND_CONTENT,
) {
    companion object {
        const val KIND_CONTENT = "content"
        const val KIND_IMAGES = "images"
    }
}

val PackJson = Json {
    ignoreUnknownKeys = true
    isLenient = false
    explicitNulls = false
}
