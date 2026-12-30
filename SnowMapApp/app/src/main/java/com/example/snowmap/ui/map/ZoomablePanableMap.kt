package com.example.snowmap.ui.map

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest

@Composable
fun ZoomablePanableMap(
    imageUrl: String,
    pendingScale: Float,
    pendingOffsetX: Float,
    pendingOffsetY: Float,
    onPendingTransform: (panX: Float, panY: Float, scale: Float) -> Unit,
    onGestureEnd: (panX: Float, panY: Float, scale: Float, cx: Float, cy: Float) -> Unit,
    onSizeChanged: (width: Int, height: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var isLoading by remember(imageUrl) { mutableStateOf(true) }
    var hasError by remember(imageUrl) { mutableStateOf(false) }
    var retryKey by remember { mutableStateOf(0) }

    Box(
        modifier = modifier.clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(imageUrl)
                .crossfade(300)
                .setParameter("retry_key", retryKey)
                .build(),
            contentDescription = "NOHRSC Snow Map",
            contentScale = ContentScale.Fit,
            onState = { state ->
                isLoading = state is AsyncImagePainter.State.Loading
                hasError = state is AsyncImagePainter.State.Error
            },
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    onSizeChanged(size.width, size.height)
                }
                .pointerInput(imageUrl) {
                    awaitEachGesture {
                        // Wait for the first pointer down
                        awaitFirstDown(requireUnconsumed = false)

                        var totalPan = Offset.Zero
                        var totalScale = 1f
                        var lastCentroid = Offset.Zero

                        // Process pointer events until all fingers lift
                        do {
                            val event = awaitPointerEvent()
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)

                            totalPan += panChange
                            totalScale *= zoomChange
                            // Only update centroid if it is a valid (specified) position
                            if (centroid != Offset.Unspecified) {
                                lastCentroid = centroid
                            }

                            // Update VM for live visual feedback
                            onPendingTransform(totalPan.x, totalPan.y, totalScale)

                            // Consume events to prevent parent scrolling
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })

                        // All fingers lifted — commit the gesture
                        onGestureEnd(
                            totalPan.x,
                            totalPan.y,
                            totalScale,
                            lastCentroid.x,
                            lastCentroid.y
                        )
                    }
                }
                // After pointerInput, so finger movement is measured on screen, not on the moving map
                .graphicsLayer(
                    scaleX = pendingScale,
                    scaleY = pendingScale,
                    translationX = pendingOffsetX,
                    translationY = pendingOffsetY
                )
        )

        // Loading indicator (semi-transparent overlay)
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(48.dp),
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Error state
        if (hasError) {
            androidx.compose.foundation.layout.Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "No data available for this date/time",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
                TextButton(onClick = { retryKey++ }) {
                    Text("Retry")
                }
            }
        }
    }
}
