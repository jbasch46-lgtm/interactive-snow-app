package com.example.snowmap.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.snowmap.data.model.SnowDepthClass

/** The snow depth at the chosen place, in large type, above the colour key for the map. */
@Composable
fun DepthCard(
    spot: Spot?,
    metric: Boolean,
    showKey: Boolean,
    onRetry: (Spot) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(tonalElevation = 2.dp, modifier = modifier.fillMaxWidth()) {
        Column(
            Modifier
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (spot == null) "Snow depth" else "Snow depth at the red dot",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when (val reading = spot?.reading) {
                            null -> "Tap the map to check a place"
                            DepthReading.Loading -> "Checking…"
                            DepthReading.Failed -> "Could not reach NOAA"
                            is DepthReading.Known -> reading.depth?.label(metric) ?: "No snow shown"
                        },
                        style = if (spot?.reading is DepthReading.Known) {
                            MaterialTheme.typography.headlineMedium
                        } else {
                            MaterialTheme.typography.titleLarge
                        }
                    )
                }
                if (spot?.reading == DepthReading.Failed) {
                    TextButton(onClick = { onRetry(spot) }) { Text("Retry") }
                }
            }
            if (showKey) DepthKey(metric, Modifier.padding(top = 12.dp))
        }
    }
}

/** NOHRSC's colours for depths people meet outside high mountains; deeper ones share the end. */
@Composable
private fun DepthKey(metric: Boolean, modifier: Modifier = Modifier) {
    val shown = SnowDepthClass.entries.filter { it <= SnowDepthClass.C8 }
    // Lower edge of each colour
    val edges = if (metric) {
        listOf("0", "", "1", "5", "10", "25", "50", "100", "150 cm")
    } else {
        listOf("0", "", "0.4", "2", "4", "10", "20", "39", "59 in")
    }
    Row(modifier.fillMaxWidth()) {
        shown.zip(edges).forEach { (depth, edge) ->
            Column(Modifier.weight(1f)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .background(Color(0xFF000000 or depth.rgb.toLong()))
                )
                Text(edge, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}
