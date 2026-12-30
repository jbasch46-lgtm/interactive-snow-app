package com.example.snowmap.data.remote

import com.example.snowmap.data.model.MapBounds
import com.example.snowmap.data.model.MapRequest
import kotlin.math.roundToInt

object NohrscRepository {

    private const val BASE = "https://www.nohrsc.noaa.gov/interactive/html"
    private const val MAX_IMAGE_PX = 1600

    fun mapImageUrl(req: MapRequest): String {
        val b = req.bounds
        // The server caps image size, so ask for the view's shape at a size it will honor.
        val shrink = minOf(1.0, MAX_IMAGE_PX.toDouble() / maxOf(req.widthPx, req.heightPx))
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
            append("&width=${(req.widthPx * shrink).roundToInt()}")
            append("&height=${(req.heightPx * shrink).roundToInt()}")
            append("&metric=${if (req.metric) 1 else 0}")
            append("&palette=${req.palette}")
            append("&font=0&lbl=m&extents=us&snap=1")
            append("&o9=1") // state and province boundaries
        }
    }

    fun legendUrl(req: MapRequest): String =
        "$BASE/legend.php?var=${req.layer.apiVar}&bgvar=dem" +
        "&width=152&height=402&metric=${if (req.metric) 1 else 0}&palette=${req.palette}"
}

object BoundsCalculator {

    /**
     * The area actually on screen. The server keeps the center and uses one degrees-per-pixel
     * scale for both axes, showing extra map along whichever axis has room to spare.
     */
    fun visibleBounds(bounds: MapBounds, w: Int, h: Int): MapBounds {
        val degPerPx = maxOf(bounds.lonRange / w, bounds.latRange / h)
        val halfLon = degPerPx * w / 2
        val halfLat = degPerPx * h / 2
        return MapBounds(
            bounds.centerLon - halfLon, bounds.centerLon + halfLon,
            bounds.centerLat - halfLat, bounds.centerLat + halfLat
        )
    }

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

        val visible = visibleBounds(bounds, w, h)
        val lonPerPx = visible.lonRange / w
        val latPerPx = visible.latRange / h

        // Apply pan first
        val pannedMinX = visible.minX - panX * lonPerPx
        val pannedMaxX = visible.maxX - panX * lonPerPx
        // Y axis: positive pan (drag down) → view shifts up → min/maxY increase
        val pannedMinY = visible.minY + panY * latPerPx
        val pannedMaxY = visible.maxY + panY * latPerPx

        val pannedBounds = MapBounds(pannedMinX, pannedMaxX, pannedMinY, pannedMaxY)

        // Apply zoom around focus point
        val clampedScale = scale.coerceIn(0.1f, 20f)
        val lonRange = pannedBounds.lonRange
        val latRange = pannedBounds.latRange

        // One zoom factor for both axes, so the view keeps the screen's shape
        val newLonRange = (lonRange / clampedScale).coerceIn(MapBounds.MIN_RANGE, MapBounds.MAX_LON_RANGE)
        val newLatRange = latRange * (newLonRange / lonRange)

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
