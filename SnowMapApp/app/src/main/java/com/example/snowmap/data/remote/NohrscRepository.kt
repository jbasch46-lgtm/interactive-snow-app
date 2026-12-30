package com.example.snowmap.data.remote

import com.example.snowmap.data.model.MapBounds
import com.example.snowmap.data.model.MapRequest
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.roundToInt

/** Addresses of NOHRSC's maps and data files. */
object NohrscRepository {

    private const val SITE = "https://www.nohrsc.noaa.gov"
    private const val PAGES = "$SITE/interactive/html"
    private const val MAX_IMAGE_PX = 1200

    /** The layer in plain legend colours, without terrain, to lay over the app's own map. */
    fun mapImageUrl(req: MapRequest): String {
        val (w, h) = imageSize(req)
        return "$PAGES/map_only.php?var=${req.layer.apiVar}" + timeParams(req.validTime) +
            boundsParams(req.bounds) + "&bgvar=none&shdvar=none&width=$w&height=$h" + style(req)
    }

    /** NOHRSC's own map page, which names the legend for this layer and day. */
    fun mapPageUrl(req: MapRequest): String =
        "$PAGES/map.html?var=${req.layer.apiVar}" + timeParams(req.validTime) +
            boundsParams(MapBounds.NORTHEAST) + "&bgvar=none&shdvar=none&width=600&height=400" + style(req)

    fun legendUrlIn(page: String): String? =
        Regex("""src="(legend\.php\?[^"]+)"""").find(page)
            ?.let { "$PAGES/" + it.groupValues[1].replace("&amp;", "&") }

    /** The modeled snow depth grid; without a time, the newest one. */
    fun gridUrl(validTime: LocalDateTime?): String {
        val time = validTime?.let { t ->
            "TTNATS%04d%02d%02d%02dHP001".format(Locale.US, t.year, t.monthValue, t.dayOfMonth, t.hour)
        } ?: "_latest"
        return "$SITE/pub/products/collaborators/zz_ssmv11036tS__T0001$time.nc"
    }

    /**
     * NOHRSC draws a degree equally long both ways and silently widens any box that does not
     * match, so ask for that shape; the app stretches it to its own map. Also keep it below the
     * height at which the server cuts the image off.
     */
    fun imageSize(req: MapRequest): Pair<Int, Int> {
        val height = req.widthPx * req.bounds.latRange / req.bounds.lonRange
        val scale = minOf(1.0, MAX_IMAGE_PX / maxOf(req.widthPx.toDouble(), height))
        return (req.widthPx * scale).roundToInt() to (height * scale).roundToInt()
    }

    /** Without a date NOHRSC draws its most recent map. */
    private fun timeParams(validTime: LocalDateTime?): String = validTime?.let { t ->
        "&dy=%d&dm=%02d&dd=%02d&dh=%02d".format(Locale.US, t.year, t.monthValue, t.dayOfMonth, t.hour)
    }.orEmpty()

    private fun boundsParams(b: MapBounds) =
        "&min_x=%.4f&min_y=%.4f&max_x=%.4f&max_y=%.4f".format(Locale.US, b.minX, b.minY, b.maxX, b.maxY)

    private fun style(req: MapRequest) =
        "&metric=${if (req.metric) 1 else 0}&palette=0&extents=us&snap=1"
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
        val focusLat = bounds.maxY - (cy - panY) * degPerPx / MapBounds.LAT_STRETCH

        val maxLon = minOf(
            MapBounds.MAX_LON_RANGE,
            (MapBounds.ABS_MAX_Y - MapBounds.ABS_MIN_Y) * MapBounds.LAT_STRETCH * w / h
        )
        val newDegPerPx = (bounds.lonRange / scale).coerceIn(MapBounds.MIN_RANGE, maxLon) / w

        val minX = focusLon - cx * newDegPerPx
        val maxY = focusLat + cy * newDegPerPx / MapBounds.LAT_STRETCH
        return MapBounds(minX, minX + w * newDegPerPx, maxY - h * newDegPerPx / MapBounds.LAT_STRETCH, maxY).clamp()
    }
}
