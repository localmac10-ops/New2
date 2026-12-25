package com.recipeatlas.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

private fun ing(
    id: String,
    tags: Set<String> = emptySet(),
    allergens: Set<String> = emptySet(),
    gramsPer: Map<String, Double> = emptyMap(),
    nutrition: Nutrition = Nutrition.ZERO,
    inr: Double = 0.0,
    aisle: String = "other",
) = IngredientInfo(id, id, aisle, tags, allergens, nutrition, gramsPer, inr, inr / 80, false)

class UnitsTest {
    private val flour = ing("flour", gramsPer = mapOf("cup" to 120.0))
    private val milk = ing("milk", tags = setOf("liquid", "dairy"), gramsPer = mapOf("ml" to 1.03))
    private val egg = ing("egg", tags = setOf("egg", "whole"), gramsPer = mapOf("piece" to 50.0))

    @Test fun gramsFromCupDensity() {
        assertEquals(120.0, Units.gramsPerUnit(flour, MeasureUnit.CUP)!!, 1e-9)
        assertEquals(7.5, Units.gramsPerUnit(flour, MeasureUnit.TBSP)!!, 1e-9)
        assertEquals(2.5, Units.gramsPerUnit(flour, MeasureUnit.TSP)!!, 1e-9)
    }

    @Test fun gramsFromMlDensity() {
        assertEquals(247.2, Units.gramsPerUnit(milk, MeasureUnit.CUP)!!, 1e-6)
    }

    @Test fun countNeedsExplicitGrams() {
        assertNull(Units.gramsPerUnit(flour, MeasureUnit.PIECE))
        assertEquals(50.0, Units.gramsPerUnit(egg, MeasureUnit.PIECE)!!, 1e-9)
    }

    @Test fun specialUnits() {
        assertEquals(0.0, Units.grams(flour, 1.0, MeasureUnit.TO_TASTE)!!, 0.0)
        assertEquals(0.6, Units.grams(flour, 2.0, MeasureUnit.PINCH)!!, 1e-9)
    }

    @Test fun scaling() {
        assertEquals(3.0, Measure.scale(2.0, 4, 6)!!, 1e-9)
        assertNull(Measure.scale(null, 4, 6))
    }

    @Test fun fractionFormatting() {
        assertEquals("1 ½", Measure.formatNumber(1.4999, "cup"))
        assertEquals("⅓", Measure.formatNumber(0.33, "cup"))
        assertEquals("2", Measure.formatNumber(1.97, "tsp"))
        assertEquals("¾", Measure.formatNumber(0.75, "tbsp"))
        assertEquals("1 ½", Measure.formatNumber(1.4, "piece"))
        assertEquals("2", Measure.formatNumber(1.5, "piece", whole = true))
        assertEquals("1", Measure.formatNumber(0.2, "piece", whole = true))
    }

    @Test fun gramRounding() {
        assertEquals("450", Measure.formatNumber(453.0, "g"))
        assertEquals("120", Measure.formatNumber(121.0, "g"))
        assertEquals("7.5", Measure.formatNumber(7.4, "g"))
        assertEquals("1.25", Measure.formatNumber(1.25, "kg"))
    }

    @Test fun metricConvertsFlourCupsToGrams() {
        val a = Measure.convert(flour, 2.0, MeasureUnit.CUP, UnitSystem.METRIC)
        assertEquals("g", a.unitKey)
        assertEquals(240.0, a.value!!, 1e-9)
    }

    @Test fun metricKeepsLiquidCupsAsMl() {
        val a = Measure.convert(milk, 1.0, MeasureUnit.CUP, UnitSystem.METRIC)
        assertEquals(Amount(240.0, "ml"), a)
    }

    @Test fun usConvertsGrams() {
        assertEquals("oz", Measure.convert(flour, 100.0, MeasureUnit.G, UnitSystem.US).unitKey)
        assertEquals("lb", Measure.convert(flour, 1.0, MeasureUnit.KG, UnitSystem.US).unitKey)
        assertEquals("cup", Measure.convert(milk, 500.0, MeasureUnit.ML, UnitSystem.US).unitKey)
    }

