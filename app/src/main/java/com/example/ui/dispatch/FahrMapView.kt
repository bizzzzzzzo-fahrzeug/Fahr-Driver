package com.example.ui.dispatch

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.BuildConfig
import com.example.R
import com.example.core.AppLanguage
import com.example.core.GeoPoint
import com.example.core.GeoUtils
import com.example.core.PinnedCoordinate
import com.example.core.RouteResult
import com.example.core.TariffCatalog
import com.example.data.Ride
import com.example.ui.components.rememberAsyncDrawableBitmap
import com.example.ui.theme.LocalFahrExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan

data class MapRenderState(
    val driverLocation: GeoPoint,
    val driverBearing: Float,
    val isOnline: Boolean,
    val cityId: String,
    val nearbyRides: List<Ride>,
    val pinnedCoords: Map<String, PinnedCoordinate>,
    val selectedRideId: String?,
    val activeRide: Ride?,
    val approachRoute: RouteResult?,
    val bookedRoute: RouteResult?,
    val language: AppLanguage,
    val fitNonce: Int,
    val zoomDeltaNonce: Int = 0,
    val zoomDeltaStep: Double = 0.0,
)

private const val MAPBOX_TILE_SIZE_PX = 512

fun isMapboxTokenConfigured(): Boolean {
    val token = BuildConfig.MAPBOX_PUBLIC_TOKEN.trim()
    return token.isNotEmpty() &&
        token != "YOUR_MAPBOX_PUBLIC_TOKEN" &&
        token != "MAPBOX_PUBLIC_TOKEN_DEFAULT_VALUE" &&
        !token.startsWith("MY_") &&
        token.startsWith("pk.")
}

private object MapboxTileCache {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    val cache = LruCache<String, ImageBitmap>(112)
    val inFlight = mutableSetOf<String>()
    val failed = mutableSetOf<String>()
}

/**
 * Matches bizzzzzzzo-fahrzeug/Fahr's native Compose Mapbox map:
 * - Uses bundled map_light.jpg / map_dark.jpg backdrop decoded off-main-thread
 * - Overlays crisp Mapbox /tiles/512/{z}/{x}/{y}@2x raster tiles when token is valid
 * - Draws bold yellow booked route + green approach route (dashed fallback)
 * - Draws yellow ring pickup marker, yellow square destination marker
 * - Draws top-down rotated yellow taxi cab silhouette with pulsing radar beacon
 */
