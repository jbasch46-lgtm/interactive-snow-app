package com.example.snowmap.data.remote

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Latest analysis values at one spot. Null means the analysis has no data there. */
data class SnowPoint(val depthMeters: Double?, val sweMillimeters: Double?)

/** Reads NOAA's National Snow Analysis map service, which covers the lower 48 states. */
class SnowPointRepository @Inject constructor(okHttpClient: OkHttpClient) {

    // This service often takes 20-40 seconds to answer
    private val client = okHttpClient.newBuilder()
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(75, TimeUnit.SECONDS)
        .build()

    suspend fun fetch(lat: Double, lon: Double): SnowPoint =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(Request.Builder().url(url(lat, lon)).build())
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        response.use {
                            if (!it.isSuccessful) throw IOException("HTTP ${it.code}")
                            continuation.resume(parse(it.body?.string().orEmpty()))
                        }
                    } catch (e: IOException) {
                        continuation.resumeWithException(e)
                    } catch (e: JSONException) {
                        continuation.resumeWithException(IOException(e))
                    }
                }
            })
        }

    private fun url(lat: Double, lon: Double): String = String.format(
        Locale.US,
        "%s/identify?f=json&geometry=%.4f,%.4f&geometryType=esriGeometryPoint&sr=4326" +
            "&layers=all:%d,%d&tolerance=1&mapExtent=%.4f,%.4f,%.4f,%.4f" +
            "&imageDisplay=400,400,96&returnGeometry=false",
        SERVICE, lon, lat, DEPTH_LAYER, SWE_LAYER, lon - 0.5, lat - 0.5, lon + 0.5, lat + 0.5
    )

    private fun parse(body: String): SnowPoint {
        val json = JSONObject(body)
        // The service reports failures as HTTP 200 with no "results"
        val results = json.getJSONArray("results")
        val values = (0 until results.length()).map { results.getJSONObject(it) }.associate {
            it.getInt("layerId") to
                it.getJSONObject("attributes").optString("Service Pixel Value").toDoubleOrNull()
        }
        return SnowPoint(values[DEPTH_LAYER], values[SWE_LAYER])
    }

    private companion object {
        const val SERVICE = "https://mapservices.weather.noaa.gov/raster/rest/services/" +
            "snow/NOHRSC_Snow_Analysis/MapServer"
        const val DEPTH_LAYER = 3 // meters
        const val SWE_LAYER = 7   // millimeters
    }
}
