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
import com.example.snowmap.data.remote.NoGridException
import com.example.snowmap.data.remote.SnowGrid
import com.example.snowmap.data.remote.SnowRepository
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

/** Where the depth numbers and the snow on the map come from. */
sealed interface GridState {
    data object Loading : GridState
    data object Failed : GridState
    /** Too long ago: NOAA only has pictures left. */
    data object PicturesOnly : GridState
    data class Ready(val grid: SnowGrid) : GridState
}

@HiltViewModel
class MapViewModel @Inject constructor(
    private val snow: SnowRepository
) : ViewModel() {

    // --- Core map request state ---
    private val _request = MutableStateFlow(MapRequest())
    val request: StateFlow<MapRequest> = _request.asStateFlow()

    // --- Derived URL strings ---
    val mapImageUrl: StateFlow<String> = _request
        .map { NohrscRepository.mapImageUrl(it) }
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

    // --- Snow depth grid ---
    var gridState by mutableStateOf<GridState>(GridState.Loading)
        private set
    /** The last grid that loaded. It keeps land and water on the map while another one loads. */
    var lastGrid by mutableStateOf<SnowGrid?>(null)
        private set
    private var gridJob: Job? = null

    /** Null while closed or loading. */
    var legendUrl by mutableStateOf<String?>(null)
        private set
    private var legendJob: Job? = null

    // --- UI state ---
    var showOptions by mutableStateOf(false)
        private set

    /** Closed when the app opens, so the map has the whole screen. */
    var showLegend by mutableStateOf(false)
        private set

    init {
        loadGrid()
    }

    // --- Actions ---

    fun selectLayer(layer: MapLayer) {
        updateRequest { copy(layer = layer) }
        loadLegend()
    }

    fun toggleLegend() {
        showLegend = !showLegend
        loadLegend()
    }

    fun setDate(date: LocalDate) {
        updateRequest { copy(validTime = MapRequest.timeOn(date)) }
        loadGrid()
        loadLegend()
    }

    fun stepDay(days: Long) =
        setDate((_request.value.validTime?.toLocalDate() ?: LocalDate.now()).plusDays(days))

    fun setMetric(metric: Boolean) {
        updateRequest { copy(metric = metric) }
        loadLegend()
    }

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
        moveTo(MapBounds(lon - halfLon, lon + halfLon, lat - halfLat, lat + halfLat))
    }

    /** Brings a place under the cross in the middle of the map. */
    fun centerOn(lat: Double, lon: Double) {
        val dLon = lon - viewBounds.centerLon
        val dLat = lat - viewBounds.centerLat
        moveTo(with(viewBounds) { MapBounds(minX + dLon, maxX + dLon, minY + dLat, maxY + dLat) })
    }

    fun loadGrid() {
        gridJob?.cancel()
        gridState = GridState.Loading
        val time = _request.value.validTime
        gridJob = viewModelScope.launch {
            gridState = try {
                val grid = snow.grid(time)
                lastGrid = grid
                GridState.Ready(grid)
            } catch (e: NoGridException) {
                GridState.PicturesOnly
            } catch (e: IOException) {
                GridState.Failed
            }
            loadLegend()
        }
    }

    private fun loadLegend() {
        legendJob?.cancel()
        legendUrl = null
        if (!showLegend || !showsPicture) return
        legendJob = viewModelScope.launch {
            legendUrl = try {
                snow.legendUrl(_request.value)
            } catch (e: IOException) {
                null
            }
        }
    }

    /** True when the map is one of NOAA's pictures instead of the depth grid. */
    val showsPicture: Boolean
        get() = _request.value.layer != MapLayer.SNOW_DEPTH || gridState == GridState.PicturesOnly

    private fun moveTo(bounds: MapBounds) {
        viewBounds = bounds.withAspect(mapWidthPx, mapHeightPx)
        updateRequest { copy(bounds = viewBounds) }
    }

    private fun updateRequest(transform: MapRequest.() -> MapRequest) {
        _request.update { it.transform() }
    }
}
