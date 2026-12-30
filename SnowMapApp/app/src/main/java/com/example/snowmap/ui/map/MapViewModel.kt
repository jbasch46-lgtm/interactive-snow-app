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
import com.example.snowmap.data.remote.SnowPointRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class MapViewModel @Inject constructor(
    private val snowPoints: SnowPointRepository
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

    // --- Snow numbers at the crosshair (the center of the map) ---
    private val pointRetry = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val point: StateFlow<PointState> = combine(
        _request.map { it.bounds.centerLat to it.bounds.centerLon }.distinctUntilChanged(),
        pointRetry
    ) { center, _ -> center }
        .transformLatest { (lat, lon) ->
            emit(PointState.Loading(lat, lon))
            delay(500) // wait for the map to settle
            emit(
                try {
                    PointState.Ready(lat, lon, snowPoints.fetch(lat, lon))
                } catch (e: IOException) {
                    PointState.Failed(lat, lon)
                }
            )
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            PointState.Loading(
                MapBounds.CONUS_DEFAULT.centerLat,
                MapBounds.CONUS_DEFAULT.centerLon
            )
        )

    fun retryPoint() { pointRetry.update { it + 1 } }

    // --- Transient gesture state (GPU-only graphicsLayer transforms) ---
    // These provide instant visual feedback during an active gesture.
    // They are reset to identity on gesture end.
    var pendingScale by mutableStateOf(1f)
        private set
    var pendingOffsetX by mutableStateOf(0f)
        private set
    var pendingOffsetY by mutableStateOf(0f)
        private set

    // --- Image layout size (set from BoxWithConstraints) ---
    private var imageWidthPx: Int = 800
    private var imageHeightPx: Int = 500

    // --- UI state ---
    var showLayerSheet by mutableStateOf(false)
        private set

    // --- Actions ---

    fun selectLayer(layer: MapLayer) = updateRequest { copy(layer = layer) }

    fun setDate(date: LocalDate) {
        val clamped = date.coerceIn(MapRequest.EARLIEST_DATE, LocalDate.now())
        updateRequest { copy(date = clamped) }
    }

    fun setHour(hour: Int) {
        require(hour in MapRequest.VALID_HOURS) { "Hour must be one of ${MapRequest.VALID_HOURS}" }
        updateRequest { copy(hour = hour) }
    }

    fun toggleMetric() = updateRequest { copy(metric = !metric) }

    fun stepDateForward() = setDate(_request.value.date.plusDays(1))

    fun stepDateBack() = setDate(_request.value.date.minusDays(1))

    fun resetView() = updateRequest { copy(bounds = MapBounds.CONUS_DEFAULT) }

    fun setImageSize(widthPx: Int, heightPx: Int) {
        if (widthPx > 0 && heightPx > 0 &&
            (widthPx != imageWidthPx || heightPx != imageHeightPx)
        ) {
            imageWidthPx = widthPx
            imageHeightPx = heightPx
            updateRequest { copy(widthPx = widthPx, heightPx = heightPx) }
        }
    }

    /** Called every frame during a gesture to update the visual-only transform. */
    fun updatePendingTransform(panX: Float, panY: Float, scale: Float) {
        pendingScale = scale.coerceIn(0.2f, 5f)
        pendingOffsetX = panX
        pendingOffsetY = panY
    }

    /**
     * Called once when the user lifts all fingers.
     * Resets visual transforms and fires a new map request with updated bounds.
     */
    fun onGestureEnd(
        totalPanX: Float,
        totalPanY: Float,
        totalScale: Float,
        focusCx: Float,
        focusCy: Float
    ) {
        // Reset visual state first so the new image loads without any transform
        pendingScale = 1f
        pendingOffsetX = 0f
        pendingOffsetY = 0f

        // A plain tap leaves the map where it is
        if (totalPanX == 0f && totalPanY == 0f && totalScale == 1f) return

        val newBounds = BoundsCalculator.applyPanAndZoom(
            bounds = _request.value.bounds,
            panX = totalPanX,
            panY = totalPanY,
            scale = totalScale,
            cx = focusCx,
            cy = focusCy,
            w = imageWidthPx,
            h = imageHeightPx
        )
        updateRequest { copy(bounds = newBounds) }
    }

    fun openLayerSheet() { showLayerSheet = true }
    fun closeLayerSheet() { showLayerSheet = false }

    /**
     * Centers the map on [lat]/[lon] with a ~100 mile radius visible.
     * 100 miles ≈ 1.45° latitude; longitude degrees shrink with cos(lat),
     * so we scale accordingly to keep a roughly square view.
     */
    fun centerOnLocation(lat: Double, lon: Double) {
        val halfLat = 1.45  // ~100 miles in degrees latitude
        val halfLon = halfLat / Math.cos(Math.toRadians(lat)).coerceIn(0.1, 1.0)
        val newBounds = MapBounds(
            minX = lon - halfLon,
            maxX = lon + halfLon,
            minY = lat - halfLat,
            maxY = lat + halfLat
        ).clamp()
        updateRequest { copy(bounds = newBounds) }
    }

    private fun updateRequest(transform: MapRequest.() -> MapRequest) {
        _request.update { it.transform() }
    }
}
