package com.example.snowmap

import com.example.snowmap.data.remote.SnowGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.LocalDateTime
import java.util.zip.DeflaterOutputStream

class SnowGridTest {
    private val boston = Triple(42.36, -71.06, 122)
    private val ocean = Triple(40.0, -65.0, -99999000)

    /** The parts of a NOAA file that the reader looks at. */
    private fun file(rowsIndexed: Int = SnowGrid.ROWS): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x89.toByte()) + "HDF start_date....2026-12-30 09:00:00".toByteArray())
        val rows = (0 until SnowGrid.ROWS).map { row ->
            val raw = ByteArray(SnowGrid.COLS * 4)
            listOf(boston, ocean).filter { SnowGrid.rowOf(it.first) == row }.forEach { (_, lon, mm) ->
                for (b in 0..3) raw[b * SnowGrid.COLS + SnowGrid.colOf(lon)] = (mm shr (8 * b)).toByte()
            }
            val packed = ByteArrayOutputStream().also { o -> DeflaterOutputStream(o).use { it.write(raw) } }
            val at = out.size()
            out.write(packed.toByteArray())
            at to packed.size()
        }
        rows.withIndex().take(rowsIndexed).chunked(64).forEach { part ->
            val node = ByteBuffer.allocate(24 + part.size * 48).order(ByteOrder.LITTLE_ENDIAN)
            node.put("TREE".toByteArray()).put(1).put(0).putShort(part.size.toShort()).position(24)
            part.forEach { (row, where) ->
                node.putInt(where.second).putInt(0)
                node.putLong(0).putLong(row.toLong()).putLong(0).putLong(0).putLong(where.first.toLong())
            }
            out.write(node.array())
        }
        return out.toByteArray()
    }

    @Test fun `reads depth, water and time`() {
        val grid = SnowGrid(file())
        assertEquals(122, grid.depthMm(boston.first, boston.second))
        assertEquals(0, grid.depthMm(44.0, -72.0))
        assertNull(grid.depthMm(ocean.first, ocean.second))
        assertNull("outside the grid", grid.depthMm(10.0, -72.0))
        assertEquals(LocalDateTime.of(2026, 12, 30, 9, 0), grid.validTime)
    }

    @Test fun `refuses files it does not fully understand`() {
        assertThrows(IOException::class.java) { SnowGrid(file(rowsIndexed = 4000)) }
        assertThrows(IOException::class.java) { SnowGrid(ByteArray(5000)) }
    }
}
