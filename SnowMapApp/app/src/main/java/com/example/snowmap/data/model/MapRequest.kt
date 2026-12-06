package com.example.snowmap.data.model

import java.time.LocalDate

data class MapRequest(
    val layer: MapLayer = MapLayer.SWE,
    val date: LocalDate = LocalDate.now(),
    val hour: Int = 12,          // UTC hour: 0, 6, 12, or 18
    val bounds: MapBounds = MapBounds.CONUS_DEFAULT,
    val widthPx: Int = 800,
    val heightPx: Int = 500,
    val metric: Boolean = false,
    val palette: Int = 0
) {
    companion object {
        val VALID_HOURS = listOf(0, 6, 12, 18)
        val EARLIEST_DATE: LocalDate = LocalDate.of(2002, 1, 1)
    }
}