@Composable
fun FahrMapView(
    state: MapRenderState,
    onRidePinClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = LocalFahrExtras.current
    val darkTheme = extras.isDark
    val hasToken = remember { isMapboxTokenConfigured() }
    val token = remember { BuildConfig.MAPBOX_PUBLIC_TOKEN.trim() }
    val styleId = if (darkTheme) "navigation-night-v1" else "streets-v12"
    val scope = rememberCoroutineScope()

    val fallbackRes = if (darkTheme) R.drawable.map_dark else R.drawable.map_light
    val fallbackBitmap by rememberAsyncDrawableBitmap(resId = fallbackRes, sampleSize = 2)

    var centerLat by remember { mutableDoubleStateOf(state.driverLocation.lat) }
    var centerLng by remember { mutableDoubleStateOf(state.driverLocation.lng) }
    var zoom by remember { mutableDoubleStateOf(13.2) }
    var tileVersion by remember { mutableIntStateOf(0) }
    var tilesAuthFailed by remember { mutableStateOf(false) }

    val pulseTransition = rememberInfiniteTransition(label = "driverPulse")
    val beaconPhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "beaconPhase",
    )

    // Respond to external zoom +/- buttons
    LaunchedEffect(state.zoomDeltaNonce) {
        if (state.zoomDeltaNonce > 0 && state.zoomDeltaStep != 0.0) {
            zoom = (zoom + state.zoomDeltaStep).coerceIn(8.5, 17.5)
        }
    }

    // Auto-frame driver + nearby rides / active route when fitNonce bumps
    LaunchedEffect(state.fitNonce) {
        val pts = mutableListOf(state.driverLocation)
        if (state.activeRide != null) {
            pts.add(state.activeRide.pickupPoint)
            pts.add(state.activeRide.destPoint)
        } else {
            val focused = state.nearbyRides.firstOrNull { it.id == state.selectedRideId }
            if (focused != null) {
                pts.add(focused.pickupPoint)
                pts.add(focused.destPoint)
            } else {
                state.nearbyRides.forEach { pts.add(it.pickupPoint) }
            }
        }
        if (pts.size == 1) {
            centerLat = pts[0].lat
            centerLng = pts[0].lng
            zoom = 13.6
        } else {
            val minLat = pts.minOf { it.lat }
            val maxLat = pts.maxOf { it.lat }
            val minLng = pts.minOf { it.lng }
            val maxLng = pts.maxOf { it.lng }
            centerLat = (minLat + maxLat) / 2.0 - (maxLat - minLat) * 0.14
            centerLng = (minLng + maxLng) / 2.0
            val spanKm = GeoUtils.haversineKm(GeoPoint(minLat, minLng), GeoPoint(maxLat, maxLng))
            zoom = when {
                spanKm < 1.0 -> 14.8
                spanKm < 2.2 -> 13.9
                spanKm < 4.5 -> 13.0
                spanKm < 9.0 -> 12.1
                spanKm < 18.0 -> 11.2
                spanKm < 36.0 -> 10.2
                else -> 9.3
            }
        }
    }

    val density = LocalDensity.current
    val focusedRide = state.activeRide ?: state.nearbyRides.firstOrNull { it.id == state.selectedRideId }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    zoom = (zoom + ln(gestureZoom.toDouble()) * 1.4).coerceIn(8.5, 17.5)
                    val tilePx = with(density) { 256.dp.toPx().toDouble() }
                    val worldPx = tilePx * 2.0.pow(zoom)
                    val cosLat = cos(Math.toRadians(centerLat)).coerceAtLeast(0.4)
                    val dLng = -(pan.x / worldPx) * 360.0
                    val dLat = (pan.y / worldPx) * 360.0 * cosLat
                    centerLat = (centerLat + dLat).coerceIn(47.0, 55.0)
                    centerLng = (centerLng + dLng).coerceIn(5.0, 15.0)
                }
            },
    ) {
        // Bundled Fahr ivory/night map backdrop (instant visible map, never black)
        fallbackBitmap?.let { bmp ->
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val baseTilePx = with(density) { 256.dp.toPx() }
        val worldPx = baseTilePx.toDouble() * 2.0.pow(zoom)

        fun xWorld(lng: Double, wp: Double = worldPx): Double =
            ((lng + 180.0) / 360.0) * wp

        fun yWorld(lat: Double, wp: Double = worldPx): Double {
            val rad = Math.toRadians(lat.coerceIn(-85.0, 85.0))
            return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * wp
        }

        val centerX = xWorld(centerLng)
        val centerY = yWorld(centerLat)

        fun toScreen(lat: Double, lng: Double): Offset {
            val px = widthPx / 2.0 + (xWorld(lng) - centerX)
            val py = heightPx / 2.0 + (yWorld(lat) - centerY)
            return Offset(px.toFloat(), py.toFloat())
        }

        val tileZ = zoom.toInt().coerceIn(8, 17)
        val tileCount = 1 shl tileZ
        val tileScale = 2.0.pow(zoom - tileZ).toFloat()
        val drawnTilePx = baseTilePx * tileScale
        val tileWorldPx = baseTilePx.toDouble() * tileCount

        val tileCenterX = xWorld(centerLng, tileWorldPx)
        val tileCenterY = yWorld(centerLat, tileWorldPx)

        val minTileX = floor((tileCenterX - widthPx / (2.0 * tileScale)) / baseTilePx).toInt()
        val maxTileX = ceil((tileCenterX + widthPx / (2.0 * tileScale)) / baseTilePx).toInt()
        val minTileY = floor((tileCenterY - heightPx / (2.0 * tileScale)) / baseTilePx).toInt().coerceIn(0, tileCount - 1)
        val maxTileY = ceil((tileCenterY + heightPx / (2.0 * tileScale)) / baseTilePx).toInt().coerceIn(0, tileCount - 1)

        if (hasToken && !tilesAuthFailed) {
            LaunchedEffect(styleId, tileZ, minTileX, maxTileX, minTileY, maxTileY) {
                for (tx in minTileX..maxTileX) {
                    val wrappedX = ((tx % tileCount) + tileCount) % tileCount
                    for (ty in minTileY..maxTileY) {
                        val key = "$styleId/$tileZ/$wrappedX/$ty"
                        val alreadyDone = synchronized(MapboxTileCache) {
                            MapboxTileCache.cache.get(key) != null ||
                                MapboxTileCache.inFlight.contains(key) ||
                                MapboxTileCache.failed.contains(key)
                        }
                        if (alreadyDone) continue
                        synchronized(MapboxTileCache) { MapboxTileCache.inFlight.add(key) }
                        scope.launch(Dispatchers.IO) {
                            val url = "https://api.mapbox.com/styles/v1/mapbox/$styleId/tiles/$MAPBOX_TILE_SIZE_PX/$tileZ/$wrappedX/$ty@2x?access_token=$token"
                            try {
                                val req = Request.Builder().url(url).get().build()
                                MapboxTileCache.client.newCall(req).execute().use { resp ->
                                    if (resp.code == 401 || resp.code == 403) {
                                        withContext(Dispatchers.Main) { tilesAuthFailed = true }
                                        synchronized(MapboxTileCache) { MapboxTileCache.failed.add(key) }
                                        return@use
                                    }
                                    if (!resp.isSuccessful) {
                                        synchronized(MapboxTileCache) { MapboxTileCache.failed.add(key) }
                                        return@use
                                    }
                                    val bytes = resp.body?.bytes()
                                    if (bytes != null && bytes.isNotEmpty()) {
                                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                        if (bmp != null) {
                                            val img = bmp.asImageBitmap()
                                            synchronized(MapboxTileCache) { MapboxTileCache.cache.put(key, img) }
                                            withContext(Dispatchers.Main) { tileVersion++ }
                                        }
                                    }
                                }
                            } catch (_: Exception) {
                                synchronized(MapboxTileCache) { MapboxTileCache.failed.add(key) }
                            } finally {
                                synchronized(MapboxTileCache) { MapboxTileCache.inFlight.remove(key) }
                            }
                        }
                    }
                }
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val ignoredVersion = tileVersion
            if (ignoredVersion < 0) return@Canvas

            // Overlay real Mapbox 512@2x raster tiles
            if (hasToken && !tilesAuthFailed) {
                for (tx in minTileX..maxTileX) {
                    val wrappedX = ((tx % tileCount) + tileCount) % tileCount
                    for (ty in minTileY..maxTileY) {
                        val key = "$styleId/$tileZ/$wrappedX/$ty"
                        val img = synchronized(MapboxTileCache) { MapboxTileCache.cache.get(key) } ?: continue
                        val left = (size.width / 2f + (tx * baseTilePx - tileCenterX) * tileScale).roundToInt()
                        val top = (size.height / 2f + (ty * baseTilePx - tileCenterY) * tileScale).roundToInt()
                        val tileDrawSize = ceil(drawnTilePx).toInt() + 1
                        drawImage(
                            image = img,
                            dstOffset = IntOffset(left, top),
                            dstSize = IntSize(tileDrawSize, tileDrawSize),
                        )
                    }
                }
            }

            // Connector hairlines for spread pins
            if (state.activeRide == null && state.isOnline) {
                state.pinnedCoords.values.filter { it.wasSpread }.forEach { pin ->
                    val orig = toScreen(pin.originalPoint.lat, pin.originalPoint.lng)
                    val disp = toScreen(pin.displayPoint.lat, pin.displayPoint.lng)
                    drawLine(
                        color = extras.mutedForeground.copy(alpha = 0.7f),
                        start = orig,
                        end = disp,
                        strokeWidth = 2.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                    )
                    drawCircle(color = extras.signInk, radius = 4.dp.toPx(), center = orig)
                }
            }

            // Main pickup → destination booked trip route in bold YELLOW with signInk casing
            state.bookedRoute?.takeIf { it.points.size >= 2 }?.let { route ->
                val tripPath = Path().apply {
                    val first = toScreen(route.points.first().lat, route.points.first().lng)
                    moveTo(first.x, first.y)
                    for (i in 1 until route.points.size) {
                        val pt = toScreen(route.points[i].lat, route.points[i].lng)
                        lineTo(pt.x, pt.y)
                    }
                }
                val dash = if (route.isRealStreetRoute) null else PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
                drawPath(
                    path = tripPath,
                    color = extras.signInk,
                    style = Stroke(width = 14f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash),
                )
                drawPath(
                    path = tripPath,
                    color = extras.signFill,
                    style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash),
                )
            }

            // Live driver → pickup approach route in GREEN (contrasts against yellow booking route)
            state.approachRoute?.takeIf { it.points.size >= 2 }?.let { route ->
                val approachPath = Path().apply {
                    val first = toScreen(route.points.first().lat, route.points.first().lng)
                    moveTo(first.x, first.y)
                    for (i in 1 until route.points.size) {
                        val pt = toScreen(route.points[i].lat, route.points[i].lng)
                        lineTo(pt.x, pt.y)
                    }
                }
                val dash = if (route.isRealStreetRoute) null else PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
                drawPath(
                    path = approachPath,
                    color = extras.approachRouteCasing,
                    style = Stroke(width = 14f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash),
                )
                drawPath(
                    path = approachPath,
                    color = extras.approachRoute,
                    style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash),
                )
            }

            // Pickup marker: yellow ring with black dot (matches FahrMap.kt)
            if (focusedRide != null) {
                val pickupPos = toScreen(focusedRide.pickupLat, focusedRide.pickupLng)
                drawCircle(color = extras.signInk, radius = 15.dp.toPx(), center = pickupPos)
                drawCircle(color = extras.signFill, radius = 12.dp.toPx(), center = pickupPos)
                drawCircle(color = extras.signInk, radius = 4.dp.toPx(), center = pickupPos)

                // Destination marker: yellow square with black border
                val destPos = toScreen(focusedRide.destLat, focusedRide.destLng)
                val outer = 20.dp.toPx()
                val inner = 14.dp.toPx()
                drawRect(
                    color = extras.signInk,
                    topLeft = Offset(destPos.x - outer / 2f, destPos.y - outer / 2f),
                    size = Size(outer, outer),
                )
                drawRect(
                    color = extras.signFill,
                    topLeft = Offset(destPos.x - inner / 2f, destPos.y - inner / 2f),
                    size = Size(inner, inner),
                )
            }

            // Live driver taxi marker with pulsing radar ring + top-down cab silhouette
            val carPos = toScreen(state.driverLocation.lat, state.driverLocation.lng)
            val beaconColor = if (state.isOnline) extras.approachRoute else extras.mutedForeground
            val minR = 14.dp.toPx()
            val maxR = if (state.isOnline) 34.dp.toPx() else 22.dp.toPx()
            val waveR = minR + (maxR - minR) * beaconPhase
            drawCircle(
                color = beaconColor.copy(alpha = if (state.isOnline) (1f - beaconPhase) * 0.45f else 0.16f),
                radius = waveR,
                center = carPos,
            )
            drawCircle(
                color = extras.signInk.copy(alpha = 0.28f),
                radius = 18.dp.toPx(),
                center = carPos,
            )
            val cabW = 16.dp.toPx()
            val cabH = 28.dp.toPx()
            rotate(degrees = state.driverBearing, pivot = carPos) {
                drawRoundRect(
                    color = extras.signInk,
                    topLeft = Offset(carPos.x - cabW / 2f - 2.dp.toPx(), carPos.y - cabH / 2f - 2.dp.toPx()),
                    size = Size(cabW + 4.dp.toPx(), cabH + 4.dp.toPx()),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
                drawRoundRect(
                    color = extras.signFill,
                    topLeft = Offset(carPos.x - cabW / 2f, carPos.y - cabH / 2f),
                    size = Size(cabW, cabH),
                    cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx()),
                )
                drawRoundRect(
                    color = extras.signInk,
                    topLeft = Offset(carPos.x - cabW / 2f + 2.dp.toPx(), carPos.y - cabH / 2f + 5.dp.toPx()),
                    size = Size(cabW - 4.dp.toPx(), 6.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                )
                drawRoundRect(
                    color = extras.signInk.copy(alpha = 0.78f),
                    topLeft = Offset(carPos.x - cabW / 2f + 2.5.dp.toPx(), carPos.y + cabH / 2f - 7.dp.toPx()),
                    size = Size(cabW - 5.dp.toPx(), 3.5.dp.toPx()),
                    cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(carPos.x - 4.dp.toPx(), carPos.y - 1.5.dp.toPx()),
                    size = Size(8.dp.toPx(), 3.5.dp.toPx()),
                    cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
                )
            }
        }

        // All nearby available requested ride pins matching DriverDispatchScreen
        if (state.activeRide == null && state.isOnline) {
            state.nearbyRides.forEach { ride ->
                val pin = state.pinnedCoords[ride.id]
                val disp = pin?.displayPoint ?: ride.pickupPoint
                val pos = toScreen(disp.lat, disp.lng)
                val isSelected = ride.id == state.selectedRideId
                val distKm = GeoUtils.haversineKm(state.driverLocation, ride.pickupPoint)
                val pinHalfW = with(density) { 52.dp.toPx() }
                val pinHalfH = with(density) { 24.dp.toPx() }

                Surface(
                    onClick = { onRidePinClick(ride.id) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) extras.signFill else extras.cardContainer,
                    border = BorderStroke(
                        width = if (isSelected) 2.5.dp else 1.5.dp,
                        color = if (isSelected) extras.signInk else extras.approachRoute,
                    ),
                    shadowElevation = if (isSelected) 10.dp else 6.dp,
                    modifier = Modifier
                        .zIndex(if (isSelected) 10f else 1f)
                        .offset {
                            IntOffset((pos.x - pinHalfW).roundToInt(), (pos.y - pinHalfH).roundToInt())
                        }
                        .heightIn(min = 48.dp)
                        .testTag("ride_pin_${ride.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = if (isSelected) extras.signInk else extras.approachRoute,
                            modifier = Modifier.size(16.dp),
                        )
                        Column {
                            Text(
                                text = TariffCatalog.formatEuroCompact(ride.cents, state.language),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) extras.signInk else MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                            )
                            Text(
                                text = GeoUtils.formatDistance(distKm, state.language),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) extras.signInk else extras.mutedForeground,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
