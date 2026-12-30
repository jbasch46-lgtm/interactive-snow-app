package com.example.snowmap.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.snowmap.data.remote.SnowPoint
import java.util.Locale
import kotlin.math.abs

sealed interface PointState {
    val lat: Double
    val lon: Double

    data class Loading(override val lat: Double, override val lon: Double) : PointState
    data class Ready(
        override val lat: Double,
        override val lon: Double,
        val value: SnowPoint
    ) : PointState
    data class Failed(override val lat: Double, override val lon: Double) : PointState
}

/** Marks the exact center of the map, which is the spot the readout describes. */
@Composable
fun Crosshair(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(44.dp)) {
        val gap = 6.dp.toPx()
        // White underneath and black on top stays visible over any map color
        listOf(Color.White to 4.dp.toPx(), Color.Black to 2.dp.toPx()).forEach { (color, width) ->
            listOf(Offset(1f, 0f), Offset(-1f, 0f), Offset(0f, 1f), Offset(0f, -1f)).forEach {
                drawLine(
                    color = color,
                    start = center + it * gap,
                    end = center + it * (size.width / 2),
                    strokeWidth = width,
                    cap = StrokeCap.Round
                )
            }
            drawCircle(color = color, radius = gap, style = Stroke(width))
        }
    }
}

@Composable
fun PointReadout(
    state: PointState,
    moving: Boolean,
    metric: Boolean,
    isPastDate: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clickable(enabled = state is PointState.Failed, onClick = onRetry)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            val text = when {
                moving -> "Release to read this spot"
                state is PointState.Loading -> "Reading snow data…"
                state is PointState.Ready -> describe(state.value, metric)
                else -> "Couldn't read snow data. Tap to retry"
            }
            Text(text = text, style = MaterialTheme.typography.titleSmall)
            if (!moving) {
                Text(
                    text = coordinates(state.lat, state.lon) +
                        if (isPastDate) " · latest values, not the map date"
                        else " · latest analysis",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

private fun describe(point: SnowPoint, metric: Boolean): String {
    if (point.depthMeters == null && point.sweMillimeters == null) {
        return "No snow data here (lower 48 only)"
    }
    val depth = point.depthMeters?.let {
        if (metric) "%.0f cm".format(it * 100) else "%.1f in".format(it * 39.3701)
    } ?: "n/a"
    val swe = point.sweMillimeters?.let {
        if (metric) "%.0f mm".format(it) else "%.2f in".format(it / 25.4)
    } ?: "n/a"
    return "Depth $depth · Water $swe"
}

private fun coordinates(lat: Double, lon: Double): String = String.format(
    Locale.US, "%.2f°%s %.2f°%s",
    abs(lat), if (lat >= 0) "N" else "S",
    abs(lon), if (lon >= 0) "E" else "W"
)
