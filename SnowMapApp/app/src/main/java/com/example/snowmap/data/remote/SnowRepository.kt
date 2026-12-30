package com.example.snowmap.data.remote

import com.example.snowmap.data.model.MapRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.LocalDateTime
import javax.inject.Inject

/** NOAA no longer has the file: the depth grids are kept for about a month. */
class NoGridException : IOException("No snow grid for this time")

class SnowRepository @Inject constructor(private val client: OkHttpClient) {

    suspend fun grid(validTime: LocalDateTime?): SnowGrid = withContext(Dispatchers.Default) {
        SnowGrid(download(NohrscRepository.gridUrl(validTime)))
    }

    /**
     * Address of the legend that belongs to a map. NOHRSC has several versions of each legend
     * with different numbers for the same colours, and only its map page says which one applies.
     */
    suspend fun legendUrl(request: MapRequest): String {
        val page = String(download(NohrscRepository.mapPageUrl(request)), Charsets.ISO_8859_1)
        return NohrscRepository.legendUrlIn(page) ?: throw IOException("No legend on NOAA's page")
    }

    private suspend fun download(url: String): ByteArray = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (response.code == 404) throw NoGridException()
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body?.bytes() ?: throw IOException("Empty answer")
        }
    }
}
