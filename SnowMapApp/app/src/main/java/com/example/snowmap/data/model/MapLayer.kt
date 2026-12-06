package com.example.snowmap.data.model

enum class MapLayer(
    val apiVar: String,
    val displayName: String
) {
    SWE("ssm_swe", "Snow Water Equivalent"),
    SNOW_DEPTH("ssm_depth", "Snow Depth"),
    SNOWFALL("ssm_snfl", "Snowfall"),
    SNOWFALL_24H("ssm_snfl_24hr", "24-hr Snowfall"),
    AIR_TEMP_MAX("airtempmax", "Max Air Temperature"),
    AIR_TEMP_MIN("airtempmin", "Min Air Temperature"),
    PRECIPITATION("wteq", "Precipitation"),
    SOIL_MOISTURE("smc", "Soil Moisture")
}
