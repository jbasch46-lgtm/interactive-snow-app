package com.example.snowmap

import com.example.snowmap.data.model.MapBounds
import com.example.snowmap.data.model.MapRequest
import com.example.snowmap.data.model.SnowColors
import com.example.snowmap.data.remote.BoundsCalculator
import com.example.snowmap.data.remote.NohrscRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

class MapRequestTest {
    private val w = 1080
    private val h = 1500
    private val view = MapBounds.CONUS_DEFAULT.withAspect(w, h)

    private fun assertSquarePixels(b: MapBounds) =
        assertEquals(b.lonRange / w, b.latRange * MapBounds.LAT_STRETCH / h, 1e-9)

    @Test fun `whole country view keeps its width and has square pixels`() {
        assertEquals(65.0, view.lonRange, 1e-9)
        assertSquarePixels(view)
    }

    @Test fun `zoom keeps the place under the fingers still`() {
        val z = BoundsCalculator.applyPanAndZoom(view, 0f, 0f, 2f, 300f, 700f, w, h)
        assertEquals(view.minX + 300 * view.lonRange / w, z.minX + 300 * z.lonRange / w, 1e-6)
        assertEquals(view.maxY - 700 * view.latRange / h, z.maxY - 700 * z.latRange / h, 1e-6)
        assertSquarePixels(z)
    }

    @Test fun `dragging right moves the view west and dragging down moves it north`() {
        val z = BoundsCalculator.applyPanAndZoom(view, 0f, 0f, 5f, 540f, 750f, w, h)
        val p = BoundsCalculator.applyPanAndZoom(z, 100f, 50f, 1f, 540f, 750f, w, h)
        assertEquals(z.minX - 100 * z.lonRange / w, p.minX, 1e-6)
        assertEquals(z.maxY + 50 * z.latRange / h, p.maxY, 1e-6)
    }

    @Test fun `hitting the zoom limits or the edge does not distort the map`() {
        assertSquarePixels(BoundsCalculator.applyPanAndZoom(view, 0f, 0f, 1000f, 10f, 10f, w, h))
        assertSquarePixels(BoundsCalculator.applyPanAndZoom(view, 0f, 0f, 0.01f, 10f, 10f, w, h))
        val edge = BoundsCalculator.applyPanAndZoom(view, 90000f, 90000f, 1f, 10f, 10f, w, h)
        assertSquarePixels(edge)
        assertEquals(MapBounds.ABS_MIN_X, edge.minX, 1e-9)
        assertEquals(MapBounds.ABS_MAX_Y, edge.maxY, 1e-9)
    }

    @Test fun `latest map has no date and a chosen time does`() {
        assertFalse(NohrscRepository.mapImageUrl(MapRequest()).contains("&dy="))
        val url = NohrscRepository.mapImageUrl(MapRequest(validTime = LocalDateTime.of(2026, 2, 3, 6, 0)))
        assertTrue(url, url.contains("&dy=2026&dm=02&dd=03&dh=06"))
    }

    @Test fun `coordinates use a decimal point in every phone language`() {
        val saved = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertTrue(NohrscRepository.mapImageUrl(MapRequest()).contains("&min_x=-76.7000"))
        } finally {
            Locale.setDefault(saved)
        }
    }

    @Test fun `pictures are asked for in the shape the server draws`() {
        val (iw, ih) = NohrscRepository.imageSize(MapRequest(bounds = view, widthPx = w, heightPx = h))
        assertEquals(view.lonRange / iw, view.latRange / ih, view.lonRange / iw * 0.002)
        assertTrue(maxOf(iw, ih) <= 1200)
    }

    @Test fun `the legend address comes from NOAA's page with its version`() {
        val page = """<img name="legend" src="legend.php?var=ssm_depth&amp;metric=0&amp;version=1">"""
        assertEquals(
            "https://www.nohrsc.noaa.gov/interactive/html/legend.php?var=ssm_depth&metric=0&version=1",
            NohrscRepository.legendUrlIn(page)
        )
    }

    @Test fun `grid file names`() {
        assertTrue(NohrscRepository.gridUrl(null).endsWith("/zz_ssmv11036tS__T0001_latest.nc"))
        assertTrue(
            NohrscRepository.gridUrl(LocalDateTime.of(2026, 12, 9, 12, 0))
                .endsWith("/zz_ssmv11036tS__T0001TTNATS2026120912HP001.nc")
        )
    }

    @Test fun `today and later mean the latest map, past days their morning map`() {
        val today = LocalDate.of(2026, 12, 30)
        assertNull(MapRequest.timeOn(today, today))
        assertNull(MapRequest.timeOn(today.plusDays(3), today))
        assertEquals(LocalDateTime.of(2026, 12, 29, 12, 0), MapRequest.timeOn(today.minusDays(1), today))
    }

    @Test fun `depths are written in inches or centimeters`() {
        assertEquals("4.8", SnowColors.number(122, metric = false))
        assertEquals("12.2", SnowColors.number(122, metric = true))
        assertEquals("0", SnowColors.number(0, metric = false))
        assertEquals("<0.1", SnowColors.number(1, metric = false))
    }
}
