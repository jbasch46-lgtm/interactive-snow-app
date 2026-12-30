package com.example.snowmap.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.snowmap.data.model.MapBounds
import java.io.IOException
import kotlin.math.roundToInt

private class LoadedMap(val image: ImageBitmap, val bounds: MapBounds)

/**
 * Draws the last downloaded map where it belongs in [viewBounds], so it follows the fingers and
 * stays on screen until the sharper map for the new view has arrived. [marker] is (lon, lat).
 */
@Composable
fun ZoomablePanableMap(
    imageUrl: String,
    imageBounds: MapBounds,
    viewBounds: MapBounds,
    marker: Offset?,
    onGesture: (panX: Float, panY: Float, zoom: Float, cx: Float, cy: Float) -> Unit,
    onGestureEnd: () -> Unit,
    onTap: (lat: Double, lon: Double) -> Unit,
    onSizeChanged: (width: Int, height: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var loaded by remember { mutableStateOf<LoadedMap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var retryKey by remember { mutableIntStateOf(0) }
    val currentOnGesture by rememberUpdatedState(onGesture)
    val currentOnGestureEnd by rememberUpdatedState(onGestureEnd)

    val currentOnTap by rememberUpdatedState(onTap)
    val currentView by rememberUpdatedState(viewBounds)

    LaunchedEffect(imageUrl, retryKey) {
        if (imageUrl.isEmpty()) return@LaunchedEffect
        isLoading = true
        error = null
        val request = ImageRequest.Builder(context).data(imageUrl).allowHardware(false).build()
        when (val result = context.imageLoader.execute(request)) {
            is SuccessResult ->
                loaded = LoadedMap(result.drawable.toBitmap().asImageBitmap(), imageBounds)
            is ErrorResult -> {
                loaded = null
                error = if (result.throwable is IOException) {
                    "Could not reach NOAA. Check your connection."
                } else {
                    "NOAA has no map for this layer and time."
                }
            }
        }
        isLoading = false
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { onSizeChanged(it.width, it.height) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false).position
                    var travelled = Offset.Zero
                    var moved = false
                    do {
                        val event = awaitPointerEvent()
                        val pan = event.calculatePan()
                        val zoom = event.calculateZoom()
                        val centroid = event.calculateCentroid()
                        travelled += pan
                        // Ignore the small wobble of a tap
                        if (travelled.getDistance() > viewConfiguration.touchSlop || zoom != 1f) {
                            moved = true
                        }
                        if (moved && centroid != Offset.Unspecified) {
                            currentOnGesture(pan.x, pan.y, zoom, centroid.x, centroid.y)
                        }
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                    if (moved) {
                        currentOnGestureEnd()
                    } else {
                        val degPerPx = currentView.lonRange / size.width
                        currentOnTap(
                            currentView.maxY - down.y * degPerPx,
                            currentView.minX + down.x * degPerPx
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = "NOHRSC snow map" }
        ) {
            val pxPerDeg = size.width / viewBounds.lonRange
            loaded?.let { map -> drawImage(
                image = map.image,
                dstOffset = IntOffset(
                    ((map.bounds.minX - viewBounds.minX) * pxPerDeg).roundToInt(),
                    ((viewBounds.maxY - map.bounds.maxY) * pxPerDeg).roundToInt()
                ),
                dstSize = IntSize(
                    (map.bounds.lonRange * pxPerDeg).roundToInt(),
                    (map.bounds.latRange * pxPerDeg).roundToInt()
                )
            ) }
            marker?.let { (lon, lat) ->
                val at = Offset(
                    ((lon - viewBounds.minX) * pxPerDeg).toFloat(),
                    ((viewBounds.maxY - lat) * pxPerDeg).toFloat()
                )
                drawCircle(Color.White, 9.dp.toPx(), at)
                drawCircle(Color(0xFFD32F2F), 6.dp.toPx(), at)
            }
        }

        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(48.dp),
                color = MaterialTheme.colorScheme.primary
            )
        }

        error?.let { message ->
            Surface(shape = MaterialTheme.shapes.medium, tonalElevation = 4.dp) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(message, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { retryKey++ }) { Text("Retry") }
                }
            }
        }
    }
}