    @Test fun originalUnchanged() {
        assertEquals(Amount(2.0, "cup"), Measure.convert(flour, 2.0, MeasureUnit.CUP, UnitSystem.ORIGINAL))
    }
}

class AnalysisTest {
    private val chicken = ing("chicken", tags = setOf("meat", "poultry"))
    private val onion = ing("onion", tags = setOf("root", "allium", "vegetable"), gramsPer = mapOf("piece" to 110.0),
        nutrition = Nutrition(kcal = 40.0, carbs = 9.0), inr = 40.0)
    private val potato = ing("potato", tags = setOf("root", "vrat_ok"), gramsPer = mapOf("piece" to 150.0))
    private val paneer = ing("paneer", tags = setOf("dairy", "vrat_ok"), allergens = setOf("dairy"))
    private val tomato = ing("tomato", tags = setOf("vegetable"), gramsPer = mapOf("piece" to 120.0))
    private val egg = ing("egg", tags = setOf("egg"), allergens = setOf("egg"))
    private val wheat = ing("atta", tags = setOf("grain", "gluten"), allergens = setOf("gluten"))
    private val rockSalt = ing("rock_salt", tags = setOf("vrat_ok"))

    @Test fun meatIsNotVeg() {
        val d = Analysis.diets(listOf(chicken, onion))
        assertFalse(Diet.VEG in d); assertFalse(Diet.EGGETARIAN in d); assertTrue(Diet.NO_BEEF in d)
    }

    @Test fun eggIsEggetarianNotVeg() {
        val d = Analysis.diets(listOf(egg, tomato))
        assertTrue(Diet.EGGETARIAN in d); assertFalse(Diet.VEG in d); assertFalse(Diet.EGG_FREE in d)
    }

    @Test fun jainExcludesRootAndAllium() {
        assertFalse(Diet.JAIN in Analysis.diets(listOf(onion, tomato)))
        assertTrue(Diet.JAIN in Analysis.diets(listOf(paneer, tomato)))
    }

    @Test fun vratNeedsAllVratOk() {
        assertTrue(Diet.VRAT in Analysis.diets(listOf(potato, paneer, rockSalt)))
        assertFalse(Diet.VRAT in Analysis.diets(listOf(potato, wheat)))
    }

    @Test fun veganExcludesDairy() {
        assertFalse(Diet.VEGAN in Analysis.diets(listOf(paneer)))
        assertTrue(Diet.VEGAN in Analysis.diets(listOf(tomato, onion)))
    }

    @Test fun glutenFree() {
        assertFalse(Diet.GLUTEN_FREE in Analysis.diets(listOf(wheat)))
    }

    @Test fun optionalIngredientsIgnoredForDiet() {
        val infos = listOf(paneer, tomato, chicken).associateBy { it.id }
        val lines = listOf(
            RecipeLine("tomato", 2.0, MeasureUnit.PIECE),
            RecipeLine("paneer", 200.0, MeasureUnit.G),
            RecipeLine("chicken", 100.0, MeasureUnit.G, optional = true),
        )
        val a = Analysis.analyze(lines, infos, 2)
        assertTrue(Diet.VEG in a.diets)
    }

    @Test fun unknownIngredientBlocksDietLabels() {
        val a = Analysis.analyze(listOf(RecipeLine("mystery", 1.0, MeasureUnit.G)), emptyMap(), 1)
        assertTrue(a.diets.isEmpty())
        assertEquals(listOf("mystery"), a.unknownAmounts)
    }

