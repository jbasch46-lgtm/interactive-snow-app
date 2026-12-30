package com.example.snowmap.data.model

/**
 * [apiVar] must be one of the "Select Physical Element" values on NOHRSC's interactive map page.
 * For any other name the server returns a bare terrain map with status 200, not an error.
 */
enum class MapLayer(
    val apiVar: String,
    val displayName: String
) {
    SNOW_DEPTH("ssm_depth", "Snow depth"),
    SNOWFALL_24H("snowfall_24_h", "New snow, past 24 hours"),
    SNOWFALL_SEASON("snowfall_season_d", "Snowfall this season"),
    DEPTH_CHANGE("ssm_depth_chg_d", "Change in depth, past 24 hours"),
    SWE("ssm_swe", "Water in the snow"),
    SNOW_MELT("ssm_melt_d", "Snow melt, past 24 hours"),
    AIR_TEMP("airtemp", "Air temperature")
}
