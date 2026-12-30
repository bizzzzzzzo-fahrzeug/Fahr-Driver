package com.example.ui.earnings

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.FahrStrings
import com.example.core.TariffCatalog
import com.example.data.Ride
import com.example.data.TariffMode
import com.example.ui.components.FahrRow
import com.example.ui.theme.FahrRadius
import com.example.ui.theme.FahrSpace
import com.example.ui.theme.LocalFahrExtras
import java.text.SimpleDateFormat
import java.util.Locale

data class EarningsSummary(
    val todayCents: Long = 0L,
    val todayTrips: Int = 0,
    val weekCents: Long = 0L,
    val weekTrips: Int = 0,
    val totalCents: Long = 0L,
    val totalTrips: Int = 0,
)

@Composable
fun EarningsScreen(
    summary: EarningsSummary,
    completedRides: List<Ride>,
    language: AppLanguage,
    strings: FahrStrings,
) {
    val extras = LocalFahrExtras.current
    val clockFormat = remember(language) {
        if (language == AppLanguage.DE) {
            SimpleDateFormat("dd.MM · HH:mm", Locale.GERMAN)
        } else {
            SimpleDateFormat("dd MMM · HH:mm", Locale.ENGLISH)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .statusBarsPadding(),
            contentPadding = PaddingValues(vertical = FahrSpace.inset),
            verticalArrangement = Arrangement.spacedBy(FahrSpace.item),
        ) {
            item {
                Text(
                    text = strings.earningsTitle,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = FahrSpace.margin),
                )
            }

            // Hero Total Earnings Card in RoofSign yellow matching DriverEarningsScreen
            item {
                Surface(
                    shape = RoundedCornerShape(FahrRadius.hero),
                    color = extras.signFill,
                    shadowElevation = extras.cardElevation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FahrSpace.margin),
                ) {
                    Column(
                        modifier = Modifier.padding(FahrSpace.margin),
                        verticalArrangement = Arrangement.spacedBy(FahrSpace.stack),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = strings.earningsTotal.uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = extras.signInk.copy(alpha = 0.78f),
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            Surface(
                                shape = CircleShape,
                                color = extras.signInk.copy(alpha = 0.12f),
                            ) {
                                Text(
                                    text = strings.tripsCount(summary.totalTrips),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = extras.signInk,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }

                        Text(
                            text = TariffCatalog.formatEuro(summary.totalCents, language),
                            style = MaterialTheme.typography.displayLarge.copy(color = extras.signInk),
                        )
                    }
                }
            }

            // Two stat cards: Today and 7 Days
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FahrSpace.margin),
                    horizontalArrangement = Arrangement.spacedBy(FahrSpace.item),
                ) {
                    EarningsStatCard(
                        label = strings.earningsToday,
                        value = TariffCatalog.formatEuro(summary.todayCents, language),
                        sub = strings.tripsCount(summary.todayTrips),
                        modifier = Modifier.weight(1f),
                    )
                    EarningsStatCard(
                        label = strings.earningsWeek,
                        value = TariffCatalog.formatEuro(summary.weekCents, language),
                        sub = strings.tripsCount(summary.weekTrips),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                Text(
                    text = strings.completedTripsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(
                        start = FahrSpace.margin,
                        end = FahrSpace.margin,
                        top = FahrSpace.stack,
                    ),
                )
            }

            if (completedRides.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(FahrRadius.card),
                        color = extras.cardContainer,
                        border = extras.depthBorder,
                        shadowElevation = extras.cardElevation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = FahrSpace.margin),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = extras.secondaryContainer,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.ReceiptLong,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                            Text(strings.noTripsTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = strings.noTripsBody,
                                style = MaterialTheme.typography.bodySmall.copy(color = extras.mutedForeground),
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(completedRides, key = { _, ride -> ride.id }) { index, ride ->
                    val dateStr = remember(ride.completedAt, ride.createdAt, clockFormat) {
                        val ts = ride.completedAt ?: ride.createdAt
                        ts?.toDate()?.let { clockFormat.format(it) } ?: "—"
                    }
                    val tariffShort = when (ride.tariffModeEnum) {
                        TariffMode.METERED -> strings.tariffMetered
                        TariffMode.FIXED -> strings.tariffFixed
                        TariffMode.AIRPORT_FLAT -> strings.tariffAirportFlat
                    }
                    val ratingPart = if (ride.rating > 0L) "${ride.rating}/5 ★" else strings.unratedLabel
                    val detailParts = buildList {
                        add(dateStr)
                        if (ride.pickupName.isNotBlank()) add(ride.pickupName)
                        add(tariffShort)
                        add(strings.vatLabel(ride.vatPercent))
                        add(ratingPart)
                    }.joinToString(" · ")

                    FahrRow(
                        icon = Icons.Filled.DirectionsCar,
                        title = ride.destName.ifBlank { strings.destinationLabel },
                        detail = detailParts,
                        value = TariffCatalog.formatEuro(ride.cents, language),
                        last = index == completedRides.lastIndex,
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun EarningsStatCard(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
) {
    val extras = LocalFahrExtras.current
    Surface(
        shape = RoundedCornerShape(FahrRadius.card),
        color = extras.cardContainer,
        border = extras.depthBorder,
        shadowElevation = extras.cardElevation,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(FahrSpace.inset),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(color = extras.mutedForeground),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = extras.mutedForeground,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
    }
}