    @Test fun nutritionAndCostPerServing() {
        val infos = mapOf("onion" to onion)
        val a = Analysis.analyze(listOf(RecipeLine("onion", 2.0, MeasureUnit.PIECE)), infos, 2)
        // 220 g onion -> 88 kcal total -> 44 per serving
        assertEquals(44.0, a.perServing.kcal, 1e-6)
        // 220 g at 40 INR/kg = 8.8 INR -> 4.4 per serving
        assertEquals(4.4, a.costInrPerServing, 1e-6)
    }

    @Test fun maskRoundTrip() {
        val s = setOf(Diet.VEG, Diet.JAIN, Diet.NUT_FREE)
        assertEquals(s, Diet.fromMask(Diet.toMask(s)))
        assertTrue(Diet.matches(Diet.toMask(s), setOf(Diet.VEG)))
        assertFalse(Diet.matches(Diet.toMask(s), setOf(Diet.VEGAN)))
    }
}

class TimerDetectorTest {
    @Test fun simpleMinutes() {
        val t = TimerDetector.detect("Simmer for 10 minutes until thick.")
        assertEquals(1, t.size); assertEquals(600, t[0].seconds); assertEquals("10 minutes", t[0].label)
    }

    @Test fun rangeUsesLowerBound() {
        assertEquals(3600, TimerDetector.detect("Bake 1-2 hrs").single().seconds)
        assertEquals(480, TimerDetector.detect("cook 8 to 10 mins").single().seconds)
    }

    @Test fun combinedHourMinutes() {
        assertEquals(5400, TimerDetector.detect("Braise 1 hour 30 minutes.").single().seconds)
    }

    @Test fun hindiDigitsAndUnits() {
        assertEquals(600, TimerDetector.detect("धीमी आँच पर १० मिनट पकाएँ").single().seconds)
    }

    @Test fun wordNumbers() {
        assertEquals(30, TimerDetector.detect("Stir for thirty seconds").single().seconds)
    }

    @Test fun ignoresNonDurations() {
        assertTrue(TimerDetector.detect("Add 2 minced onions and 10 g salt").isEmpty())
    }

    @Test fun format() {
        assertEquals("5:00", TimerDetector.format(300)); assertEquals("1:01:05", TimerDetector.format(3665))
    }
}

class PantryTest {
    private val c = listOf(
        PantryCandidate("dal", setOf("toor_dal", "turmeric", "salt", "water")),
        PantryCandidate("omelette", setOf("egg", "onion", "salt")),
        PantryCandidate("pulao", setOf("rice", "peas", "ghee", "salt")),
    )

    @Test fun ranksByMissing() {
        val r = PantryMatcher.rank(c, setOf("egg", "onion", "salt", "toor_dal"))
        assertEquals("omelette", r.first().recipeId)
        assertEquals(0, r.first().missing.size)
        assertEquals(listOf("turmeric"), r.first { it.recipeId == "dal" }.missing)
    }

    @Test fun waterIgnored() {
        val r = PantryMatcher.rank(c, setOf("toor_dal", "turmeric", "salt"))
        assertEquals(0, r.first { it.recipeId == "dal" }.missing.size)
    }

    @Test fun mustIncludeForLeftovers() {
        val r = PantryMatcher.rank(c, setOf("rice", "salt"), mustInclude = setOf("rice"))
        assertEquals(listOf("pulao"), r.map { it.recipeId })
    }

    @Test fun substitutionsReducePenalty() {
        val r = PantryMatcher.rank(c, setOf("rice", "peas", "butter", "salt"), substitutions = mapOf("ghee" to listOf(setOf("butter"))))
        val p = r.first { it.recipeId == "pulao" }
        assertEquals(listOf("ghee"), p.substitutable); assertEquals(0, p.trulyMissing)
    }

    @Test fun maxMissingDropsFarRecipes() {
        val r = PantryMatcher.rank(c, setOf("salt"), maxMissing = 1)
        assertTrue(r.isEmpty())
    }
}

