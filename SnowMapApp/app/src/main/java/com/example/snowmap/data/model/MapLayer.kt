package com.example.snowmap.data.model

/**
 * [apiVar] must be one of the "Select Physical Element" values on NOHRSC's interactive map page.
 * For any other name the server returns a bare terrain map with status 200, not an error.
 */
enum class MapLayer(
    val apiVar: String,
    val displayName: String,
    /** The colour NOHRSC uses for "none", drawn see-through. */
    val zeroRgb: Int = 0xFFFFFF
) {
    SNOW_DEPTH("ssm_depth", "Snow depth"),
    SNOWFALL_24H("snowfall_24_h", "New snow, past 24 hours", 0xF5F5FF),
    SNOWFALL_SEASON("snowfall_season_d", "Snowfall this season"),
    DEPTH_CHANGE("ssm_depth_chg_d", "Change in depth, past 24 hours", 0xE4E6FC),
    SWE("ssm_swe", "Water in the snow"),
    SNOW_MELT("ssm_melt_d", "Snow melt, past 24 hours", 0xE4E6FC),
    AIR_TEMP("airtemp", "Air temperature")
}
