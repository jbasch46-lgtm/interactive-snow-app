package com.example.snowmap.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    viewModel: MapViewModel = hiltViewModel()
) {
    val request by viewModel.request.collectAsStateWithLifecycle()
    val mapImageUrl by viewModel.mapImageUrl.collectAsStateWithLifecycle()
    val legendUrl by viewModel.legendUrl.collectAsStateWithLifecycle()
    val point by viewModel.point.collectAsStateWithLifecycle()
    val density = LocalDensity.current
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

    // On first launch, auto-center on GPS if permission is already granted
    LaunchedEffect(Unit) {
        val hasFine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            fetchAndCenterLocation(context, viewModel, snackbarHostState)
        }
    }

    if (viewModel.showLayerSheet) {
        LayerSelectorSheet(
            currentLayer = request.layer,
            onLayerSelected = { viewModel.selectLayer(it) },
            onDismiss = { viewModel.closeLayerSheet() }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "NOHRSC Snow Maps",
                        style = MaterialTheme.typography.titleMedium
                    )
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
                    // Units toggle
                    TextButton(onClick = { viewModel.toggleMetric() }) {
                        Text(
                            text = if (request.metric) "Metric" else "US",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    // Reset view
                    IconButton(onClick = { viewModel.resetView() }) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset to CONUS view"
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
            DateTimePicker(
                currentDate = request.date,
                currentHour = request.hour,
                onDateChanged = { viewModel.setDate(it) },
                onHourChanged = { viewModel.setHour(it) },
                onStepBack = { viewModel.stepDateBack() },
                onStepForward = { viewModel.stepDateForward() }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { viewModel.openLayerSheet() },
                icon = {
                    Icon(Icons.Default.Layers, contentDescription = null)
                },
                text = { Text(request.layer.displayName) }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize()
            ) {
                val widthPx = with(density) { maxWidth.roundToPx() }
                val heightPx = with(density) { maxHeight.roundToPx() }

                LaunchedEffect(widthPx, heightPx) {
                    viewModel.setImageSize(widthPx, heightPx)
                }

                ZoomablePanableMap(
                    imageUrl = mapImageUrl,
                    pendingScale = viewModel.pendingScale,
                    pendingOffsetX = viewModel.pendingOffsetX,
                    pendingOffsetY = viewModel.pendingOffsetY,
                    onPendingTransform = { panX, panY, scale ->
                        viewModel.updatePendingTransform(panX, panY, scale)
                    },
                    onGestureEnd = { panX, panY, scale, cx, cy ->
                        viewModel.onGestureEnd(panX, panY, scale, cx, cy)
                    },
                    onSizeChanged = { w, h -> viewModel.setImageSize(w, h) },
                    modifier = Modifier.fillMaxSize()
                )

                Crosshair(modifier = Modifier.align(Alignment.Center))

                PointReadout(
                    state = point,
                    moving = viewModel.pendingScale != 1f ||
                        viewModel.pendingOffsetX != 0f || viewModel.pendingOffsetY != 0f,
                    metric = request.metric,
                    isPastDate = request.date != LocalDate.now(),
                    onRetry = { viewModel.retryPoint() },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(8.dp)
                )

                // Legend panel (floating, bottom-right)
                LegendPanel(
                    legendUrl = legendUrl,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 8.dp, bottom = 80.dp) // above FAB
                )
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
    } catch (e: Exception) {
        snackbarHostState.showSnackbar("Location error: ${e.localizedMessage}")
    }
}
