package com.example.snowmap.data.model

/** The colour classes of NOHRSC's snow depth map, shallow to deep, as printed in its legend. */
enum class SnowDepthClass(val rgb: Int, val inches: String, val centimeters: String) {
    TRACE(0xDCDCDC, "Trace", "Trace"),
    C1(0xDCFFFF, "Under 0.4 in", "0.1 to 1 cm"),
    C2(0x99FFFF, "0.4 to 2 in", "1 to 5 cm"),
    C3(0x8ED2FF, "2 to 4 in", "5 to 10 cm"),
    C4(0x84B5FF, "4 to 10 in", "10 to 25 cm"),
    C5(0x6A78FF, "10 to 20 in", "25 to 50 cm"),
    C6(0x6C47FF, "20 to 39 in", "50 to 100 cm"),
    C7(0x8D19FF, "39 to 59 in", "100 to 150 cm"),
    C8(0xBB00EA, "59 to 98 in", "150 to 250 cm"),
    C9(0xD600BF, "98 to 197 in", "250 to 500 cm"),
    C10(0xC10074, "197 to 295 in", "500 to 750 cm"),
    C11(0xAD0032, "295 to 394 in", "750 to 1000 cm"),
    C12(0x800000, "Over 394 in", "Over 1000 cm");

    fun label(metric: Boolean) = if (metric) centimeters else inches

    companion object {
        /** What the server paints where it has no snow (or no estimate) and no terrain is drawn. */
        const val NO_SNOW_RGB = 0xFFFFFF

        fun fromRgb(rgb: Int): SnowDepthClass? = entries.find { it.rgb == (rgb and 0xFFFFFF) }
    }
}
