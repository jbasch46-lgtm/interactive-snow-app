package com.example.snowmap.data.remote

import com.example.snowmap.data.model.MapBounds
import com.example.snowmap.data.model.MapRequest

object NohrscRepository {

    private const val BASE = "https://www.nohrsc.noaa.gov/interactive/html"

    fun mapImageUrl(req: MapRequest): String {
        val b = req.bounds
        return buildString {
            append("$BASE/map_only.php?")
            append("var=${req.layer.apiVar}")
            append("&dy=${req.date.year}")
            append("&dm=${req.date.monthValue.toString().padStart(2, '0')}")
            append("&dd=${req.date.dayOfMonth.toString().padStart(2, '0')}")
            append("&dh=${req.hour.toString().padStart(2, '0')}")
            append("&min_x=%.4f".format(b.minX))
            append("&min_y=%.4f".format(b.minY))
            append("&max_x=%.4f".format(b.maxX))
            append("&max_y=%.4f".format(b.maxY))
            append("&bgvar=dem")
            append("&shdvar=shading")
            append("&width=${req.widthPx}")
            append("&height=${req.heightPx}")
            append("&metric=${if (req.metric) 1 else 0}")
            append("&palette=${req.palette}")
            append("&font=0&lbl=m&extents=us&snap=1")
        }
    }

    fun legendUrl(req: MapRequest): String =
        "$BASE/legend.php?var=${req.layer.apiVar}&bgvar=dem" +
        "&width=152&height=402&metric=${if (req.metric) 1 else 0}&palette=${req.palette}"
}

object BoundsCalculator {

    /**
     * Applies pan (in pixels) and zoom (scale factor around a focus pixel) to a MapBounds.
     * [panX]/[panY] are the total pixel delta from gesture start (positive panX = dragged right).
     * [scale] is the cumulative zoom factor (>1 = zoom in).
     * [cx]/[cy] are the focus pixel coordinates (pinch centroid).
     * [w]/[h] are the image dimensions in pixels.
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
        if (w == 0 || h == 0) return bounds

        val lonPerPx = bounds.lonRange / w
        val latPerPx = bounds.latRange / h

        // Apply pan first
        val pannedMinX = bounds.minX - panX * lonPerPx
        val pannedMaxX = bounds.maxX - panX * lonPerPx
        // Y axis: positive pan (drag down) → view shifts up → min/maxY increase
        val pannedMinY = bounds.minY + panY * latPerPx
        val pannedMaxY = bounds.maxY + panY * latPerPx

        val pannedBounds = MapBounds(pannedMinX, pannedMaxX, pannedMinY, pannedMaxY)

        // Apply zoom around focus point
        val clampedScale = scale.coerceIn(0.1f, 20f)
        val lonRange = pannedBounds.lonRange
        val latRange = pannedBounds.latRange

        val newLonRange = (lonRange / clampedScale).coerceIn(MapBounds.MIN_RANGE, MapBounds.MAX_LON_RANGE)
        val newLatRange = (latRange / clampedScale).coerceIn(MapBounds.MIN_RANGE, MapBounds.MAX_LAT_RANGE)

        // The focus point as fraction of image width/height
        val fracX = (cx / w).coerceIn(0f, 1f)
        val fracY = (cy / h).coerceIn(0f, 1f)

        // Convert focus pixel to lon/lat in the panned bounds
        val focusLon = pannedBounds.minX + fracX * lonRange
        // Y is flipped: top of image = maxY, bottom = minY
        val focusLat = pannedBounds.maxY - fracY * latRange

        val zoomedMinX = focusLon - fracX * newLonRange
        val zoomedMaxX = focusLon + (1.0 - fracX) * newLonRange
        val zoomedMinY = focusLat - (1.0 - fracY) * newLatRange
        val zoomedMaxY = focusLat + fracY * newLatRange

        return MapBounds(zoomedMinX, zoomedMaxX, zoomedMinY, zoomedMaxY).clamp()
    }
}
