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
        const val MIN_RANGE = 2.0     // minimum ~2 degrees (max zoom in)
        const val MAX_LON_RANGE = 70.0 // roughly CONUS width

        // Absolute geographic clamps (broader than CONUS to allow panning)
        const val ABS_MIN_X = -180.0
        const val ABS_MAX_X = 0.0
        const val ABS_MIN_Y = 10.0
        const val ABS_MAX_Y = 75.0
    }

    /** Keeps the center inside the limits without changing the size of the view. */
    fun clamp(): MapBounds {
        val dx = centerLon.coerceIn(ABS_MIN_X, ABS_MAX_X) - centerLon
        val dy = centerLat.coerceIn(ABS_MIN_Y, ABS_MAX_Y) - centerLat
        return MapBounds(minX + dx, maxX + dx, minY + dy, maxY + dy)
    }
}
