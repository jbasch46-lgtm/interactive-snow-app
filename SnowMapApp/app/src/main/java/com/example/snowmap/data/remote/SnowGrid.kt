package com.example.snowmap.data.remote

import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.DataFormatException
import java.util.zip.Inflater
import kotlin.math.floor

/**
 * NOHRSC's modeled snow depth on a grid of 1/120 degree squares, from the zz_ssmv11036 NetCDF
 * files. The file stays compressed in memory (10 MB instead of 130) and rows unpack on demand.
 *
 * NetCDF-4 is HDF5. This reads only what these files need: one compressed block per grid row,
 * listed in index nodes that start with "TREE". Anything unexpected fails instead of guessing.
 */
class SnowGrid(private val file: ByteArray) {

    /** UTC time the depths are for. */
    val validTime: LocalDateTime
    private val offsets = IntArray(ROWS) { -1 }
    private val sizes = IntArray(ROWS)
    private val buffer = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN)

    private var cachedRow = -1
    private val cache = IntArray(COLS)

    init {
        if (file.size < 1000 || !startsWith("\u0089HDF", 0)) throw IOException("Not a NetCDF-4 file")
        indexRows()
        if (offsets.any { it < 0 }) throw IOException("Snow grid is incomplete")
        validTime = findTime()
    }

    /** Snow depth in millimeters, or null for water and places outside the grid. */
    @Synchronized
    fun depthMm(lat: Double, lon: Double): Int? {
        val row = rowOf(lat)
        val col = colOf(lon)
        if (row !in 0 until ROWS || col !in 0 until COLS) return null
        if (row != cachedRow) {
            readRow(row, cache)
            cachedRow = row
        }
        return cache[col].takeIf { it >= 0 }
    }

    /** Unpacks one row into [out], west to east. Negative means no data. */
    fun readRow(row: Int, out: IntArray) {
        val raw = ByteArray(COLS * 4)
        val inflater = Inflater()
        try {
            inflater.setInput(file, offsets[row], sizes[row])
            var n = 0
            while (n < raw.size) {
                val k = inflater.inflate(raw, n, raw.size - n)
                if (k == 0) throw IOException("Row $row is cut short")
                n += k
            }
        } catch (e: DataFormatException) {
            throw IOException("Row $row is damaged", e)
        } finally {
            inflater.end()
        }
        // "Shuffled": all lowest bytes first, then all second bytes, and so on
        for (i in 0 until COLS) {
            out[i] = (raw[i].toInt() and 0xFF) or
                ((raw[COLS + i].toInt() and 0xFF) shl 8) or
                ((raw[2 * COLS + i].toInt() and 0xFF) shl 16) or
                (raw[3 * COLS + i].toInt() shl 24)
        }
    }

    private fun startsWith(text: String, at: Int) =
        at + text.length <= file.size && text.indices.all { file[at + it] == text[it].code.toByte() }

    private fun indexRows() {
        var at = 0
        while (at < file.size - NODE_HEADER) {
            if (file[at] == 'T'.code.toByte() && startsWith("TREE", at) &&
                file[at + 4].toInt() == 1 && file[at + 5].toInt() == 0
            ) {
                val entries = buffer.getShort(at + 6).toInt() and 0xFFFF
                val end = at + NODE_HEADER + entries * ENTRY
                if (end <= file.size) readNode(at + NODE_HEADER, entries)
            }
            at++
        }
    }

    /** Entry: block size (4), filter mask (4), time/row/column/zero (8 each), file position (8). */
    private fun readNode(start: Int, entries: Int) {
        for (i in 0 until entries) {
            val e = start + i * ENTRY
            val size = buffer.getInt(e)
            val filters = buffer.getInt(e + 4)
            val row = buffer.getLong(e + 16)
            val address = buffer.getLong(e + 40)
            val valid = filters == 0 && buffer.getLong(e + 8) == 0L && buffer.getLong(e + 24) == 0L &&
                row in 0 until ROWS && size > 0 && address > 0 && address + size <= file.size
            if (!valid) return
            offsets[row.toInt()] = address.toInt()
            sizes[row.toInt()] = size
        }
    }

    private fun findTime(): LocalDateTime {
        val at = (0 until file.size - 200).firstOrNull {
            file[it] == 's'.code.toByte() && startsWith("start_date", it)
        } ?: throw IOException("Snow grid has no date")
        val text = String(file, at, 200, Charsets.ISO_8859_1)
        val match = Regex("""\d{4}-\d\d-\d\d \d\d:\d\d:\d\d""").find(text)
            ?: throw IOException("Snow grid has no date")
        return LocalDateTime.parse(match.value, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
    }

    companion object {
        const val ROWS = 4096
        const val COLS = 8192
        const val PER_DEGREE = 120
        private const val NORTH = 58.0 + 28.0 / PER_DEGREE  // outer edges of the grid
        private const val WEST = -130.0 - 62.0 / PER_DEGREE
        private const val NODE_HEADER = 24
        private const val ENTRY = 48

        fun rowOf(lat: Double) = floor((NORTH - lat) * PER_DEGREE).toInt()
        fun colOf(lon: Double) = floor((lon - WEST) * PER_DEGREE).toInt()

        /** Position in grid squares, where whole numbers are the middle of a square. */
        fun rowPosition(lat: Double) = (NORTH - lat) * PER_DEGREE - 0.5
        fun colPosition(lon: Double) = (lon - WEST) * PER_DEGREE - 0.5
    }
}