class GroceryTest {
    private val onion = ing("onion", gramsPer = mapOf("piece" to 110.0), aisle = "produce")
    private val milk = ing("milk", tags = setOf("liquid"), gramsPer = mapOf("ml" to 1.0), aisle = "dairy")
    private val rice = ing("rice", gramsPer = mapOf("cup" to 200.0), aisle = "grains")
    private val infos = listOf(onion, milk, rice).associateBy { it.id }

    @Test fun mergesPiecesAndGrams() {
        val l = GroceryMerger.merge(listOf(GroceryNeed("onion", 2.0, MeasureUnit.PIECE), GroceryNeed("onion", 110.0, MeasureUnit.G)), infos)
        assertEquals(Amount(3.0, "piece"), l.single().amount)
    }

    @Test fun liquidsInMl() {
        val l = GroceryMerger.merge(listOf(GroceryNeed("milk", 1.0, MeasureUnit.CUP), GroceryNeed("milk", 1.0, MeasureUnit.L)), infos)
        assertEquals("l", l.single().amount.unitKey); assertEquals(1.24, l.single().amount.value!!, 1e-9)
    }

    @Test fun sortedByAisleAndSkipsPantry() {
        val l = GroceryMerger.merge(
            listOf(GroceryNeed("rice", 1.0, MeasureUnit.CUP), GroceryNeed("onion", 1.0, MeasureUnit.PIECE), GroceryNeed("milk", 100.0, MeasureUnit.ML)),
            infos, skip = setOf("milk"),
        )
        assertEquals(listOf("onion", "rice"), l.map { it.ingredientId })
    }

    @Test fun toTasteIsAsNeeded() {
        val l = GroceryMerger.merge(listOf(GroceryNeed("rice", null, MeasureUnit.TO_TASTE)), infos)
        assertNull(l.single().amount.value)
    }

    @Test fun unknownIngredientKept() {
        val l = GroceryMerger.merge(listOf(GroceryNeed("saffron", 1.0, MeasureUnit.PINCH)), infos)
        assertEquals(Amount(1.0, "pinch"), l.single().amount)
    }
}

class PassportTest {
    private val today = LocalDate.of(2026, 12, 13)
    private fun ev(country: String, daysAgo: Long, region: String = "Asia") =
        CookEvent("r$country$daysAgo", country, "c$country", region, today.minusDays(daysAgo), Diet.VEG.bit, "main")

    @Test fun streaks() {
        val days = setOf(today, today.minusDays(1), today.minusDays(2), today.minusDays(5), today.minusDays(6))
        assertEquals(3, Passport.currentStreak(days, today))
        assertEquals(3, Passport.bestStreak(days))
        assertEquals(2, Passport.currentStreak(setOf(today.minusDays(1), today.minusDays(2)), today))
        assertEquals(0, Passport.currentStreak(setOf(today.minusDays(3)), today))
    }

    @Test fun badgeProgress() {
        val s = Passport.stats(listOf(ev("IN", 0), ev("JP", 1), ev("IT", 2, "Europe"), ev("IN", 3)), today)
        val badges = listOf(
            BadgeDef("c3", "t", "d", "public", BadgeRule("countries", 3)),
            BadgeDef("asia", "t", "d", "public", BadgeRule("region", 3, "Asia")),
            BadgeDef("veg", "t", "d", "eco", BadgeRule("diet", 4, "veg")),
        )
        val p = Passport.progress(badges, s, 0, 0)
        assertTrue(p[0].earned); assertEquals(2, p[1].current); assertTrue(p[2].earned)
    }

    @Test fun quizHasFourOptionsWithCorrectAnswer() {
        val items = listOf("IN", "JP", "IT", "MX", "TH").mapIndexed { i, c -> QuizItem("r$i", "Dish $i", c, "Country $c", "Cuisine $c") }
        val qs = QuizGenerator.generate(items, 6, 42)
        assertTrue(qs.isNotEmpty())
        for (q in qs) {
            assertEquals(4, q.options.size); assertEquals(4, q.options.distinct().size)
            val item = items.first { it.recipeId == q.recipeId }
            val expected = when (q.kind) {
                QuizKind.DISH_TO_COUNTRY -> item.countryName
                QuizKind.COUNTRY_TO_DISH -> item.title
                QuizKind.DISH_TO_CUISINE -> item.cuisineName
            }
            assertEquals(expected, q.options[q.answerIndex])
        }
        assertEquals(qs, QuizGenerator.generate(items, 6, 42))
    }
}

