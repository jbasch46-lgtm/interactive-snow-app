package com.example.snowmap.ui.map

import android.content.Context
import com.example.snowmap.data.model.MapBounds
import com.example.snowmap.data.model.SnowColors
import com.example.snowmap.data.remote.SnowGrid
import java.io.DataInputStream
import kotlin.math.floor
import kotlin.math.roundToInt

object GridPainter {
    private const val DEEPEST_MM = 3000

    /**
     * Paints land, water and (if [showSnow]) snow for [bounds] as [width] x [height] ARGB pixels.
     * [checkActive] runs now and then and may throw to stop the work.
     */
    fun paint(
        grid: SnowGrid,
        bounds: MapBounds,
        width: Int,
        height: Int,
        showSnow: Boolean,
        checkActive: () -> Unit = {}
    ): IntArray {
        val colors = IntArray(DEEPEST_MM + 1) {
            if (showSnow) SnowColors.colorFor(it.toDouble()) else SnowColors.LAND
        }
        val out = IntArray(width * height) { SnowColors.WATER }

        val colPos = DoubleArray(width) {
            SnowGrid.colPosition(bounds.minX + (it + 0.5) * bounds.lonRange / width)
        }
        var upper = IntArray(SnowGrid.COLS)
        var lower = IntArray(SnowGrid.COLS)
        var loaded = Int.MIN_VALUE // row now in [upper]; the next one is in [lower]

        for (y in 0 until height) {
            if (y % 64 == 0) checkActive()
            val pos = SnowGrid.rowPosition(bounds.maxY - (y + 0.5) * bounds.latRange / height)
            val row = floor(pos).toInt()
            if (row < 0 || row + 1 >= SnowGrid.ROWS) continue
            if (row != loaded) {
                if (row == loaded + 1) {
                    val t = upper; upper = lower; lower = t
                } else {
                    grid.readRow(row, upper)
                }
                grid.readRow(row + 1, lower)
                loaded = row
            }
            val fy = pos - row
            for (x in 0 until width) {
                val col = floor(colPos[x]).toInt()
                if (col < 0 || col + 1 >= SnowGrid.COLS) continue
                val fx = colPos[x] - col
                val nearest = (if (fy < 0.5) upper else lower)[if (fx < 0.5) col else col + 1]
                if (nearest < 0) continue
                // Blend the four squares around the pixel, leaving out water
                var sum = 0.0
                var weight = 0.0
                fun add(v: Int, w: Double) {
                    if (v >= 0) { sum += v * w; weight += w }
                }
                add(upper[col], (1 - fx) * (1 - fy))
                add(upper[col + 1], fx * (1 - fy))
                add(lower[col], (1 - fx) * fy)
                add(lower[col + 1], fx * fy)
                out[y * width + x] = colors[(sum / weight).roundToInt().coerceAtMost(DEEPEST_MM)]
            }
        }
        return out
    }
}

/** A border or coast as x = longitude, y = latitude, two floats per point. */
class MapLine(val points: FloatArray) {
    val minLon = (points.indices step 2).minOf { points[it] }
    val maxLon = (points.indices step 2).maxOf { points[it] }
    val minLat = (1 until points.size step 2).minOf { points[it] }
    val maxLat = (1 until points.size step 2).maxOf { points[it] }

    fun isIn(b: MapBounds) =
        maxLon >= b.minX && minLon <= b.maxX && maxLat >= b.minY && minLat <= b.maxY
}

/** Reads the file written by tools/build_basemap.py. */
fun loadMapLines(context: Context): List<MapLine> =
    DataInputStream(context.assets.open("basemap.bin").buffered()).use { input ->
        List(input.readInt()) {
            MapLine(FloatArray(input.readInt() * 2) { input.readInt() / 10000f })
        }
    }
