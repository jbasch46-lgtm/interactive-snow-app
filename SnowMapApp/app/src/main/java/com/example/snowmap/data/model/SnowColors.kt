package com.example.snowmap.data.model

import java.util.Locale
import kotlin.math.ln
import kotlin.math.roundToInt

/** Colours for snow depth on the dark map, and how depths are written. */
object SnowColors {
    const val LAND = 0xFF606060.toInt()
    const val WATER = 0xFF484C50.toInt()

    private val stopsMm = doubleArrayOf(2.0, 20.0, 50.0, 100.0, 200.0, 500.0, 900.0, 2700.0)
    private val colors = intArrayOf(
        0x606060, 0x4A57A5, 0x3F7FA8, 0x3FA3A3, 0x4F9A3C, 0xA8A83C, 0xB0553C, 0xB03A78
    )

    fun colorFor(mm: Double): Int {
        if (mm <= stopsMm.first()) return LAND
        val hi = stopsMm.indexOfFirst { mm < it }
        if (hi < 0) return opaque(colors.last())
        val lo = hi - 1
        val t = (ln(mm) - ln(stopsMm[lo])) / (ln(stopsMm[hi]) - ln(stopsMm[lo]))
        fun mix(shift: Int): Int {
            val a = (colors[lo] shr shift) and 0xFF
            val b = (colors[hi] shr shift) and 0xFF
            return (a + (b - a) * t).roundToInt() shl shift
        }
        return opaque(mix(16) or mix(8) or mix(0))
    }

    private fun opaque(rgb: Int) = rgb or (0xFF shl 24)

    /** Label and depth in mm for each mark on the legend, evenly spread. */
    fun legend(metric: Boolean): List<Pair<String, Double>> =
        if (metric) {
            listOf("0 cm" to 0.0, "2" to 20.0, "5" to 50.0, "10" to 100.0, "20" to 200.0,
                "50" to 500.0, "90" to 900.0, "270" to 2700.0)
        } else {
            listOf("0 in" to 0.0, ".8" to 20.0, "2" to 50.0, "4" to 100.0, "8" to 200.0,
                "20" to 500.0, "3 ft" to 900.0, "9 ft" to 2700.0)
        }

    /** "4.8", or "0" for none. */
    fun number(mm: Int, metric: Boolean): String {
        val value = if (metric) mm / 10.0 else mm / 25.4
        return when {
            mm == 0 -> "0"
            value < 0.1 -> "<0.1"
            else -> String.format(Locale.US, "%.1f", value)
        }
    }

    fun unit(metric: Boolean) = if (metric) "cm" else "in"
}
