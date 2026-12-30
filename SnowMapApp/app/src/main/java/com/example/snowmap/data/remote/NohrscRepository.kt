package com.example.snowmap.data.remote

import com.example.snowmap.data.model.MapBounds
import com.example.snowmap.data.model.MapLayer
import com.example.snowmap.data.model.MapRequest
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.roundToInt

object NohrscRepository {

    private const val BASE = "https://www.nohrsc.noaa.gov/interactive/html"
    private const val MAX_IMAGE_PX = 1200

    fun mapImageUrl(req: MapRequest): String {
        val b = req.bounds
        val (w, h) = imageSize(req.widthPx, req.heightPx)
        return buildString {
            append("$BASE/map_only.php?")
            append("var=${req.layer.apiVar}")
            append(timeParams(req.validTime))
            append("&min_x=%.4f".format(Locale.US, b.minX))
            append("&min_y=%.4f".format(Locale.US, b.minY))
            append("&max_x=%.4f".format(Locale.US, b.maxX))
            append("&max_y=%.4f".format(Locale.US, b.maxY))
            append("&bgvar=dem")
            append("&shdvar=shading")
            append("&width=${w}")
            append("&height=${h}")
            append("&metric=${if (req.metric) 1 else 0}")
            append("&palette=${req.palette}")
            append("&font=0&lbl=m&extents=us&snap=1")
            append("&o9=1&o13=1") // state lines and city names
        }
    }

    /** Without a date NOHRSC draws its most recent map. */
    private fun timeParams(validTime: LocalDateTime?): String = validTime?.let { t ->
        "&dy=%d&dm=%02d&dd=%02d&dh=%02d".format(Locale.US, t.year, t.monthValue, t.dayOfMonth, t.hour)
    }.orEmpty()

    /** A small snow depth map centered on one place, in plain legend colours. */
    fun pointImageUrl(lat: Double, lon: Double, validTime: LocalDateTime?): String {
        val d = 0.05
        return "$BASE/map_only.php?var=${MapLayer.SNOW_DEPTH.apiVar}" + timeParams(validTime) +
            "&min_x=%.4f&min_y=%.4f&max_x=%.4f&max_y=%.4f".format(Locale.US, lon - d, lat - d, lon + d, lat + d) +
            "&bgvar=none&shdvar=none&width=101&height=101&metric=0&palette=0&extents=us&snap=1"
    }

    /** Shrinks tall phone screens to a size the server draws in full, keeping the shape. */
    fun imageSize(widthPx: Int, heightPx: Int): Pair<Int, Int> {
        val scale = minOf(1.0, MAX_IMAGE_PX.toDouble() / maxOf(widthPx, heightPx, 1))
        return (widthPx * scale).roundToInt() to (heightPx * scale).roundToInt()
    }

    fun legendUrl(req: MapRequest): String =
        "$BASE/legend.php?var=${req.layer.apiVar}&bgvar=dem" +
        "&width=152&height=402&metric=${if (req.metric) 1 else 0}&palette=${req.palette}"
}

object BoundsCalculator {

    /**
     * Moves [bounds] by one gesture step: a pan in pixels (positive = dragged right/down) and a
     * zoom ([scale] > 1 = zoom in) that keeps the place under the focus pixel ([cx], [cy]) still.
     * [w]/[h] are the size of the map on screen. Both axes always keep the same scale.
     */
    fun applyPanAndZoom(
        bounds: MapBounds,
        panX: Float,
        panY: Float,
        scale: Float,
        cx: Float,
        cy: Float,
        w: Int,
        h: Int
    ): MapBounds {
        if (w <= 0 || h <= 0 || scale <= 0f) return bounds

        val degPerPx = bounds.lonRange / w
        // Place under the fingers before the pan
        val focusLon = bounds.minX + (cx - panX) * degPerPx
        val focusLat = bounds.maxY - (cy - panY) * degPerPx

        val maxLon = minOf(
            MapBounds.MAX_LON_RANGE,
            (MapBounds.ABS_MAX_Y - MapBounds.ABS_MIN_Y) * w / h
        )
        val newDegPerPx = (bounds.lonRange / scale).coerceIn(MapBounds.MIN_RANGE, maxLon) / w

        val minX = focusLon - cx * newDegPerPx
        val maxY = focusLat + cy * newDegPerPx
        return MapBounds(minX, minX + w * newDegPerPx, maxY - h * newDegPerPx, maxY).clamp()
    }
}
