package com.example.snowmap.data.model

data class MapBounds(
    val minX: Double = -127.0,
    val maxX: Double = -62.0,
    val minY: Double = 20.72,
    val maxY: Double = 57.28
) {
    val lonRange: Double get() = maxX - minX
    val latRange: Double get() = maxY - minY
    val centerLon: Double get() = (minX + maxX) / 2
    val centerLat: Double get() = (minY + maxY) / 2

    companion object {
        val CONUS_DEFAULT = MapBounds()
        /** New York and New England; a phone screen shows more to the north and south. */
        val NORTHEAST = MapBounds(-76.7, -67.5, 41.0, 46.8)

        /**
         * A degree of latitude is drawn this much longer than a degree of longitude, which is
         * right at 42 N. Without it the northern states look squashed.
         */
        const val LAT_STRETCH = 1.35

        const val MIN_RANGE = 1.0     // smallest longitude span (max zoom in)
        const val MAX_LON_RANGE = 70.0 // roughly CONUS width

        // The view may not leave this box
        const val ABS_MIN_X = -180.0
        const val ABS_MAX_X = 0.0
        const val ABS_MIN_Y = 0.0
        const val ABS_MAX_Y = 75.0
    }

    /**
     * Same center and width, with the height set to fill the screen without distortion.
     */
    fun withAspect(widthPx: Int, heightPx: Int): MapBounds {
        if (widthPx <= 0 || heightPx <= 0) return this
        val maxLat = ABS_MAX_Y - ABS_MIN_Y
        val lon = lonRange.coerceIn(MIN_RANGE, MAX_LON_RANGE)
            .coerceAtMost(maxLat * LAT_STRETCH * widthPx / heightPx)
        val lat = lon * heightPx / widthPx / LAT_STRETCH
        return MapBounds(
            centerLon - lon / 2, centerLon + lon / 2,
            centerLat - lat / 2, centerLat + lat / 2
        ).clamp()
    }

    /** Slides the box back inside the allowed area without changing its size. */
    fun clamp(): MapBounds {
        val dx = shift(minX, maxX, ABS_MIN_X, ABS_MAX_X)
        val dy = shift(minY, maxY, ABS_MIN_Y, ABS_MAX_Y)
        return MapBounds(minX + dx, maxX + dx, minY + dy, maxY + dy)
    }

    private fun shift(lo: Double, hi: Double, absLo: Double, absHi: Double): Double = when {
        lo < absLo -> absLo - lo
        hi > absHi -> absHi - hi
        else -> 0.0
    }
}
