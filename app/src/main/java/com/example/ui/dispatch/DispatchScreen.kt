package com.example.ui.dispatch

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppLanguage
import com.example.core.FahrStrings
import com.example.core.GeoPoint
import com.example.core.GeoUtils
import com.example.core.PinnedCoordinate
import com.example.core.RouteResult
import com.example.core.TariffCatalog
import com.example.data.AppFeatures
import com.example.data.DriverProfile
import com.example.data.Ride
import com.example.data.RideStatus
import com.example.data.TariffMode
import com.example.ui.components.RoofSign
import com.example.ui.theme.FahrRadius
import com.example.ui.theme.FahrSpace
import com.example.ui.theme.LocalFahrExtras

@Composable
fun DispatchScreen(
    profile: DriverProfile,
    features: AppFeatures,
    driverLocation: GeoPoint,
    driverBearing: Float,
    hasLocationPermission: Boolean,
    nearbyRides: List<Ride>,
    showAllAreas: Boolean,
    within8KmCount: Int,
    outside8KmCount: Int,
    pinnedCoords: Map<String, PinnedCoordinate>,
    selectedRideId: String?,
    activeRide: Ride?,
    approachRoute: RouteResult?,
    bookedRoute: RouteResult?,
    fitNonce: Int,
    language: AppLanguage,
    strings: FahrStrings,
    isActionInFlight: Boolean,
    chatMessageCount: Int,
    onRequestLocationPermission: () -> Unit,
    onToggleOnline: (Boolean) -> Unit,
    onToggleReturningToBase: (Boolean) -> Unit,
    onToggleShowAllAreas: (Boolean) -> Unit,
    onSelectRide: (String) -> Unit,
    onRecenter: () -> Unit,
    onAcceptRide: (Ride) -> Unit,
    onDeclineRide: (Ride) -> Unit,
    onMarkOnboard: (Ride) -> Unit,
    onCompleteTrip: (Ride) -> Unit,
    onOpenChat: () -> Unit,
    onCancelRide: () -> Unit,
) {
    val extras = LocalFahrExtras.current
    val hasMapboxToken = remember { isMapboxTokenConfigured() }
    val noActiveTiers = remember(features) { features.enabledVehicleKinds().isEmpty() }
    val ownTierDisabled = remember(features, profile.vehicleKind) {
        !noActiveTiers && !features.isKindEnabled(profile.vehicleKindEnum)
    }
    val canGoOnline = !noActiveTiers && !ownTierDisabled
    val selectedRide = remember(nearbyRides, selectedRideId) {
        nearbyRides.firstOrNull { it.id == selectedRideId } ?: nearbyRides.firstOrNull()
    }

    var zoomDeltaNonce by remember { mutableIntStateOf(0) }
    var zoomDeltaStep by remember { mutableDoubleStateOf(0.0) }

    val mapState = remember(
        driverLocation, driverBearing, profile.online, features.cityId,
        nearbyRides, pinnedCoords, selectedRide?.id, activeRide, approachRoute, bookedRoute,
        language, fitNonce, zoomDeltaNonce, zoomDeltaStep,
    ) {
        MapRenderState(
            driverLocation = driverLocation,
            driverBearing = driverBearing,
            isOnline = profile.online || activeRide != null,
            cityId = features.cityId,
            nearbyRides = nearbyRides,
            pinnedCoords = pinnedCoords,
            selectedRideId = selectedRide?.id,
            activeRide = activeRide,
            approachRoute = approachRoute,
            bookedRoute = bookedRoute,
            language = language,
            fitNonce = fitNonce,
            zoomDeltaNonce = zoomDeltaNonce,
            zoomDeltaStep = zoomDeltaStep,
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        FahrMapView(
            state = mapState,
            onRidePinClick = onSelectRide,
            modifier = Modifier.fillMaxSize(),
        )

        // Subtle bottom gradient fade matching bizzzzzzzo-fahrzeug/Fahr
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(140.dp)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        1.0f to MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                    ),
                ),
        )

        // Top floating control bar matching DriverDispatchScreen
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = FahrSpace.inset, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoofSign(size = 16.sp)

                // Circular pill Online Switch
                Surface(
                    shape = CircleShape,
                    color = extras.cardContainer.copy(alpha = 0.96f),
                    border = if (profile.online || activeRide != null) {
                        BorderStroke(1.5.dp, extras.signFill)
                    } else {
                        extras.depthBorder
                    },
                    shadowElevation = 4.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (profile.online || activeRide != null) extras.approachRoute else extras.mutedForeground,
                                ),
                        )
                        Text(
                            text = when {
                                activeRide != null -> strings.activeRideBadge
                                profile.online -> strings.onlineLabel
                                else -> strings.offlineLabel
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Switch(
                            checked = profile.online || activeRide != null,
                            onCheckedChange = { desired ->
                                if (activeRide == null && !isActionInFlight) {
                                    onToggleOnline(desired)
                                }
                            },
                            enabled = !isActionInFlight && activeRide == null && (canGoOnline || profile.online),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = extras.signInk,
                                checkedTrackColor = extras.signFill,
                                checkedBorderColor = extras.signInk,
                            ),
                            modifier = Modifier.testTag("online_toggle_button"),
                        )
                    }
                }
            }

            // Secondary row: Route legend + Map source badge + Mietwagen Rückkehrpflicht
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = extras.cardContainer.copy(alpha = 0.92f),
                    border = extras.depthBorder,
                    shadowElevation = 2.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LegendDot(color = extras.approachRoute, label = strings.approachRouteLegend)
                        LegendDot(color = extras.signFill, label = strings.bookedRouteLegend)
                        Text(
                            text = "· ${if (hasMapboxToken) strings.mapboxLiveBadge else strings.fallbackMapBadge}",
                            style = MaterialTheme.typography.labelSmall.copy(color = extras.mutedForeground),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (features.rueckkehrpflichtEnabled && profile.isMietwagen && profile.online) {
                    Surface(
                        shape = CircleShape,
                        color = if (profile.returningToBase) extras.signFill else extras.cardContainer.copy(alpha = 0.94f),
                        border = if (profile.returningToBase) BorderStroke(1.dp, extras.signInk) else extras.depthBorder,
                        shadowElevation = 3.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Home,
                                contentDescription = null,
                                tint = if (profile.returningToBase) extras.signInk else MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = strings.returningToBase,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (profile.returningToBase) extras.signInk else MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            Switch(
                                checked = profile.returningToBase,
                                onCheckedChange = onToggleReturningToBase,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = extras.signFill,
                                    checkedTrackColor = extras.signInk,
                                ),
                                modifier = Modifier.testTag("returning_to_base_switch"),
                            )
                        }
                    }
                }
            }

            // 8 km radius filter toggle when online with matching requests outside 8 km (or showing all)
            AnimatedVisibility(visible = profile.online && activeRide == null && (outside8KmCount > 0 || showAllAreas)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = { onToggleShowAllAreas(false) },
                        shape = CircleShape,
                        color = if (!showAllAreas) extras.signFill else extras.cardContainer.copy(alpha = 0.94f),
                        border = if (!showAllAreas) BorderStroke(1.dp, extras.signInk) else extras.depthBorder,
                        shadowElevation = 2.dp,
                        modifier = Modifier.testTag("radius_filter_8km_button"),
                    ) {
                        Text(
                            text = "${strings.withinRadiusLabel} ($within8KmCount)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (!showAllAreas) extras.signInk else MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                            ),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        )
                    }
                    Surface(
                        onClick = { onToggleShowAllAreas(true) },
                        shape = CircleShape,
                        color = if (showAllAreas) extras.signFill else extras.cardContainer.copy(alpha = 0.94f),
                        border = if (showAllAreas) BorderStroke(1.dp, extras.signInk) else extras.depthBorder,
                        shadowElevation = 2.dp,
                        modifier = Modifier.testTag("radius_filter_all_button"),
                    ) {
                        Text(
                            text = strings.showAllAreasLabel(outside8KmCount),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (showAllAreas) extras.signInk else MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                            ),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        )
                    }
                }
            }

            // No active fleet tiers / own tier off banner
            AnimatedVisibility(visible = noActiveTiers || ownTierDisabled) {
                Surface(
                    shape = RoundedCornerShape(FahrRadius.control),
                    color = extras.signFill.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, extras.signInk),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dispatch_no_active_tiers_banner"),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = if (noActiveTiers) strings.noActiveTiersTitle else strings.driverTierDisabledTitle,
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = extras.signInk,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            text = if (noActiveTiers) strings.noActiveTiersBody else strings.driverTierDisabledBody,
                            style = MaterialTheme.typography.bodySmall.copy(color = extras.signInk.copy(alpha = 0.85f)),
                        )
                    }
                }
            }

            // Location permission banner if not granted
            AnimatedVisibility(visible = !hasLocationPermission) {
                Surface(
                    shape = RoundedCornerShape(FahrRadius.control),
                    color = extras.cardContainer.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, extras.signFill),
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.locationPermissionTitle,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = strings.locationPermissionBody,
                                style = MaterialTheme.typography.bodySmall.copy(color = extras.mutedForeground),
                            )
                        }
                        Button(
                            onClick = onRequestLocationPermission,
                            shape = RoundedCornerShape(FahrRadius.control),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = extras.signFill,
                                contentColor = extras.signInk,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("grant_location_button"),
                        ) {
                            Text(strings.grantLocation, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Right-edge circular floating map buttons (+, -, Recenter)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 14.dp,
                    bottom = when {
                        activeRide != null -> 304.dp
                        profile.online && selectedRide != null -> 372.dp
                        else -> 156.dp
                    },
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MapFloatingButton(
                icon = Icons.Filled.Add,
                contentDescription = "Zoom in",
                testTag = "map_zoom_in_button",
                onClick = {
                    zoomDeltaStep = 0.85
                    zoomDeltaNonce += 1
                },
            )
            MapFloatingButton(
                icon = Icons.Filled.Remove,
                contentDescription = "Zoom out",
                testTag = "map_zoom_out_button",
                onClick = {
                    zoomDeltaStep = -0.85
                    zoomDeltaNonce += 1
                },
            )
            MapFloatingButton(
                icon = Icons.Filled.MyLocation,
                contentDescription = strings.recenterMap,
                testTag = "recenter_map_button",
                onClick = onRecenter,
            )
        }

        // Bottom Sheet Overlay
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 600.dp),
        ) {
            when {
                activeRide != null -> {
                    ActiveRideSheet(
                        ride = activeRide,
                        approachRoute = approachRoute,
                        bookedRoute = bookedRoute,
                        driverLocation = driverLocation,
                        language = language,
                        strings = strings,
                        isBusy = isActionInFlight,
                        chatMessageCount = chatMessageCount,
                        onMarkOnboard = { onMarkOnboard(activeRide) },
                        onCompleteTrip = { onCompleteTrip(activeRide) },
                        onOpenChat = onOpenChat,
                        onCancelRide = onCancelRide,
                    )
                }
                !profile.online -> {
                    OfflineStatusSheet(
                        strings = strings,
                        isBusy = isActionInFlight,
                        canGoOnline = canGoOnline,
                        disabledLabel = if (noActiveTiers) strings.noActiveTiersTitle else strings.driverTierDisabledTitle,
                        onGoOnline = { onToggleOnline(true) },
                    )
                }
                nearbyRides.isEmpty() -> {
                    WaitingForRidesSheet(
                        strings = strings,
                        outside8KmCount = if (!showAllAreas) outside8KmCount else 0,
                        onViewAllAreas = { onToggleShowAllAreas(true) },
                    )
                }
                else -> {
                    NearbyRidesSheet(
                        rides = nearbyRides,
                        selectedRide = selectedRide ?: nearbyRides.first(),
                        driverLocation = driverLocation,
                        approachRoute = approachRoute,
                        bookedRoute = bookedRoute,
                        language = language,
                        strings = strings,
                        isBusy = isActionInFlight,
                        onSelectRide = onSelectRide,
                        onAccept = { onAcceptRide(it) },
                        onDecline = { onDeclineRide(it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MapFloatingButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val extras = LocalFahrExtras.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = extras.cardContainer.copy(alpha = 0.96f),
        border = extras.depthBorder,
        shadowElevation = 4.dp,
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            ),
        )
    }
}

@Composable
private fun OfflineStatusSheet(
    strings: FahrStrings,
    isBusy: Boolean,
    canGoOnline: Boolean,
    disabledLabel: String,
    onGoOnline: () -> Unit,
) {
    val extras = LocalFahrExtras.current
    Surface(
        shape = RoundedCornerShape(topStart = FahrRadius.hero, topEnd = FahrRadius.hero),
        color = extras.cardContainer,
        border = extras.depthBorder,
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(FahrSpace.margin),
            verticalArrangement = Arrangement.spacedBy(FahrSpace.item),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FahrSpace.item),
            ) {
                Surface(
                    shape = CircleShape,
                    color = extras.secondaryContainer,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.WifiOff,
                            contentDescription = null,
                            tint = extras.mutedForeground,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.offlineBannerTitle, style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (canGoOnline) strings.offlineBannerBody else disabledLabel,
                        style = MaterialTheme.typography.bodySmall.copy(color = extras.mutedForeground),
                    )
                }
            }
            Button(
                onClick = onGoOnline,
                enabled = !isBusy && canGoOnline,
                shape = RoundedCornerShape(FahrRadius.control),
                colors = ButtonDefaults.buttonColors(
                    containerColor = extras.signFill,
                    contentColor = extras.signInk,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("go_online_cta_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = extras.signInk, strokeWidth = 2.dp)
                } else {
                    Text(
                        if (canGoOnline) strings.goOnline else disabledLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@Composable
private fun WaitingForRidesSheet(
    strings: FahrStrings,
    outside8KmCount: Int,
    onViewAllAreas: () -> Unit,
) {
    val extras = LocalFahrExtras.current
    Surface(
        shape = RoundedCornerShape(topStart = FahrRadius.hero, topEnd = FahrRadius.hero),
        color = extras.cardContainer,
        border = extras.depthBorder,
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(FahrSpace.margin),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CircularProgressIndicator(
                    color = extras.approachRoute,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(28.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.waitingForRides, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (outside8KmCount > 0) strings.outsideRadiusHint(outside8KmCount) else strings.waitingForRidesBody,
                        style = MaterialTheme.typography.bodySmall.copy(color = extras.mutedForeground),
                    )
                }
            }
            if (outside8KmCount > 0) {
                OutlinedButton(
                    onClick = onViewAllAreas,
                    shape = RoundedCornerShape(FahrRadius.control),
                    border = extras.depthBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("view_all_areas_button"),
                ) {
                    Text(
                        strings.viewAllAreasButton,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@Composable
private fun NearbyRidesSheet(
    rides: List<Ride>,
    selectedRide: Ride,
    driverLocation: GeoPoint,
    approachRoute: RouteResult?,
    bookedRoute: RouteResult?,
    language: AppLanguage,
    strings: FahrStrings,
    isBusy: Boolean,
    onSelectRide: (String) -> Unit,
    onAccept: (Ride) -> Unit,
    onDecline: (Ride) -> Unit,
) {
    val extras = LocalFahrExtras.current
    val approachKm = approachRoute?.distanceKm
        ?: GeoUtils.haversineKm(driverLocation, selectedRide.pickupPoint)
    val approachEta = approachRoute?.durationMin
        ?: GeoUtils.estimateEtaMinutes(approachKm)
    val tripKm = bookedRoute?.distanceKm ?: selectedRide.km

    Surface(
        shape = RoundedCornerShape(topStart = FahrRadius.hero, topEnd = FahrRadius.hero),
        color = extras.cardContainer,
        border = extras.depthBorder,
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(top = FahrSpace.item, bottom = FahrSpace.inset),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = strings.nearbyRequestsCount(rides.size),
                style = MaterialTheme.typography.labelMedium.copy(
                    color = extras.mutedForeground,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = Modifier.padding(horizontal = FahrSpace.inset),
            )

            // NearbyRideOptionCard horizontal carousel (196.dp wide)
            LazyRow(
                contentPadding = PaddingValues(horizontal = FahrSpace.inset),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(rides, key = { it.id }) { ride ->
                    val isSelected = ride.id == selectedRide.id
                    val dist = GeoUtils.haversineKm(driverLocation, ride.pickupPoint)
                    Surface(
                        onClick = { onSelectRide(ride.id) },
                        shape = RoundedCornerShape(FahrRadius.control),
                        color = if (isSelected) extras.signFill.copy(alpha = 0.22f) else extras.secondaryContainer,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) extras.signFill else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier
                            .width(196.dp)
                            .testTag("ride_carousel_card_${ride.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = TariffCatalog.formatEuro(ride.cents, language),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(extras.approachRoute),
                                    )
                                    Text(
                                        text = GeoUtils.formatDistance(dist, language),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = extras.approachRoute,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                }
                            }
                            Text(
                                text = ride.pickupName.ifBlank { strings.pickupLabel },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Medium,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "→ ${ride.destName.ifBlank { strings.destinationLabel }}",
                                style = MaterialTheme.typography.labelSmall.copy(color = extras.mutedForeground),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Focused Ride Details & Accept / Decline
            Column(
                modifier = Modifier.padding(horizontal = FahrSpace.inset),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = TariffCatalog.formatEuro(selectedRide.cents, language),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        TariffBadgesRow(ride = selectedRide, strings = strings)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${strings.distanceToPickup}: ${GeoUtils.formatDistance(approachKm, language)}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = extras.approachRoute,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            text = "${strings.etaMin(approachEta)} · ${strings.tripDistance}: ${GeoUtils.formatDistance(tripKm, language)}",
                            style = MaterialTheme.typography.bodySmall.copy(color = extras.mutedForeground),
                        )
                    }
                }

                RouteStopsCard(
                    pickupName = selectedRide.pickupName,
                    destName = selectedRide.destName,
                    destArea = selectedRide.destArea,
                    strings = strings,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onDecline(selectedRide) },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(FahrRadius.control),
                        border = extras.depthBorder,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("decline_ride_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.declineRide, style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = { onAccept(selectedRide) },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(FahrRadius.control),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extras.signFill,
                            contentColor = extras.signInk,
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(52.dp)
                            .testTag("accept_ride_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = extras.signInk, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                strings.acceptRide,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveRideSheet(
    ride: Ride,
    approachRoute: RouteResult?,
    bookedRoute: RouteResult?,
    driverLocation: GeoPoint,
    language: AppLanguage,
    strings: FahrStrings,
    isBusy: Boolean,
    chatMessageCount: Int,
    onMarkOnboard: () -> Unit,
    onCompleteTrip: () -> Unit,
    onOpenChat: () -> Unit,
    onCancelRide: () -> Unit,
) {
    val extras = LocalFahrExtras.current
    val isOnboard = ride.statusEnum == RideStatus.ONBOARD
    val etaDistKm = if (isOnboard) {
        bookedRoute?.distanceKm ?: GeoUtils.haversineKm(driverLocation, ride.destPoint)
    } else {
        approachRoute?.distanceKm ?: GeoUtils.haversineKm(driverLocation, ride.pickupPoint)
    }
    val etaMin = if (isOnboard) {
        bookedRoute?.durationMin ?: GeoUtils.estimateEtaMinutes(etaDistKm)
    } else {
        approachRoute?.durationMin ?: GeoUtils.estimateEtaMinutes(etaDistKm)
    }

    Surface(
        shape = RoundedCornerShape(topStart = FahrRadius.hero, topEnd = FahrRadius.hero),
        color = extras.cardContainer,
        border = extras.depthBorder,
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(FahrSpace.item),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Surface(
                        shape = CircleShape,
                        color = if (isOnboard) extras.signFill else extras.approachRoute,
                    ) {
                        Text(
                            text = if (isOnboard) strings.statusOnboard else strings.statusAccepted,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (isOnboard) extras.signInk else Color.White,
                                fontWeight = FontWeight.Bold,
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${ride.riderName.ifBlank { strings.riderLabel }} · ${TariffCatalog.formatEuro(ride.cents, language)}",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = strings.etaMin(etaMin),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = if (isOnboard) MaterialTheme.colorScheme.onBackground else extras.approachRoute,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text(
                        text = GeoUtils.formatDistance(etaDistKm, language),
                        style = MaterialTheme.typography.bodySmall.copy(color = extras.mutedForeground),
                    )
                }
            }

            TariffBadgesRow(ride = ride, strings = strings)

            RouteStopsCard(
                pickupName = ride.pickupName,
                destName = ride.destName,
                destArea = ride.destArea,
                strings = strings,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenChat,
                    shape = RoundedCornerShape(FahrRadius.control),
                    border = extras.depthBorder,
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("open_chat_button"),
                ) {
                    Icon(Icons.Filled.ChatBubble, contentDescription = strings.openChat, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (chatMessageCount > 0) "${strings.openChat} ($chatMessageCount)" else strings.openChat,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Button(
                    onClick = if (isOnboard) onCompleteTrip else onMarkOnboard,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(FahrRadius.control),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isOnboard) extras.signFill else extras.approachRoute,
                        contentColor = if (isOnboard) extras.signInk else Color.White,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag(if (isOnboard) "complete_trip_button" else "passenger_onboard_button"),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = if (isOnboard) extras.signInk else Color.White,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = if (isOnboard) Icons.Filled.Flag else Icons.Filled.DirectionsCar,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isOnboard) strings.completeTrip else strings.markOnboard,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }

            if (!isOnboard) {
                OutlinedButton(
                    onClick = onCancelRide,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(FahrRadius.control),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_cancel_ride_sheet_button"),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = strings.cancelRideButton,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteStopsCard(
    pickupName: String,
    destName: String,
    destArea: String,
    strings: FahrStrings,
) {
    val extras = LocalFahrExtras.current
    Surface(
        shape = RoundedCornerShape(FahrRadius.control),
        color = extras.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Filled.Place, contentDescription = null, tint = extras.approachRoute, modifier = Modifier.size(18.dp))
                Text(
                    text = pickupName.ifBlank { strings.pickupLabel },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Filled.Flag, contentDescription = null, tint = extras.signInk, modifier = Modifier.size(18.dp))
                val fullDest = if (destArea.isNotBlank() && !destName.contains(destArea)) {
                    "$destName · $destArea"
                } else {
                    destName
                }
                Text(
                    text = fullDest.ifBlank { strings.destinationLabel },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun TariffBadgesRow(ride: Ride, strings: FahrStrings) {
    val extras = LocalFahrExtras.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val modeLabel = when (ride.tariffModeEnum) {
            TariffMode.METERED -> strings.tariffMetered
            TariffMode.FIXED -> strings.tariffFixed
            TariffMode.AIRPORT_FLAT -> strings.tariffAirportFlat
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (ride.tariffModeEnum == TariffMode.AIRPORT_FLAT) {
                extras.plateBand.copy(alpha = 0.14f)
            } else {
                extras.secondaryContainer
            },
        ) {
            Text(
                text = modeLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (ride.tariffModeEnum == TariffMode.AIRPORT_FLAT) {
                        extras.plateBand
                    } else {
                        extras.mutedForeground
                    },
                    fontWeight = FontWeight.Bold,
                ),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        if (ride.nightTariff) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = extras.signInk,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(Icons.Filled.NightlightRound, contentDescription = null, tint = extras.signFill, modifier = Modifier.size(11.dp))
                    Text(
                        text = strings.nightTariffBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = extras.signFill,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = extras.secondaryContainer,
        ) {
            Text(
                text = strings.vatLabel(ride.vatPercent),
                style = MaterialTheme.typography.labelSmall.copy(color = extras.mutedForeground),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}
