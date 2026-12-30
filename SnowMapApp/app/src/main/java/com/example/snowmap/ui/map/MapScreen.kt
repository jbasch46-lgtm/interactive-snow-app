package com.example.snowmap.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.snowmap.data.model.MapLayer
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.format.DateTimeFormatter

private val DAY_FORMATTER = DateTimeFormatter.ofPattern("MMM d, yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    viewModel: MapViewModel = hiltViewModel()
) {
    val request by viewModel.request.collectAsStateWithLifecycle()
    val mapImageUrl by viewModel.mapImageUrl.collectAsStateWithLifecycle()
    val legendUrl by viewModel.legendUrl.collectAsStateWithLifecycle()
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

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = request.layer.displayName,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = request.validTime?.let { "Morning of " + it.format(DAY_FORMATTER) }
                                ?: "Latest from NOAA",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                },
                actions = {
                    // GPS center button
                    IconButton(onClick = {
                        val hasFine = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        val hasCoarse = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED

                        if (hasFine || hasCoarse) {
                            scope.launch {
                                fetchAndCenterLocation(context, viewModel, snackbarHostState)
                            }
                        } else {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "Center on my location"
                        )
                    }
                    IconButton(onClick = { viewModel.openOptions() }) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Area, day, units and other maps"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        bottomBar = {
            DepthCard(
                spot = viewModel.spot,
                metric = request.metric,
                showKey = request.layer == MapLayer.SNOW_DEPTH,
                onRetry = { viewModel.readDepth(it.lat, it.lon) }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                ZoomablePanableMap(
                    imageUrl = mapImageUrl,
                    imageBounds = request.bounds,
                    viewBounds = viewModel.viewBounds,
                    marker = viewModel.spot?.let { Offset(it.lon.toFloat(), it.lat.toFloat()) },
                    onTap = viewModel::readDepth,
                    onGesture = viewModel::onGesture,
                    onGestureEnd = viewModel::onGestureEnd,
                    onSizeChanged = viewModel::setImageSize,
                    modifier = Modifier.fillMaxSize()
                )

                // The other maps have their own scales, so show NOAA's legend for those
                if (request.layer != MapLayer.SNOW_DEPTH) {
                    LegendPanel(
                        legendUrl = legendUrl,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    )
                }
            }
        }
    }
}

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
