package com.example.snowmap.data.model

import java.time.LocalDate
import java.time.LocalDateTime

data class MapRequest(
    val layer: MapLayer = MapLayer.SNOW_DEPTH,
    /** UTC time of the map, or null for the most recent one NOHRSC has. */
    val validTime: LocalDateTime? = null,
    val bounds: MapBounds = MapBounds.NORTHEAST,
    val widthPx: Int = 800,
    val heightPx: Int = 500,
    val metric: Boolean = false,
    val palette: Int = 0
) {
    companion object {
        val EARLIEST_DATE: LocalDate = LocalDate.of(2002, 10, 1)
        private const val PAST_DAY_HOUR_UTC = 12 // early morning in the US

        /** Past days show their morning map; today or later means the most recent map. */
        fun timeOn(date: LocalDate, today: LocalDate = LocalDate.now()): LocalDateTime? =
            if (date >= today) null
            else maxOf(date, EARLIEST_DATE).atTime(PAST_DAY_HOUR_UTC, 0)
    }
}
