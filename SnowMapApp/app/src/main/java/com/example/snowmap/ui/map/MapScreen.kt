package com.example.snowmap.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.snowmap.data.model.MapBounds
import com.example.snowmap.data.model.MapLayer
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val DAY_FORMATTER = DateTimeFormatter.ofPattern("EEEE, MMM d, h a")
private val OLD_DAY_FORMATTER = DateTimeFormatter.ofPattern("MMM d, yyyy, h a")

@Composable
fun MapScreen(
    viewModel: MapViewModel = hiltViewModel()
) {
    val request by viewModel.request.collectAsStateWithLifecycle()
    val mapImageUrl by viewModel.mapImageUrl.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Permission launcher — fired when user taps the GPS button without permission
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                      permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            // Permission just granted — fetch location immediately
            scope.launch {
                fetchAndCenterLocation(context, viewModel, snackbarHostState)
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Location permission denied")
            }
        }
    }

    if (viewModel.showOptions) {
        OptionsSheet(
            request = request,
            onArea = { viewModel.showArea(it); viewModel.closeOptions() },
            onDate = { viewModel.setDate(it) },
            onMetric = { viewModel.setMetric(it) },
            onLayer = { viewModel.selectLayer(it); viewModel.closeOptions() },
            onDismiss = { viewModel.closeOptions() }
        )
    }

    val centerOnMe: () -> Unit = {
        val granted = listOf(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION
        ).any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        if (granted) {
            scope.launch { fetchAndCenterLocation(context, viewModel, snackbarHostState) }
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val gridState = viewModel.gridState
    val grid = (gridState as? GridState.Ready)?.grid
    val view = viewModel.viewBounds
    var pictureLoading by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            DepthHeader(
                state = gridState,
                depthMm = grid?.depthMm(view.centerLat, view.centerLon),
                metric = request.metric,
                onRetry = viewModel::loadGrid
            )
        },
        bottomBar = {
            Column {
                if (viewModel.showLegend && !viewModel.showsPicture) DepthLegend(request.metric)
                DayBar(
                    // The grid's hour only holds for the depth map
                    label = dayLabel(
                        if (request.layer == MapLayer.SNOW_DEPTH) grid?.validTime ?: request.validTime
                        else request.validTime
                    ),
                    canGoForward = request.validTime != null,
                    onBack = { viewModel.stepDay(-1) },
                    onForward = { viewModel.stepDay(1) }
                )
            }
        }
    ) { paddingValues ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            SnowMap(
                grid = grid ?: viewModel.lastGrid,
                showSnow = grid != null && !viewModel.showsPicture,
                showCityDepths = grid != null && request.layer == MapLayer.SNOW_DEPTH,
                picture = if (viewModel.showsPicture) {
                    MapPicture(mapImageUrl, request.bounds, request.layer.zeroRgb)
                } else {
                    null
                },
                settledBounds = request.bounds,
                viewBounds = view,
                metric = request.metric,
                onGesture = viewModel::onGesture,
                onGestureEnd = viewModel::onGestureEnd,
                onTap = viewModel::centerOn,
                onSizeChanged = viewModel::setImageSize,
                onPictureLoading = { pictureLoading = it },
                onPictureError = {
                    scope.launch { snackbarHostState.showSnackbar("Could not load this map from NOAA") }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (request.layer != MapLayer.SNOW_DEPTH) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        request.layer.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            if (pictureLoading) {
                CircularProgressIndicator(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(28.dp)
                )
            }
            if (viewModel.showLegend && viewModel.showsPicture) {
                PictureLegend(
                    viewModel.legendUrl,
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
            ) {
                MapButton(Icons.Default.Home, "Back to the Northeast") {
                    viewModel.showArea(MapBounds.NORTHEAST)
                }
                MapButton(Icons.Default.MyLocation, "Center on my location", centerOnMe)
                MapButton(
                    Icons.Default.Palette,
                    if (viewModel.showLegend) "Hide legend" else "Show legend",
                    viewModel::toggleLegend
                )
                FloatingActionButton(
                    onClick = { viewModel.openOptions() },
                    shape = CircleShape,
                    containerColor = Color(0xFF9B0000),
                    contentColor = Color.White
                ) {
                    Icon(Icons.Default.Menu, "Area, day, units and other maps")
                }
            }
        }
    }
}

@Composable
private fun MapButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = Color(0x99303030),
            contentColor = Color(0xFFFFF3E0)
        ),
        modifier = Modifier.size(48.dp)
    ) {
        Icon(icon, label, Modifier.size(28.dp))
    }
}

/** [utc] in the phone's time zone, or "Latest" while that time is not known yet. */
private fun dayLabel(utc: LocalDateTime?): String =
    utc?.atZone(ZoneOffset.UTC)?.withZoneSameInstant(ZoneId.systemDefault())?.let {
        it.format(if (it.year == LocalDate.now().year) DAY_FORMATTER else OLD_DAY_FORMATTER)
    } ?: "Latest"

/** Fetches the current best location and centers the map on it. Caller must ensure permission. */
@SuppressLint("MissingPermission")
private suspend fun fetchAndCenterLocation(
    context: android.content.Context,
    viewModel: MapViewModel,
    snackbarHostState: SnackbarHostState
) {
    try {
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        val location = fusedClient
            .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
            .await()
        if (location != null) {
            viewModel.centerOnLocation(location.latitude, location.longitude)
        } else {
            snackbarHostState.showSnackbar("Could not get location — try again")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        snackbarHostState.showSnackbar("Location error: ${e.localizedMessage}")
    }
}
