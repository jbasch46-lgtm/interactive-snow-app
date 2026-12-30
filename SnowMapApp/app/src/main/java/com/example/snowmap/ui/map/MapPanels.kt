package com.example.snowmap.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.snowmap.data.model.SnowColors

/** The snow depth under the cross. */
@Composable
fun DepthHeader(state: GridState, depthMm: Int?, metric: Boolean, onRetry: () -> Unit) {
    Surface(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .statusBarsPadding()
                .height(72.dp)
                .padding(horizontal = 16.dp)
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text("Snow depth", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "NOAA",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(18.dp))
            when {
                state is GridState.Ready && depthMm != null -> {
                    Text(SnowColors.number(depthMm, metric), fontSize = 38.sp)
                    Text(
                        " " + SnowColors.unit(metric),
                        fontSize = 26.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                state is GridState.Ready -> Text("Water, or outside NOAA's area")
                state == GridState.Loading -> {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Text("Loading", Modifier.padding(start = 12.dp))
                }
                state == GridState.PicturesOnly ->
                    Text("NOAA only has numbers for the past month")
                else -> {
                    Text("Could not load NOAA's data", Modifier.weight(1f))
                    TextButton(onClick = onRetry) { Text("Retry") }
                }
            }
        }
    }
}

/** The day on the map, with arrows to the days around it. */
@Composable
fun DayBar(label: String, canGoForward: Boolean, onBack: () -> Unit, onForward: () -> Unit) {
    Surface(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous day")
            }
            Text(
                label,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onForward, enabled = canGoForward) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next day")
            }
        }
    }
}

@Composable
fun DepthLegend(metric: Boolean) {
    val marks = SnowColors.legend(metric)
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(marks.map { (_, mm) -> Color(SnowColors.colorFor(mm)) })
            )
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        marks.forEach { (label, _) ->
            Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** NOAA's own legend, for the maps that come as pictures. */
@Composable
fun PictureLegend(url: String?, modifier: Modifier = Modifier) {
    Surface(color = Color.White, shape = RoundedCornerShape(8.dp), modifier = modifier) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(122.dp, 310.dp)) {
            if (url == null) {
                Text("Loading legend", color = Color.Black, style = MaterialTheme.typography.labelSmall)
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(false).build(),
                    contentDescription = "Map legend",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                )
            }
        }
    }
}
