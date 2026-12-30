package com.example.snowmap.ui.map

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.snowmap.data.model.CITIES
import com.example.snowmap.data.model.MapBounds
import com.example.snowmap.data.model.MapBounds.Companion.LAT_STRETCH
import com.example.snowmap.data.model.SnowColors
import com.example.snowmap.data.remote.SnowGrid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** One of NOAA's pictures to lay over the map. */
data class MapPicture(val url: String, val bounds: MapBounds, val zeroRgb: Int)

private class Painted(val image: ImageBitmap, val bounds: MapBounds)

private const val MARGIN = 0.2 // painted beyond each edge, so a drag shows map at once
private val CROSS = Color(0xFFFFF3E0)

@Composable
fun SnowMap(
    grid: SnowGrid?,
    showSnow: Boolean,
    showCityDepths: Boolean,
    picture: MapPicture?,
    /** Where the view last came to rest; the map is repainted for this. */
    settledBounds: MapBounds,
    viewBounds: MapBounds,
    metric: Boolean,
    onGesture: (panX: Float, panY: Float, zoom: Float, cx: Float, cy: Float) -> Unit,
    onGestureEnd: () -> Unit,
    onTap: (lat: Double, lon: Double) -> Unit,
    onSizeChanged: (width: Int, height: Int) -> Unit,
    onPictureLoading: (Boolean) -> Unit,
    onPictureError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    val currentOnGesture by rememberUpdatedState(onGesture)
    val currentOnGestureEnd by rememberUpdatedState(onGestureEnd)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentView by rememberUpdatedState(viewBounds)

    val lines by produceState(emptyList<Pair<MapLine, Path>>()) {
        value = withContext(Dispatchers.IO) { loadMapLines(context).map { it to it.toPath() } }
    }
    val cityDepths = remember(grid) { CITIES.map { grid?.depthMm(it.lat, it.lon) } }

    var base by remember { mutableStateOf<Painted?>(null) }
    LaunchedEffect(grid, showSnow, settledBounds, size) {
        if (grid == null || size == IntSize.Zero) return@LaunchedEffect
        val area = with(settledBounds) {
            MapBounds(
                minX - lonRange * MARGIN, maxX + lonRange * MARGIN,
                minY - latRange * MARGIN, maxY + latRange * MARGIN
            )
        }
        val scale = (1 + 2 * MARGIN) / 1.5 // a little coarser than the screen is smoother and faster
        val w = (size.width * scale).roundToInt()
        val h = (size.height * scale).roundToInt()
        base = withContext(Dispatchers.Default) {
            val pixels = GridPainter.paint(grid, area, w, h, showSnow) { ensureActive() }
            Painted(Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap(), area)
        }
    }

    // Another layer or day must not show the previous one's picture
    var overlay by remember(picture?.zeroRgb, picture?.url?.substringBefore("&min_x")) {
        mutableStateOf<Painted?>(null)
    }
    LaunchedEffect(picture) {
        overlay = overlay.takeIf { picture != null }
        onPictureLoading(picture != null)
        if (picture == null) return@LaunchedEffect
        val request = ImageRequest.Builder(context).data(picture.url).allowHardware(false).build()
        when (val result = context.imageLoader.execute(request)) {
            is SuccessResult -> overlay = withContext(Dispatchers.Default) {
                Painted(seeThrough(result.drawable.toBitmap(), picture.zeroRgb), picture.bounds)
            }
            is ErrorResult -> onPictureError()
        }
        onPictureLoading(false)
    }

    Canvas(
        modifier
            .clipToBounds()
            .onSizeChanged {
                size = it
                onSizeChanged(it.width, it.height)
            }
            .semantics { contentDescription = "Snow map" }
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
                        val degPerPx = currentView.lonRange / this@pointerInput.size.width
                        currentOnTap(
                            currentView.maxY - down.y * degPerPx / LAT_STRETCH,
                            currentView.minX + down.x * degPerPx
                        )
                    }
                }
            }
    ) {
        drawRect(Color(SnowColors.LAND))
        base?.let { drawPainted(it, viewBounds, 1f) }
        overlay?.let { drawPainted(it, viewBounds, 0.85f) }
        drawLines(lines, viewBounds)
        drawCities(viewBounds, cityDepths.takeIf { showCityDepths }, metric)
        drawCross()
    }
}

