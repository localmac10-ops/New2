package com.recipeatlas.domain

import java.time.LocalDate
import kotlin.random.Random

data class CookEvent(
    val recipeId: String,
    val country: String,
    val cuisine: String,
    val region: String?,
    val day: LocalDate,
    val dietMask: Int,
    val course: String,
)

data class BadgeRule(val type: String, val n: Int, val arg: String? = null)

data class BadgeDef(val id: String, val title: String, val description: String, val icon: String, val rule: BadgeRule)

data class BadgeProgress(val badge: BadgeDef, val current: Int) {
    val earned get() = current >= badge.rule.n
    val fraction get() = (current.toFloat() / badge.rule.n).coerceIn(0f, 1f)
}

data class PassportStats(
    val cooks: Int,
    val countries: Set<String>,
    val cuisines: Set<String>,
    val countriesByRegion: Map<String, Set<String>>,
    val currentStreak: Int,
    val bestStreak: Int,
    val dietCounts: Map<Diet, Int>,
    val courseCounts: Map<String, Int>,
)

object Passport {
    fun stats(events: List<CookEvent>, today: LocalDate): PassportStats {
        val days = events.map { it.day }.toSortedSet()
        return PassportStats(
            cooks = events.size,
            countries = events.map { it.country }.toSet(),
            cuisines = events.map { it.cuisine }.toSet(),
            countriesByRegion = events.filter { it.region != null }.groupBy { it.region!! }
                .mapValues { (_, v) -> v.map { it.country }.toSet() },
            currentStreak = currentStreak(days, today),
            bestStreak = bestStreak(days),
            dietCounts = Diet.entries.associateWith { d -> events.count { it.dietMask and d.bit != 0 } },
            courseCounts = events.groupingBy { it.course }.eachCount(),
        )
    }

    fun currentStreak(days: Set<LocalDate>, today: LocalDate): Int {
        var d = if (today in days) today else today.minusDays(1)
        var n = 0
        while (d in days) {
            n++
            d = d.minusDays(1)
        }
        return n
    }

    fun bestStreak(days: Set<LocalDate>): Int {
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        for (d in days.sorted()) {
            run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
            best = maxOf(best, run)
            prev = d
        }
        return best
    }

    fun progress(badges: List<BadgeDef>, s: PassportStats, favorites: Int, quizCorrect: Int): List<BadgeProgress> =
        badges.map { b ->
            val r = b.rule
            val cur = when (r.type) {
                "countries" -> s.countries.size
                "cooks" -> s.cooks
                "region" -> s.countriesByRegion[r.arg]?.size ?: 0
                "streak" -> s.bestStreak
                "cuisines" -> s.cuisines.size
                "diet" -> dietFromKey(r.arg)?.let { s.dietCounts[it] } ?: 0
                "course" -> s.courseCounts[r.arg] ?: 0
                "favorites" -> favorites
                "quiz" -> quizCorrect
                else -> 0
            }
            BadgeProgress(b, cur)
        }

    fun dietFromKey(key: String?): Diet? = when (key?.lowercase()) {
        "veg", "vegetarian" -> Diet.VEG
        "eggetarian" -> Diet.EGGETARIAN
        "vegan" -> Diet.VEGAN
        "jain" -> Diet.JAIN
        "vrat" -> Diet.VRAT
        "gluten-free", "gluten_free" -> Diet.GLUTEN_FREE
        "dairy-free", "dairy_free" -> Diet.DAIRY_FREE
        else -> null
    }
}

// ------------------------------------------------------------------ quiz

data class QuizItem(val recipeId: String, val title: String, val country: String, val countryName: String, val cuisineName: String)

enum class QuizKind { DISH_TO_COUNTRY, COUNTRY_TO_DISH, DISH_TO_CUISINE }

data class QuizQuestion(
    val kind: QuizKind,
    val recipeId: String,
    /** The dish or country the question is about. */
    val subject: String,
    val options: List<String>,
    val answerIndex: Int,
)

object QuizGenerator {
    fun generate(items: List<QuizItem>, count: Int, seed: Long): List<QuizQuestion> {
        if (items.map { it.country }.distinct().size < 4) return emptyList()
        val rnd = Random(seed)
        val pool = items.shuffled(rnd)
        val out = mutableListOf<QuizQuestion>()
        var i = 0
        while (out.size < count && i < pool.size * 3) {
            val item = pool[i % pool.size]
            val kind = QuizKind.entries[i % QuizKind.entries.size]
            i++
            val q = when (kind) {
                QuizKind.DISH_TO_COUNTRY -> {
                    val wrong = items.map { it.countryName }.distinct().filter { it != item.countryName }.shuffled(rnd).take(3)
                    build(kind, item.recipeId, item.title, item.countryName, wrong, rnd)
                }
                QuizKind.COUNTRY_TO_DISH -> {
                    val wrong = items.filter { it.country != item.country }.map { it.title }.distinct().shuffled(rnd).take(3)
                    build(kind, item.recipeId, item.countryName, item.title, wrong, rnd)
                }
                QuizKind.DISH_TO_CUISINE -> {
                    val wrong = items.map { it.cuisineName }.distinct().filter { it != item.cuisineName }.shuffled(rnd).take(3)
                    build(kind, item.recipeId, item.title, item.cuisineName, wrong, rnd)
                }
            } ?: continue
            if (out.none { it.recipeId == q.recipeId && it.kind == q.kind }) out += q
        }
        return out
    }

    private fun build(kind: QuizKind, id: String, subject: String, answer: String, wrong: List<String>, rnd: Random): QuizQuestion? {
        if (wrong.size < 3) return null
        val opts = (wrong + answer).shuffled(rnd)
        return QuizQuestion(kind, id, subject, opts, opts.indexOf(answer))
    }
}