class SearchTest {
    private fun s(id: String, title: String, kw: String = "", mask: Int = 0, min: Int = 30, course: String = "main") =
        RecipeSummary(id, title, "IN", "punjabi", course, min, 1, 1, mask, emptySet(), emptySet(), 0.0, 0.0, 0.0, emptySet(), keywords = kw)

    private val all = listOf(
        s("dal-makhani", "Dal Makhani", "urad rajma butter दाल", Diet.VEG.bit),
        s("butter-chicken", "Butter Chicken", "murgh makhani", 0),
        s("creme-brulee", "Crème brûlée", "dessert", Diet.VEG.bit, course = "dessert"),
        s("jeera-rice", "Jeera Rice", "cumin जीरा", Diet.VEG.bit or Diet.VEGAN.bit, 20),
    )

    @Test fun titlePrefixRanksFirst() {
        assertEquals(listOf("butter-chicken", "dal-makhani"), RecipeSearch.search(all, "butter").map { it.id })
    }

    @Test fun diacriticsFolded() {
        assertEquals("creme-brulee", RecipeSearch.search(all, "creme brulee").single().id)
    }

    @Test fun hindiKeywords() {
        assertEquals("jeera-rice", RecipeSearch.search(all, "जीरा").single().id)
        assertEquals("jeera-rice", RecipeSearch.search(all, "cumin").single().id)
    }

    @Test fun filtersStack() {
        val r = RecipeSearch.search(all, "", SearchFilters(diets = setOf(Diet.VEG), maxMinutes = 25))
        assertEquals(listOf("jeera-rice"), r.map { it.id })
    }

    @Test fun allTokensMustMatch() {
        assertTrue(RecipeSearch.search(all, "butter pizza").isEmpty())
    }

    @Test fun dishOfDayStable() {
        assertEquals(RecipeSearch.dishOfDay(all, 20000), RecipeSearch.dishOfDay(all.reversed(), 20000))
    }

    @Test
    fun typosStillFindTheDish() {
        val list = listOf(s("paneer-tikka", "Paneer Tikka", "cottage cheese", Diet.VEG.bit), s("biryani", "Hyderabadi Biryani", "rice"), s("dal", "Dal Tadka", "lentils"), s("pan", "Pancakes", ""))
        fun ids(q: String) = RecipeSearch.search(list, q).map { it.id }
        assertEquals(listOf("paneer-tikka"), ids("panner"))
        assertEquals(listOf("paneer-tikka"), ids("paneeer tika"))
        assertEquals(listOf("biryani"), ids("biriyani"))
        assertEquals(listOf("biryani"), ids("hyderbadi"))
        assertEquals(listOf("dal"), ids("dal"))          // short words are never fuzzy
        assertEquals(emptyList<String>(), ids("zzzzzz"))
        assertEquals(listOf("pan", "paneer-tikka"), ids("pan"))  // prefix hits only; no fuzzy noise
    }

    @Test
    fun searchStaysFastOnAFullCatalog() {
        val big = (0 until 1000).map { n ->
            s("r$n", "Dish number $n with paneer", "tomato onion garlic ginger cumin ${"मसाला ".repeat(30)} café", Diet.VEG.bit)
        }
        RecipeSearch.search(big, "pan") // warm up
        val t0 = System.nanoTime()
        repeat(20) { RecipeSearch.search(big, "paneer tom"); RecipeSearch.search(big, "cafe") }
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertTrue("40 searches over 1000 recipes took $ms ms", ms < 1500)
    }
}