/** Makes NOAA's white background and "none" colour disappear. */
private fun seeThrough(source: Bitmap, zeroRgb: Int): ImageBitmap {
    val pixels = IntArray(source.width * source.height)
    source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
    for (i in pixels.indices) {
        val rgb = pixels[i] and 0xFFFFFF
        if (rgb == 0xFFFFFF || rgb == zeroRgb) pixels[i] = 0
    }
    return Bitmap.createBitmap(pixels, source.width, source.height, Bitmap.Config.ARGB_8888)
        .asImageBitmap()
}

private fun DrawScope.drawPainted(map: Painted, view: MapBounds, alpha: Float) {
    val pxPerLon = size.width / view.lonRange
    val pxPerLat = pxPerLon * LAT_STRETCH
    drawImage(
        image = map.image,
        dstOffset = IntOffset(
            ((map.bounds.minX - view.minX) * pxPerLon).roundToInt(),
            ((view.maxY - map.bounds.maxY) * pxPerLat).roundToInt()
        ),
        dstSize = IntSize(
            (map.bounds.lonRange * pxPerLon).roundToInt(),
            (map.bounds.latRange * pxPerLat).roundToInt()
        ),
        alpha = alpha,
        filterQuality = FilterQuality.Low
    )
}

private fun MapLine.toPath() = Path().also { path ->
    for (i in points.indices step 2) {
        val y = -points[i + 1] * LAT_STRETCH.toFloat()
        if (i == 0) path.moveTo(points[i], y) else path.lineTo(points[i], y)
    }
}

private fun DrawScope.drawLines(lines: List<Pair<MapLine, Path>>, view: MapBounds) {
    val pxPerDeg = (size.width / view.lonRange).toFloat()
    withTransform({
        scale(pxPerDeg, pxPerDeg, Offset.Zero)
        translate(-view.minX.toFloat(), (view.maxY * LAT_STRETCH).toFloat())
    }) {
        val stroke = Stroke(width = 1.3.dp.toPx() / pxPerDeg)
        lines.forEach { (line, path) ->
            if (line.isIn(view)) drawPath(path, Color(0xFF161616), style = stroke)
        }
    }
}

private fun DrawScope.drawCities(view: MapBounds, depths: List<Int?>?, metric: Boolean) {
    val maxRank = when {
        view.lonRange > 25 -> 1
        view.lonRange > 6 -> 2
        else -> 3
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 13.sp.toPx()
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setShadowLayer(3.dp.toPx(), 0f, 0f, android.graphics.Color.BLACK)
    }
    val pxPerLon = size.width / view.lonRange
    val lineHeight = paint.textSize * 1.15f
    // Keep the cross clear
    val taken = mutableListOf(
        RectF(center.x, center.y, center.x, center.y).apply { inset(-30.dp.toPx(), -30.dp.toPx()) }
    )
    CITIES.withIndex().filter { it.value.rank <= maxRank }.sortedBy { it.value.rank }
        .forEach { (i, city) ->
            val x = ((city.lon - view.minX) * pxPerLon).toFloat()
            val y = ((view.maxY - city.lat) * pxPerLon * LAT_STRETCH).toFloat()
            if (x !in 0f..size.width || y !in 0f..size.height) return@forEach
            val half = paint.measureText(city.name) / 2 + 3.dp.toPx()
            val box = RectF(x - half, y - lineHeight, x + half, y + lineHeight)
            if (box.left < 0 || box.right > size.width) return@forEach
            if (taken.any { RectF.intersects(it, box) }) return@forEach
            taken += box
            drawContext.canvas.nativeCanvas.apply {
                drawText(city.name, x, y - 2.dp.toPx(), paint)
                depths?.get(i)?.let {
                    drawText(SnowColors.number(it, metric), x, y + lineHeight - 4.dp.toPx(), paint)
                }
            }
        }
}

private fun DrawScope.drawCross() {
    val gap = 11.dp.toPx()
    val end = 22.dp.toPx()
    listOf(Offset(1f, 0f), Offset(-1f, 0f), Offset(0f, 1f), Offset(0f, -1f)).forEach { d ->
        drawLine(Color.Black.copy(alpha = 0.5f), center + d * gap, center + d * (end + 1.dp.toPx()), 6.dp.toPx())
        drawLine(CROSS, center + d * gap, center + d * end, 4.dp.toPx(), StrokeCap.Butt)
    }
    drawCircle(Color.Black.copy(alpha = 0.5f), 3.5.dp.toPx())
    drawCircle(CROSS, 2.5.dp.toPx())
}
