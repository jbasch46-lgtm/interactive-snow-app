package com.example.snowmap.data.remote

import android.graphics.BitmapFactory
import com.example.snowmap.data.model.SnowDepthClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.LocalDateTime
import javax.inject.Inject

/**
 * Reads the snow depth at one place. NOAA's GIS service answers "NoData" for point queries even
 * in deep snow, so this asks for a tiny depth map without terrain or shading, where every pixel
 * has an exact legend colour, and looks up the middle one.
 */
class SnowDepthReader @Inject constructor(private val client: OkHttpClient) {

    /** Null means NOAA shows no snow there. */
    suspend fun read(lat: Double, lon: Double, validTime: LocalDateTime?): SnowDepthClass? =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(NohrscRepository.pointImageUrl(lat, lon, validTime))
                .build()
            client.newCall(request).execute().use { response ->
                val bytes = response.body?.bytes()
                if (!response.isSuccessful || bytes == null) throw IOException("HTTP ${response.code}")
                val image = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw IOException("Not an image")
                val rgb = image.getPixel(image.width / 2, image.height / 2) and 0xFFFFFF
                if (rgb == SnowDepthClass.NO_SNOW_RGB) null
                else SnowDepthClass.fromRgb(rgb) ?: throw IOException("Unknown colour")
            }
        }
}
