package com.example.snowmap.ui.map

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.snowmap.data.model.MapBounds
import com.example.snowmap.data.model.MapLayer
import com.example.snowmap.data.model.MapRequest
import com.example.snowmap.data.remote.BoundsCalculator
import com.example.snowmap.data.remote.NohrscRepository
import com.example.snowmap.data.model.SnowDepthClass
import com.example.snowmap.data.remote.SnowDepthReader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject

sealed interface DepthReading {
    data object Loading : DepthReading
    data object Failed : DepthReading
    /** [depth] is null where NOAA shows no snow. */
    data class Known(val depth: SnowDepthClass?) : DepthReading
}

data class Spot(val lat: Double, val lon: Double, val reading: DepthReading)

@HiltViewModel
class MapViewModel @Inject constructor(
    private val depthReader: SnowDepthReader
) : ViewModel() {

    // --- Core map request state ---
    private val _request = MutableStateFlow(MapRequest())
    val request: StateFlow<MapRequest> = _request.asStateFlow()

    // --- Derived URL strings ---
    val mapImageUrl: StateFlow<String> = _request
        .map { NohrscRepository.mapImageUrl(it) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val legendUrl: StateFlow<String> = _request
        .map { NohrscRepository.legendUrl(it) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    /**
     * What the screen shows right now. It follows the fingers during a gesture; the request
     * (and so the download) only catches up when the fingers lift.
     */
    var viewBounds by mutableStateOf(MapBounds.NORTHEAST)
        private set

    // --- Map size on screen ---
    private var mapWidthPx = 0
    private var mapHeightPx = 0

    // --- The place whose snow depth is shown ---
    var spot by mutableStateOf<Spot?>(null)
        private set
    private var depthJob: Job? = null

    // --- UI state ---
    var showOptions by mutableStateOf(false)
        private set

    // --- Actions ---

    fun selectLayer(layer: MapLayer) = updateRequest { copy(layer = layer) }

    fun setDate(date: LocalDate) {
        updateRequest { copy(validTime = MapRequest.timeOn(date)) }
        spot?.let { readDepth(it.lat, it.lon) }
    }

    fun setMetric(metric: Boolean) = updateRequest { copy(metric = metric) }

    fun showArea(area: MapBounds) = moveTo(area)

    fun setImageSize(widthPx: Int, heightPx: Int) {
        if (widthPx <= 0 || heightPx <= 0 || (widthPx == mapWidthPx && heightPx == mapHeightPx)) return
        mapWidthPx = widthPx
        mapHeightPx = heightPx
        viewBounds = viewBounds.withAspect(widthPx, heightPx)
        updateRequest { copy(widthPx = widthPx, heightPx = heightPx, bounds = viewBounds) }
    }

    fun onGesture(panX: Float, panY: Float, zoom: Float, cx: Float, cy: Float) {
        viewBounds = BoundsCalculator.applyPanAndZoom(
            viewBounds, panX, panY, zoom, cx, cy, mapWidthPx, mapHeightPx
        )
    }

    /** Fingers lifted: download the map for where the view ended up. */
    fun onGestureEnd() = updateRequest { copy(bounds = viewBounds) }

    fun openOptions() { showOptions = true }
    fun closeOptions() { showOptions = false }

    /**
     * Centers the map on [lat]/[lon] with a ~100 mile radius visible.
     * 100 miles ≈ 1.45° latitude; longitude degrees shrink with cos(lat),
     * so we scale accordingly to keep a roughly square view.
     */
    fun centerOnLocation(lat: Double, lon: Double) {
        val halfLat = 1.45  // ~100 miles in degrees latitude
        val halfLon = halfLat / Math.cos(Math.toRadians(lat)).coerceIn(0.1, 1.0)
        readDepth(lat, lon)
        moveTo(MapBounds(lon - halfLon, lon + halfLon, lat - halfLat, lat + halfLat))
    }

    /** Looks up the snow depth at a place and marks it on the map. */
    fun readDepth(lat: Double, lon: Double) {
        depthJob?.cancel()
        spot = Spot(lat, lon, DepthReading.Loading)
        val time = _request.value.validTime
        depthJob = viewModelScope.launch {
            val reading = try {
                DepthReading.Known(depthReader.read(lat, lon, time))
            } catch (e: IOException) {
                DepthReading.Failed
            }
            spot = Spot(lat, lon, reading)
        }
    }

    private fun moveTo(bounds: MapBounds) {
        viewBounds = bounds.withAspect(mapWidthPx, mapHeightPx)
        updateRequest { copy(bounds = viewBounds) }
    }

    private fun updateRequest(transform: MapRequest.() -> MapRequest) {
        _request.update { it.transform() }
    }
}
