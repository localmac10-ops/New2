package com.recipeatlas.domain

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

object Units {
    private val volumeMl = mapOf(
        MeasureUnit.ML to 1.0, MeasureUnit.L to 1000.0, MeasureUnit.TSP to 5.0,
        MeasureUnit.TBSP to 15.0, MeasureUnit.CUP to 240.0,
    )

    fun mlPer(unit: MeasureUnit): Double? = volumeMl[unit]

    /** Grams in one [unit] of [info]. Null when not convertible. Mirrors build.py grams_per_unit. */
    fun gramsPerUnit(info: IngredientInfo, unit: MeasureUnit): Double? {
        val gp = info.gramsPer
        return when {
            unit == MeasureUnit.G -> 1.0
            unit == MeasureUnit.KG -> 1000.0
            unit == MeasureUnit.PINCH -> 0.3
            unit == MeasureUnit.TO_TASTE -> 0.0
            unit.isCount -> gp[unit.key]
            unit.isVolume -> {
                gp[unit.key] ?: run {
                    val ml = volumeMl.getValue(unit)
                    gp["ml"]?.let { it * ml }
                        ?: gp["cup"]?.let { it / 240.0 * ml }
                        ?: gp["tbsp"]?.let { it / 15.0 * ml }
                        ?: gp["tsp"]?.let { it / 5.0 * ml }
                }
            }
            else -> null
        }
    }

    fun grams(info: IngredientInfo, qty: Double?, unit: MeasureUnit): Double? {
        if (unit == MeasureUnit.TO_TASTE) return 0.0
        val per = gramsPerUnit(info, unit) ?: return null
        return (qty ?: 1.0) * per
    }

    /** Grams per millilitre for a liquid, used to show liquids in ml. */
    fun density(info: IngredientInfo): Double? =
        info.gramsPer["ml"] ?: info.gramsPer["cup"]?.div(240.0)
            ?: info.gramsPer["tbsp"]?.div(15.0) ?: info.gramsPer["tsp"]?.div(5.0)
}

enum class UnitSystem { ORIGINAL, METRIC, US }

/** A display-ready amount. unitKey may be a content unit key or "oz", "lb". */
data class Amount(val value: Double?, val unitKey: String)

object Measure {
    private const val G_PER_OZ = 28.3495
    private const val G_PER_LB = 453.592

    fun scale(qty: Double?, fromServings: Int, toServings: Int): Double? {
        if (qty == null) return null
        if (fromServings <= 0) return qty
        return qty * toServings / fromServings
    }

    /** Convert one line amount to the chosen system. */
    fun convert(info: IngredientInfo?, qty: Double?, unit: MeasureUnit, system: UnitSystem): Amount {
        if (qty == null || unit == MeasureUnit.TO_TASTE || unit == MeasureUnit.PINCH || system == UnitSystem.ORIGINAL) {
            return Amount(qty, unit.key)
        }
        return when (system) {
            UnitSystem.METRIC -> toMetric(info, qty, unit)
            UnitSystem.US -> toUs(info, qty, unit)
            UnitSystem.ORIGINAL -> Amount(qty, unit.key)
        }
    }

    private fun toMetric(info: IngredientInfo?, qty: Double, unit: MeasureUnit): Amount = when {
        unit == MeasureUnit.KG || unit == MeasureUnit.G -> massMetric(qty * if (unit == MeasureUnit.KG) 1000.0 else 1.0)
        unit == MeasureUnit.TSP || unit == MeasureUnit.TBSP -> Amount(qty, unit.key)
        unit == MeasureUnit.CUP || unit == MeasureUnit.ML || unit == MeasureUnit.L -> {
            val ml = qty * Units.mlPer(unit)!!
            val liquid = info?.tags?.contains("liquid") == true
            val g = info?.let { Units.grams(it, qty, unit) }
            if (!liquid && g != null && unit == MeasureUnit.CUP) massMetric(g) else volumeMetric(ml)
        }
        else -> Amount(qty, unit.key)
    }

    private fun toUs(info: IngredientInfo?, qty: Double, unit: MeasureUnit): Amount = when {
        unit.isMass -> {
            val g = qty * if (unit == MeasureUnit.KG) 1000.0 else 1.0
            val liquid = info?.tags?.contains("liquid") == true
            val density = info?.let { Units.density(it) }
            when {
                liquid && density != null -> volumeUs(g / density)
                g >= G_PER_LB -> Amount(g / G_PER_LB, "lb")
                else -> Amount(g / G_PER_OZ, "oz")
            }
        }
        unit == MeasureUnit.ML || unit == MeasureUnit.L -> volumeUs(qty * Units.mlPer(unit)!!)
        else -> Amount(qty, unit.key)
    }

    private fun massMetric(g: Double) = if (g >= 1000) Amount(g / 1000.0, "kg") else Amount(g, "g")
    private fun volumeMetric(ml: Double) = if (ml >= 1000) Amount(ml / 1000.0, "l") else Amount(ml, "ml")
    private fun volumeUs(ml: Double): Amount = when {
        ml >= 60 -> Amount(ml / 240.0, "cup")
        ml >= 15 -> Amount(ml / 15.0, "tbsp")
        else -> Amount(ml / 5.0, "tsp")
    }

    /**
     * Human number: fractions for spoon/cup/count units, sensible rounding for g/ml.
     * [whole] forces whole numbers (eggs, bay leaves).
     */
    fun formatNumber(value: Double, unitKey: String, whole: Boolean = false): String {
        if (whole) return maxOf(1, ceil(value - 1e-9).toInt()).toString()
        return when (unitKey) {
            "g", "ml" -> roundStep(value).let { trim(it) }
            "kg", "l" -> trim((value * 100).roundToInt() / 100.0)
            "piece", "slice", "sprig", "handful" -> fraction(value, halvesOnly = true)
            else -> fraction(value, halvesOnly = false)
        }
    }

    private fun roundStep(v: Double): Double = when {
        v < 2 -> (v * 4).roundToInt() / 4.0
        v < 10 -> (v * 2).roundToInt() / 2.0
        v < 50 -> v.roundToInt().toDouble()
        v < 250 -> (v / 5).roundToInt() * 5.0
        else -> (v / 10).roundToInt() * 10.0
    }

    private fun trim(v: Double): String =
        if (abs(v - v.roundToInt()) < 1e-9) v.roundToInt().toString() else "%.2f".format(java.util.Locale.ROOT, v).trimEnd('0').trimEnd('.')

    private val fractions = listOf(
        0.0 to "", 0.125 to "⅛", 0.25 to "¼", 1.0 / 3 to "⅓", 0.5 to "½", 2.0 / 3 to "⅔", 0.75 to "¾", 1.0 to "",
    )

    private fun fraction(v: Double, halvesOnly: Boolean): String {
        if (v <= 0) return "0"
        var whole = floor(v).toInt()
        val rest = v - whole
        val candidates = if (halvesOnly) listOf(0.0 to "", 0.5 to "½", 1.0 to "") else fractions
        val (fv, sym) = candidates.minBy { abs(it.first - rest) }
        if (fv == 1.0) whole += 1
        val symbol = if (fv == 1.0) "" else sym
        return when {
            whole == 0 && symbol.isEmpty() -> if (halvesOnly) "½" else "⅛"
            whole == 0 -> symbol
            symbol.isEmpty() -> whole.toString()
            else -> "$whole $symbol"
        }
    }
}
